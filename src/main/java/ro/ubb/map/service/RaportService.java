package ro.ubb.map.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import ro.ubb.map.domain.*;
import ro.ubb.map.exception.NotFoundException;
import ro.ubb.map.repository.FriendRequestRepository;
import ro.ubb.map.repository.Repository;

/** Read-only reports computed on demand from existing social network repositories. */
public final class RaportService {
    private final Repository<Long, User> users;
    private final Repository<FriendshipId, Friendship> friendships;
    private final FriendRequestRepository requests;

    /** Creates a report service with the same repositories as the business service.
     * @param users user repository
     * @param friendships friendship repository
     * @param requests friendship request repository
     */
    public RaportService(Repository<Long, User> users,
                         Repository<FriendshipId, Friendship> friendships,
                         FriendRequestRepository requests) {
        this.users = Objects.requireNonNull(users);
        this.friendships = Objects.requireNonNull(friendships);
        this.requests = Objects.requireNonNull(requests);
    }

    /** Type of event in a user's history. */
    public enum EventType {
        /** A friendship was created. */ FRIENDSHIP,
        /** A request was sent. */ SENT,
        /** A request was received. */ RECEIVED
    }

    /** One chronological history entry.
     * @param date creation timestamp of the friendship or request
     * @param type event type
     * @param otherUser other participant
     * @param status current request status, null for a friendship
     */
    public record HistoryEntry(LocalDateTime date, EventType type, User otherUser,
                               FriendRequestStatus status) { }

    /** User with a direct friend count.
     * @param user ranked user
     * @param nrPrieteni number of direct friends
     */
    public record UserStat(User user, long nrPrieteni) { }

    /** Candidate friend and count of mutual friends.
     * @param user suggested user
     * @param nrPrieteniComuni number of mutual friends
     */
    public record Suggestion(User user, long nrPrieteniComuni) { }

    /** Request count for one status.
     * @param status request status
     * @param count number of sent and received requests
     */
    public record StatusCount(FriendRequestStatus status, long count) { }

    /** Friendship creation count for one calendar month.
     * @param month calendar year and month
     * @param count new friendships
     */
    public record MonthCount(YearMonth month, long count) { }

    /** Both statistics series for one user.
     * @param statuses request counts for all statuses, including zero
     * @param months monthly friendship counts in chronological order
     */
    public record Statistics(List<StatusCount> statuses, List<MonthCount> months) {
        /** Creates an immutable snapshot of both series.
         * @param statuses request counts
         * @param months friendship counts
         */
        public Statistics {
            statuses = List.copyOf(statuses);
            months = List.copyOf(months);
        }
    }

    private static final Comparator<User> BY_NAME = Comparator
            .comparing(User::getLastName, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(User::getFirstName, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(User::getId);

    /** Converts an iterable repository result to a sequential stream. */
    private static <T> Stream<T> stream(Iterable<T> values) {
        return StreamSupport.stream(values.spliterator(), false);
    }

    /** Indexes users once for efficient ID-to-user lookup. */
    private Map<Long, User> usersById() {
        return stream(users.findAll()).collect(Collectors.toMap(User::getId, u -> u));
    }

    /** Checks that the requested user exists in the loaded snapshot. */
    private static void requireUser(Map<Long, User> all, long id) {
        if (!all.containsKey(id)) throw new NotFoundException("Utilizatorul " + id + " nu exista");
    }

    /** Checks whether the undirected friendship belongs to the selected user. */
    private static boolean involves(Friendship f, long id) {
        return f.getFirstUserId() == id || f.getSecondUserId() == id;
    }

    /** Checks whether the invitation was sent or received by the selected user. */
    private static boolean involves(CererePrietenie r, long id) {
        return r.getFromId() == id || r.getToId() == id;
    }

    /** Finds the other endpoint of a friendship involving the selected user. */
    private static long other(Friendship f, long id) {
        return f.getFirstUserId() == id ? f.getSecondUserId() : f.getFirstUserId();
    }

    /** Includes the entire first and last day of the selected period. */
    private static boolean inPeriod(LocalDateTime date, LocalDate from, LocalDate to) {
        return !date.toLocalDate().isBefore(from) && !date.toLocalDate().isAfter(to);
    }

    /** R1: all retained friendships and sent/received requests created in an inclusive period.
     * @param userId selected user
     * @param from first included day
     * @param to last included day
     * @return events sorted chronologically, oldest first
     */
    public List<HistoryEntry> history(long userId, LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to))
            throw new IllegalArgumentException("Selecteaza o perioada valida (de la <= pana la)");
        Map<Long, User> all = usersById();
        requireUser(all, userId);
        Stream<HistoryEntry> friendEvents = stream(friendships.findAll())
                .filter(f -> involves(f, userId) && inPeriod(f.getDate(), from, to))
                .map(f -> new HistoryEntry(f.getDate(), EventType.FRIENDSHIP, all.get(other(f, userId)), null));
        Stream<HistoryEntry> requestEvents = stream(requests.findAll())
                .filter(r -> involves(r, userId) && inPeriod(r.getDate(), from, to))
                .map(r -> new HistoryEntry(r.getDate(), r.getFromId() == userId ? EventType.SENT : EventType.RECEIVED,
                        all.get(r.getFromId() == userId ? r.getToId() : r.getFromId()), r.getStatus()));
        return Stream.concat(friendEvents, requestEvents)
                .sorted(Comparator.comparing(HistoryEntry::date).thenComparing(HistoryEntry::type)
                        .thenComparing(e -> e.otherUser().getId()))
                .collect(Collectors.toUnmodifiableList());
    }

    /** Builds both directions of each undirected edge using one repository read. */
    private Map<Long, Set<Long>> adjacency() {
        return stream(friendships.findAll())
                .flatMap(f -> Stream.of(Map.entry(f.getFirstUserId(), f.getSecondUserId()),
                                        Map.entry(f.getSecondUserId(), f.getFirstUserId())))
                .collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toSet())));
    }

    /** R2: global top N users, including users with no friends.
     * @param n positive maximum number of rows
     * @return users ordered by descending friend count, then last name, first name and ID
     */
    public List<UserStat> topUsers(int n) {
        if (n <= 0) throw new IllegalArgumentException("N trebuie sa fie pozitiv");
        Map<Long, Set<Long>> graph = adjacency();
        return stream(users.findAll())
                .map(u -> new UserStat(u, graph.getOrDefault(u.getId(), Set.of()).size()))
                .sorted(Comparator.comparingLong(UserStat::nrPrieteni).reversed().thenComparing(UserStat::user, BY_NAME))
                .limit(n)
                .collect(Collectors.toUnmodifiableList());
    }

    /** R3: friends of friends excluding the selected user and existing direct friends.
     * @param userId selected user
     * @return candidates ordered by decreasing mutual friend count, then name
     */
    public List<Suggestion> suggestions(long userId) {
        Map<Long, User> all = usersById();
        requireUser(all, userId);
        Map<Long, Set<Long>> graph = adjacency();
        Set<Long> direct = graph.getOrDefault(userId, Set.of());
        return direct.stream()
                .flatMap(id -> graph.getOrDefault(id, Set.of()).stream())
                .filter(id -> id != userId && !direct.contains(id) && all.containsKey(id))
                .collect(Collectors.groupingBy(id -> id, Collectors.counting()))
                .entrySet().stream()
                .map(e -> new Suggestion(all.get(e.getKey()), e.getValue()))
                .sorted(Comparator.comparingLong(Suggestion::nrPrieteniComuni).reversed()
                        .thenComparing(Suggestion::user, BY_NAME))
                .collect(Collectors.toUnmodifiableList());
    }

    /** R4: counts requests by current status and retained friendships by creation month.
     * @param userId selected user
     * @return two record-based data series, with no maps exposed to the UI
     */
    public Statistics statistics(long userId) {
        if (users.findOne(userId) == null)
            throw new NotFoundException("Utilizatorul " + userId + " nu exista");
        Map<FriendRequestStatus, Long> counts = stream(requests.findAll())
                .filter(r -> involves(r, userId))
                .collect(Collectors.groupingBy(CererePrietenie::getStatus, Collectors.counting()));
        List<StatusCount> statuses = Stream.of(FriendRequestStatus.values())
                .map(status -> new StatusCount(status, counts.getOrDefault(status, 0L)))
                .collect(Collectors.toUnmodifiableList());
        List<MonthCount> months = stream(friendships.findAll())
                .filter(f -> involves(f, userId))
                .collect(Collectors.groupingBy(f -> YearMonth.from(f.getDate()), TreeMap::new, Collectors.counting()))
                .entrySet().stream()
                .map(e -> new MonthCount(e.getKey(), e.getValue()))
                .collect(Collectors.toUnmodifiableList());
        return new Statistics(statuses, months);
    }
}
