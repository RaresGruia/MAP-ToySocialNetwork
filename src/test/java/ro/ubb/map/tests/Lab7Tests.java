package ro.ubb.map.tests;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import ro.ubb.map.domain.CererePrietenie;
import ro.ubb.map.domain.FriendRequestStatus;
import ro.ubb.map.domain.Friendship;
import ro.ubb.map.domain.FriendshipId;
import ro.ubb.map.domain.User;
import ro.ubb.map.exception.AlreadyExistsException;
import ro.ubb.map.exception.ValidationException;
import ro.ubb.map.repository.FriendRequestRepository;
import ro.ubb.map.repository.InMemoryRepository;
import ro.ubb.map.service.SocialNetworkService;
import ro.ubb.map.util.paging.Page;
import ro.ubb.map.util.paging.Pageable;
import ro.ubb.map.validation.FriendshipValidator;
import ro.ubb.map.validation.StrictUserValidator;

/** Regression tests of service request rules and Observer without PostgreSQL or JavaFX. */
public final class Lab7Tests {
    private Lab7Tests() { }
    private static int checks;

    private static void check(boolean ok, String message) {
        checks++;
        if (!ok) throw new AssertionError(message);
    }

    private static void throwsType(Class<? extends RuntimeException> expected,
                                   Runnable action, String message) {
        try { action.run(); }
        catch (RuntimeException ex) {
            check(expected.isInstance(ex), message + ": " + ex);
            return;
        }
        throw new AssertionError(message + ": expected " + expected.getSimpleName());
    }

    private static final class FakeRequests implements FriendRequestRepository {
        private final Map<Long, CererePrietenie> all = new HashMap<>();
        private long next = 1;
        private final InMemoryRepository<FriendshipId, Friendship> friendships;

        FakeRequests(InMemoryRepository<FriendshipId, Friendship> friendships) {
            this.friendships = friendships;
        }
        @Override public boolean generatesIds() { return true; }
        @Override public CererePrietenie findOne(Long id) { return all.get(id); }
        @Override public Iterable<CererePrietenie> findAll() { return all.values(); }
        @Override public CererePrietenie save(CererePrietenie request) {
            if (hasPendingBetween(request.getFromId(), request.getToId()))
                return all.values().stream().filter(r -> r.getStatus() == FriendRequestStatus.PENDING)
                        .findFirst().orElseThrow();
            request.setId(next++);
            all.put(request.getId(), request);
            return null;
        }
        @Override public CererePrietenie delete(Long id) { return all.remove(id); }
        @Override public CererePrietenie update(CererePrietenie request) {
            return all.replace(request.getId(), request) == null ? request : null;
        }
        @Override public boolean hasPendingBetween(long a, long b) {
            return all.values().stream().anyMatch(r -> r.getStatus() == FriendRequestStatus.PENDING &&
                    ((r.getFromId() == a && r.getToId() == b)
                            || (r.getFromId() == b && r.getToId() == a)));
        }
        private Page<CererePrietenie> page(Predicate<CererePrietenie> predicate, Pageable p) {
            List<CererePrietenie> found = all.values().stream().filter(predicate)
                    .sorted(Comparator.comparingLong((CererePrietenie x) -> x.getId()).reversed())
                    .toList();
            int start = (int) Math.min(found.size(), p.offset());
            int end = Math.min(found.size(), start + p.pageSize());
            return new Page<>(found.subList(start, end), found.size());
        }
        @Override public Page<CererePrietenie> findReceivedOnPage(long id, Pageable page) {
            return page(r -> r.getToId() == id, page);
        }
        @Override public Page<CererePrietenie> findSentOnPage(long id, Pageable page) {
            return page(r -> r.getFromId() == id, page);
        }
        private void change(long id, FriendRequestStatus status) {
            CererePrietenie old = all.get(id);
            all.put(id, new CererePrietenie(old.getId(), old.getFromId(), old.getToId(), status, old.getDate()));
        }
        @Override public void approveAndCreateFriendship(long requestId, long recipientId) {
            CererePrietenie request = all.get(requestId);
            if (request.getToId() != recipientId || request.getStatus() != FriendRequestStatus.PENDING)
                throw new ValidationException("already answered or wrong recipient");
            friendships.save(new Friendship(request.getFromId(), request.getToId()));
            change(requestId, FriendRequestStatus.APPROVED);
        }
        @Override public boolean rejectPending(long requestId, long recipientId) {
            CererePrietenie request = all.get(requestId);
            if (request == null || request.getToId() != recipientId
                    || request.getStatus() != FriendRequestStatus.PENDING) return false;
            change(requestId, FriendRequestStatus.REJECTED);
            return true;
        }
    }

    /** @param args unused */
    public static void main(String[] args) {
        InMemoryRepository<Long, User> users = new InMemoryRepository<>();
        InMemoryRepository<FriendshipId, Friendship> friendships = new InMemoryRepository<>();
        FakeRequests requests = new FakeRequests(friendships);
        StrictUserValidator userValidator = new StrictUserValidator();
        SocialNetworkService service = new SocialNetworkService(users, friendships,
                userValidator, new FriendshipValidator(users), requests);
        AtomicInteger updates = new AtomicInteger();
        ro.ubb.map.utils.observer.Observer observer = updates::incrementAndGet;
        service.addObserver(observer);
        service.addUser(1, "Ana", "Pop");
        service.addUser(2, "Bogdan", "Stan");
        service.addUser(3, "Carmen", "Ionescu");
        check(updates.get() == 3, "Observer notified on add");
        check(service.supportsFriendRequests(), "request support enabled");
        CererePrietenie a = service.sendFriendRequest(1, 2);
        check(a.getId() != null, "generated request id");
        check(a.getStatus() == FriendRequestStatus.PENDING, "default pending");
        check(friendships.findOne(FriendshipId.of(1, 2)) == null, "pending request does NOT add friend");
        check(updates.get() == 4, "send notifies");
        throwsType(ValidationException.class, () -> service.sendFriendRequest(1, 1), "self invitation blocked");
        throwsType(AlreadyExistsException.class, () -> service.sendFriendRequest(1, 2), "duplicate pending blocked");
        throwsType(AlreadyExistsException.class, () -> service.sendFriendRequest(2, 1), "reverse duplicate pending blocked");
        throwsType(ValidationException.class, () -> service.respondToFriendRequest(a.getId(), 1, true),
                "only recipient responds");
        check(service.getReceivedRequestsOnPage(2, new Pageable(0, 1)).totalNumberOfElements() == 1,
                "received count");
        check(service.getReceivedRequestsOnPage(2, new Pageable(1, 1)).elementsOnPage().isEmpty(),
                "out of range request page empty");
        check(service.getSentRequestsOnPage(1, new Pageable(0, 1)).elementsOnPage().size() == 1,
                "sent first page");
        service.respondToFriendRequest(a.getId(), 2, true);
        check(requests.findOne(a.getId()).getStatus() == FriendRequestStatus.APPROVED, "accept status persisted");
        check(friendships.findOne(FriendshipId.of(1, 2)) != null, "accept creates friendship");
        check(updates.get() == 5, "accept notifies");
        throwsType(ValidationException.class, () -> service.respondToFriendRequest(a.getId(), 2, false),
                "answered request cannot be reversed");
        throwsType(AlreadyExistsException.class, () -> service.sendFriendRequest(1, 2),
                "cannot invite existing friend");
        CererePrietenie b = service.sendFriendRequest(1, 3);
        service.respondToFriendRequest(b.getId(), 3, false);
        check(requests.findOne(b.getId()).getStatus() == FriendRequestStatus.REJECTED, "reject stored");
        check(friendships.findOne(FriendshipId.of(1, 3)) == null, "reject leaves no friend");
        throwsType(ValidationException.class, () -> service.respondToFriendRequest(b.getId(), 3, true),
                "cannot answer rejected request");
        CererePrietenie retry = service.sendFriendRequest(1, 3);
        check(retry.getStatus() == FriendRequestStatus.PENDING, "new invite permitted after rejection");
        check(service.getSentRequestsOnPage(1, new Pageable(0, 1)).totalNumberOfElements() == 3,
                "sent history includes answered requests");
        check(service.getSentRequestsOnPage(1, new Pageable(2, 1)).elementsOnPage().size() == 1,
                "sent pagination reaches third item");
        service.removeObserver(observer);
        int before = updates.get();
        service.updateUser(1, "Ana", "Ionescu");
        check(updates.get() == before, "Observer unsubscribe works");
        System.out.println("Lab7Tests: " + checks + " checks OK (without PostgreSQL/JavaFX)");
    }
}
