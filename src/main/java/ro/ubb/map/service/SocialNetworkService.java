package ro.ubb.map.service;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import ro.ubb.map.domain.*;
import ro.ubb.map.exception.*;
import ro.ubb.map.repository.Repository;
import ro.ubb.map.repository.FriendRequestRepository;
import ro.ubb.map.utils.observer.Observable;
import ro.ubb.map.utils.observer.Observer;
import ro.ubb.map.repository.PagingRepository;
import ro.ubb.map.repository.PagingFriendshipRepository;
import ro.ubb.map.util.paging.Page;
import ro.ubb.map.util.paging.Pageable;
import ro.ubb.map.validation.Validator;

/** Business rules for users and friendships, plus connected components and path search. */
public final class SocialNetworkService implements Observable {
    private final Repository<Long, User> users;
    private final Repository<FriendshipId, Friendship> friendships;
    private final Validator<User> userValidator;
    private final Validator<Friendship> friendshipValidator;
    private final FriendRequestRepository friendRequests;
    private final Set<Observer> observers = new LinkedHashSet<>();

    /** Initializes application services.
     * @param users user repository
     * @param friendships friendship repository
     * @param userValidator user validation strategy
     * @param friendshipValidator friendship validation strategy
     * @throws DataAccessException for references to missing users
     */
    public SocialNetworkService(Repository<Long, User> users,
                                Repository<FriendshipId, Friendship> friendships,
                                Validator<User> userValidator,
                                Validator<Friendship> friendshipValidator) {
        this(users, friendships, userValidator, friendshipValidator, null);
    }

    /** Composes Lab 7 with the additional persistent friendship-request repository.
     * @param users user repository
     * @param friendships friendship repository
     * @param userValidator user validation rule
     * @param friendshipValidator friendship validation rule
     * @param friendRequests request repository; null keeps legacy Lab 3-6 tests working
     */
    public SocialNetworkService(Repository<Long, User> users,
                                Repository<FriendshipId, Friendship> friendships,
                                Validator<User> userValidator,
                                Validator<Friendship> friendshipValidator,
                                FriendRequestRepository friendRequests) {
        this.users = Objects.requireNonNull(users);
        this.friendships = Objects.requireNonNull(friendships);
        this.userValidator = Objects.requireNonNull(userValidator);
        this.friendshipValidator = Objects.requireNonNull(friendshipValidator);
        this.friendRequests = friendRequests;
        verifyLoadedData();
    }

    /** {@inheritDoc} */
    @Override public void addObserver(Observer observer) {
        observers.add(Objects.requireNonNull(observer, "Observer lipsa"));
    }

    /** {@inheritDoc} */
    @Override public void removeObserver(Observer observer) { observers.remove(observer); }

    /** Notifies UI observers after a successful mutation. */
    private void notifyObservers() {
        for (Observer observer : List.copyOf(observers)) observer.update();
    }

    /** @return whether the friend-request feature is configured */
    public boolean supportsFriendRequests() { return friendRequests != null; }

    private FriendRequestRepository requireRequestRepository() {
        if (friendRequests == null)
            throw new UnsupportedOperationException("Cererile necesita repository.type=DATABASE");
        return friendRequests;
    }

    /** Sends a pending invitation; friendship is not created until acceptance.
     * @param senderId current user sending the invitation
     * @param recipientId recipient user
     * @return invitation with database-generated ID
     * @throws ValidationException if sending to oneself or to an invalid user
     * @throws AlreadyExistsException for existing friendship or an unanswered invitation
     */
    public CererePrietenie sendFriendRequest(long senderId, long recipientId) {
        FriendRequestRepository requests = requireRequestRepository();
        if (senderId == recipientId)
            throw new ValidationException("Nu iti poti trimite o cerere tie insuti");
        requireUser(senderId);
        requireUser(recipientId);
        FriendshipId pair = FriendshipId.of(senderId, recipientId);
        if (friendships.findOne(pair) != null)
            throw new AlreadyExistsException("Utilizatorii sunt deja prieteni");
        if (requests.hasPendingBetween(senderId, recipientId))
            throw new AlreadyExistsException("Exista deja o cerere PENDING intre acesti utilizatori");
        CererePrietenie newRequest = new CererePrietenie(senderId, recipientId);
        if (requests.save(newRequest) != null)
            throw new AlreadyExistsException("Exista deja o cerere PENDING intre acesti utilizatori");
        notifyObservers();
        return newRequest;
    }

    /** Records exactly one recipient decision, and persists the new friendship on acceptance.
     * @param requestId invitation ID
     * @param actingUserId user responding to the request
     * @param approve true for APPROVED, false for REJECTED
     * @throws ValidationException if the actor is not the recipient or request is answered
     */
    public void respondToFriendRequest(long requestId, long actingUserId, boolean approve) {
        FriendRequestRepository requests = requireRequestRepository();
        CererePrietenie request = requests.findOne(requestId);
        if (request == null) throw new NotFoundException("Cererea " + requestId + " nu exista");
        if (request.getToId() != actingUserId)
            throw new ValidationException("Doar destinatarul poate raspunde invitatiei");
        if (request.getStatus() != FriendRequestStatus.PENDING)
            throw new ValidationException("Cererea are deja status " + request.getStatus());
        if (approve) {
            requireUser(request.getFromId());
            requireUser(request.getToId());
            requests.approveAndCreateFriendship(requestId, actingUserId);
        } else if (!requests.rejectPending(requestId, actingUserId)) {
            throw new ValidationException("Cererea a primit deja un raspuns");
        }
        notifyObservers();
    }

    /** @param recipientId current user's ID
     * @param pageable requested page
     * @return received invitation page, including previously answered invitations
     */
    public Page<CererePrietenie> getReceivedRequestsOnPage(long recipientId, Pageable pageable) {
        requireRequestRepository();
        requireUser(recipientId);
        return friendRequests.findReceivedOnPage(recipientId, pageable);
    }

    /** @param senderId current user's ID
     * @param pageable requested page
     * @return outgoing invitation page with persisted statuses
     */
    public Page<CererePrietenie> getSentRequestsOnPage(long senderId, Pageable pageable) {
        requireRequestRepository();
        requireUser(senderId);
        return friendRequests.findSentOnPage(senderId, pageable);
    }

    private void verifyLoadedData() {
        stream(friendships.findAll())
                .filter(f -> users.findOne(f.getFirstUserId()) == null ||
                        users.findOne(f.getSecondUserId()) == null)
                .findFirst()
                .ifPresent(f -> { throw new DataAccessException(
                        "Prietenia " + f + " face referire la utilizatori inexistenti"); });
    }

    // findAll returns Iterable, so the stream conversion stays in one place.
    private static <T> Stream<T> stream(Iterable<T> values) {
        return StreamSupport.stream(values.spliterator(), false);
    }

    /** Creates and validates a user.
     * @param id new user ID
     * @param firstName first name
     * @param lastName last name
     * @throws ValidationException for invalid values
     * @throws AlreadyExistsException if the ID exists
     */
    public void addUser(long id, String firstName, String lastName) {
        if (users.generatesIds())
            throw new ValidationException("In DATABASE nu introduci ID-ul manual");
        User user = new User(id, firstName, lastName);
        userValidator.validate(user);
        if (users.save(user) != null) throw new AlreadyExistsException("Exista deja utilizatorul cu ID " + id);
        notifyObservers();
    }

    /** Adds a user whose ID is generated by PostgreSQL.
     * @param firstName first name
     * @param lastName last name
     * @return persisted user, containing the generated ID
     * @throws ValidationException when the names are invalid
     */
    public User addUser(String firstName, String lastName) {
        if (!users.generatesIds())
            throw new IllegalStateException("Acest mod necesita ID introdus manual");
        User newUser = new User(firstName, lastName);
        userValidator.validate(newUser);
        if (users.save(newUser) != null)
            throw new AlreadyExistsException("Utilizatorul exista deja");
        if (newUser.getId() == null)
            throw new RepositoryException("Baza de date nu a atribuit ID-ul");
        notifyObservers();
        return newUser;
    }

    /** Whether creating a user requires no ID from the console.
     * @return true when PostgreSQL generates the user ID
     */
    public boolean generatesUserIds() { return users.generatesIds(); }

    /** Updates the first and last name of an existing user.
     * @param id user identifier (unchanged by this operation)
     * @param firstName new first name
     * @param lastName new last name
     * @throws ValidationException if the data is invalid
     * @throws NotFoundException if the user does not exist
     * @throws RepositoryException if persistence fails
     */
    public void updateUser(long id, String firstName, String lastName) {
        User updated = new User(id, firstName, lastName);
        userValidator.validate(updated);
        if (users.update(updated) != null)
            throw new NotFoundException("Utilizatorul " + id + " nu exista");
        notifyObservers();
    }

    /** Whether SQL-backed pagination is available for users and friends.
     * @return true only when both repositories support paging
     */
    public boolean supportsPaging() {
        return users instanceof PagingRepository<?, ?>
                && friendships instanceof PagingFriendshipRepository;
    }

    /** Reads one page of users directly from the database.
     * @param pageable zero-based page request
     * @return page of users with total count
     * @throws UnsupportedOperationException unless DATABASE mode is selected
     */
    @SuppressWarnings("unchecked")
    public Page<User> getUsersOnPage(Pageable pageable) {
        if (!supportsPaging())
            throw new UnsupportedOperationException("Paginarea este disponibila doar in DATABASE");
        return ((PagingRepository<Long, User>) users).findAllOnPage(pageable);
    }

    /** Loads direct friends of the specified user as one SQL page.
     * @param userId ID of an existing user
     * @param pageable zero-based page request
     * @return page of users who are direct friends
     * @throws NotFoundException if the user is missing
     * @throws UnsupportedOperationException unless DATABASE mode is selected
     */
    public Page<User> getFriendsOnPage(long userId, Pageable pageable) {
        if (!supportsPaging())
            throw new UnsupportedOperationException("Paginarea este disponibila doar in DATABASE");
        requireUser(userId);
        return ((PagingFriendshipRepository) friendships).findFriendsOnPage(userId, pageable);
    }

    /** Removes a user and associated friendships.
     * @param id user ID
     * @throws NotFoundException if no user exists
     * @throws RepositoryException for persistence errors
     */
    public void removeUser(long id) {
        requireUser(id);
        // PostgreSQL deletes dependent friendships through ON DELETE CASCADE.
        // A single database statement is safer than multiple separate deletes.
        if (users.generatesIds()) {
            users.delete(id);
            notifyObservers();
            return;
        }
        // MEMORY/FILE: keep the existing behavior and compensating rollback.
        List<Friendship> toRemove = stream(friendships.findAll())
                .filter(f -> f.getFirstUserId() == id || f.getSecondUserId() == id)
                .collect(Collectors.toList());
        List<Friendship> removed = new ArrayList<>();
        try {
            // forEach is used for real mutations, not to build a query result.
            toRemove.forEach(friendship -> {
                Friendship deleted = friendships.delete(friendship.getId());
                if (deleted != null) removed.add(deleted); // rollback history
            });
            users.delete(id);
            notifyObservers();
        } catch (RepositoryException ex) {
            // Compensating rollback, preserved from Lab 3.
            removed.forEach(friendships::save);
            throw ex;
        }
    }

    /** Lists users sorted by identifier.
     * @return ordered users
     */
    public List<User> getUsers() {
        return List.copyOf(stream(users.findAll())
                .sorted(Comparator.comparing(User::getId))
                .collect(Collectors.toList()));
    }

    /** Creates an undirected friendship.
     * @param userA first user ID
     * @param userB second user ID
     * @throws ValidationException for invalid endpoints
     * @throws AlreadyExistsException if the relation exists
     * @throws NotFoundException for unknown users
     */
    public void addFriendship(long userA, long userB) {
        Friendship friendship = new Friendship(userA, userB);
        friendshipValidator.validate(friendship);
        requireUser(userA);
        requireUser(userB);
        if (friendships.save(friendship) != null)
            throw new AlreadyExistsException("Prietenia " + friendship + " exista deja");
        notifyObservers();
    }

    /** Removes a friendship, regardless of endpoint order.
     * @param userA first ID
     * @param userB second ID
     * @throws NotFoundException if no relation exists
     */
    public void removeFriendship(long userA, long userB) {
        FriendshipId id = FriendshipId.of(userA, userB);
        if (friendships.delete(id) == null)
            throw new NotFoundException("Prietenia " + id + " nu exista");
        notifyObservers();
    }

    /** Lists friendships in canonical endpoint order.
     * @return friendship list
     */
    public List<Friendship> getFriendships() {
        return List.copyOf(stream(friendships.findAll())
                .sorted(Comparator.comparingLong(Friendship::getFirstUserId)
                        .thenComparingLong(Friendship::getSecondUserId))
                .collect(Collectors.toList()));
    }

    /** Lists identifiers of the friends of one user.
     * @param id existing user identifier
     * @return sorted distinct IDs of direct friends
     * @throws NotFoundException if user is absent
     */
    public List<Long> friendIdsOf(long id) {
        requireUser(id);
        return stream(friendships.findAll())
                .filter(f -> f.getFirstUserId() == id || f.getSecondUserId() == id)
                .flatMap(f -> Stream.of(f.getFirstUserId(), f.getSecondUserId()))
                .filter(otherId -> otherId != id)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    /** Counts each user's friendships, useful for checking social connections.
     * @return mapping of ID to friendship count (isolated users have count zero)
     */
    public Map<Long, Long> friendCounts() {
        Map<Long, Long> counts = stream(friendships.findAll())
                .flatMap(f -> Stream.of(f.getFirstUserId(), f.getSecondUserId()))
                .collect(Collectors.groupingBy(Function.identity(), TreeMap::new,
                        Collectors.counting()));
        stream(users.findAll()).map(User::getId).forEach(id -> counts.putIfAbsent(id, 0L));
        return counts;
    }

    private User requireUser(long id) {
        return Optional.ofNullable(users.findOne(id))
                .orElseThrow(() -> new NotFoundException("Utilizatorul " + id + " nu exista"));
    }

    /** Counts graph connected components, including isolated users.
     * @return number of communities
     */
    public int communityCount() { return Math.toIntExact(getCommunities().stream().count()); }

    /** Finds all connected components using recursive DFS.
     * @return list of communities, each with sorted user IDs
     */
    public List<List<Long>> getCommunities() {
        Map<Long, SortedSet<Long>> graph = buildGraph();
        Set<Long> visited = new HashSet<>();
        List<List<Long>> result = new ArrayList<>();

        graph.keySet().forEach(start -> {
            if (!visited.contains(start)) {
                Set<Long> component = new TreeSet<>();
                dfsComponent(start, graph, visited, component);
                result.add(List.copyOf(component));
            }
        });
        return List.copyOf(result);
    }

    // DFS is recursive, so collection traversal needs no for/while loop.
    private void dfsComponent(long node, Map<Long, SortedSet<Long>> graph,
                              Set<Long> visited, Set<Long> component) {
        if (!visited.add(node)) return;
        component.add(node);
        graph.get(node).forEach(neighbor -> dfsComponent(neighbor, graph, visited, component));
    }

    /** Finds the connected component of a particular user.
     * @param userId existing user ID
     * @return community user IDs
     * @throws NotFoundException if user is absent
     */
    public List<Long> communityOf(long userId) {
        requireUser(userId);
        return getCommunities().stream()
                .filter(community -> community.contains(userId))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Invarianta componentelor conexe incalcata"));
    }

    /**
     * Selects the component with the longest SIMPLE path (not graph diameter).
     * Uses exponential backtracking, suitable only for small graphs.
     * Ties favor more nodes, then the smallest first ID.
     * @return empty if there are no users; otherwise the best component.
     */
    public Optional<CommunityInfo> mostSociableCommunity() {
        Map<Long, SortedSet<Long>> graph = buildGraph();
        Comparator<CommunityInfo> order = Comparator
                .comparingInt(CommunityInfo::pathLength)
                .thenComparingInt(c -> c.members().size())
                .thenComparing(Comparator.comparing(
                        (CommunityInfo c) -> c.members().get(0)).reversed());
        return getCommunities().stream()
                .map(component -> new CommunityInfo(component, longestSimplePath(component, graph)))
                .max(order);
    }

    private List<Long> longestSimplePath(List<Long> component, Map<Long, SortedSet<Long>> graph) {
        BestPath state = new BestPath();
        component.forEach(start -> {
            Set<Long> visited = new HashSet<>();
            List<Long> path = new ArrayList<>();
            visited.add(start); path.add(start);
            dfsLongest(start, graph, visited, path, state);
        });
        return List.copyOf(state.path);
    }

    private void dfsLongest(long node, Map<Long, SortedSet<Long>> graph, Set<Long> visited,
                            List<Long> path, BestPath best) {
        if (path.size() > best.path.size()) best.path = List.copyOf(path);
        graph.get(node).forEach(neighbor -> {
            if (visited.add(neighbor)) {
                path.add(neighbor);
                dfsLongest(neighbor, graph, visited, path, best);
                path.remove(path.size() - 1);
                visited.remove(neighbor);
            }
        });
    }

    private static final class BestPath {
        private List<Long> path = List.of();
    }

    private Map<Long, SortedSet<Long>> buildGraph() {
        Map<Long, SortedSet<Long>> graph = stream(users.findAll())
                .collect(Collectors.toMap(User::getId,
                        u -> (SortedSet<Long>) new TreeSet<Long>(),
                        (a, b) -> a, TreeMap::new));
        stream(friendships.findAll()).forEach(friendship -> {
            long a = friendship.getFirstUserId(), b = friendship.getSecondUserId();
            if (!graph.containsKey(a) || !graph.containsKey(b))
                throw new DataAccessException("Prietenie invalida: " + friendship);
            graph.get(a).add(b);
            graph.get(b).add(a);
        });
        return graph;
    }
}
