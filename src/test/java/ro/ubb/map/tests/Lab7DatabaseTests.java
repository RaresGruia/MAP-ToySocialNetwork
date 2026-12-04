package ro.ubb.map.tests;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import ro.ubb.map.domain.CererePrietenie;
import ro.ubb.map.domain.FriendRequestStatus;
import ro.ubb.map.domain.Friendship;
import ro.ubb.map.domain.FriendshipId;
import ro.ubb.map.domain.User;
import ro.ubb.map.exception.AlreadyExistsException;
import ro.ubb.map.exception.ValidationException;
import ro.ubb.map.repository.FriendRequestRepository;
import ro.ubb.map.repository.Repository;
import ro.ubb.map.repository.RepositoryFactory;
import ro.ubb.map.service.SocialNetworkService;
import ro.ubb.map.util.paging.Pageable;
import ro.ubb.map.validation.FriendshipValidator;
import ro.ubb.map.validation.StrictUserValidator;

/** Optional real PostgreSQL integration checks. Only deletes temporary test users. */
public final class Lab7DatabaseTests {
    private Lab7DatabaseTests() { }
    private static int checks;
    private static void check(boolean ok, String message) {
        checks++;
        if (!ok) throw new AssertionError(message);
    }

    /** @param args unused
     * @throws IOException if config.properties cannot be read
     */
    public static void main(String[] args) throws IOException {
        Properties settings = new Properties();
        try (InputStream input = Lab7DatabaseTests.class.getClassLoader()
                .getResourceAsStream("config.properties")) {
            if (input == null) throw new IllegalStateException("config.properties lipseste");
            settings.load(input);
        }
        if (settings.getProperty("db.password", "").contains("PAROLA_TA_AICI"))
            throw new IllegalStateException("Completeaza db.password in config.properties");
        settings.setProperty("repository.type", "DATABASE");
        RepositoryFactory factory = new RepositoryFactory(settings);
        StrictUserValidator validator = new StrictUserValidator();
        Repository<Long, User> users = factory.createUtilizatorRepository(validator);
        Repository<FriendshipId, Friendship> friends = factory.createPrietenieRepository(
                new FriendshipValidator(users));
        FriendRequestRepository requests = factory.createCererePrietenieRepository();
        SocialNetworkService service = new SocialNetworkService(users, friends, validator,
                new FriendshipValidator(users), requests);
        List<Long> created = new ArrayList<>();
        try {
            for (int i = 0; i < 3; i++) {
                User u = service.addUser("Test", "Labseven");
                created.add(u.getId());
            }
            long a = created.get(0), b = created.get(1), c = created.get(2);
            CererePrietenie first = service.sendFriendRequest(a, b);
            check(first.getId() != null, "identity key returned");
            check(requests.findOne(first.getId()).getStatus() == FriendRequestStatus.PENDING,
                    "pending persisted");
            check(friends.findOne(FriendshipId.of(a, b)) == null, "pending does not save friendship");
            check(requests.findReceivedOnPage(b, new Pageable(0, 2)).totalNumberOfElements() == 1,
                    "received count paginated SQL");
            check(requests.findSentOnPage(a, new Pageable(0, 2)).totalNumberOfElements() == 1,
                    "sent count paginated SQL");
            try {
                service.sendFriendRequest(b, a);
                throw new AssertionError("reverse pending must fail");
            } catch (AlreadyExistsException expected) { checks++; }
            try {
                service.respondToFriendRequest(first.getId(), a, true);
                throw new AssertionError("sender cannot accept");
            } catch (ValidationException expected) { checks++; }
            service.respondToFriendRequest(first.getId(), b, true);
            check(requests.findOne(first.getId()).getStatus() == FriendRequestStatus.APPROVED,
                    "approved persisted");
            check(friends.findOne(FriendshipId.of(a, b)) != null, "friendship saved atomically");
            check(service.getFriendsOnPage(a, new Pageable(0, 2)).totalNumberOfElements() == 1,
                    "sender sees friend");
            check(service.getFriendsOnPage(b, new Pageable(0, 2)).totalNumberOfElements() == 1,
                    "recipient sees friend");
            CererePrietenie second = service.sendFriendRequest(a, c);
            service.respondToFriendRequest(second.getId(), c, false);
            check(requests.findOne(second.getId()).getStatus() == FriendRequestStatus.REJECTED,
                    "rejected persisted");
            check(friends.findOne(FriendshipId.of(a, c)) == null, "reject no friendship");
            User removed = users.delete(c);
            check(removed != null, "test user deleted");
            check(requests.findOne(second.getId()) == null, "ON DELETE CASCADE deletes requests");
            System.out.println("Lab7DatabaseTests: " + checks + " checks OK (real PostgreSQL)");
        } finally {
            // No existing users are modified: only temporary records are removed.
            for (Long id : created) users.delete(id);
        }
    }
}
