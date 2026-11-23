package ro.ubb.map.tests;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import ro.ubb.map.domain.Friendship;
import ro.ubb.map.domain.FriendshipId;
import ro.ubb.map.domain.User;
import ro.ubb.map.repository.PagingFriendshipRepository;
import ro.ubb.map.repository.PagingRepository;
import ro.ubb.map.repository.Repository;
import ro.ubb.map.repository.RepositoryFactory;
import ro.ubb.map.util.paging.Page;
import ro.ubb.map.util.paging.Pageable;
import ro.ubb.map.validation.FriendshipValidator;
import ro.ubb.map.validation.StrictUserValidator;

/** Optional integration checks for SQL-side pagination against local PostgreSQL.
 * Creates temporary users, checks pages, then deletes only those users.
 */
public final class Lab6DatabaseTests {
    private Lab6DatabaseTests() { }
    private static int checks;

    private static void check(boolean condition, String explanation) {
        checks++;
        if (!condition) throw new AssertionError(explanation);
    }

    /** Tests LIMIT/OFFSET, counts, JOIN, inserts, deletions, and isolated users.
     * @param args unused
     * @throws IOException if configuration cannot be read
     */
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws IOException {
        Properties config = new Properties();
        try (InputStream input = Lab6DatabaseTests.class.getClassLoader()
                .getResourceAsStream("config.properties")) {
            if (input == null) throw new IllegalStateException("Lipseste config.properties");
            config.load(input);
        }
        if (config.getProperty("db.password", "").contains("PAROLA_TA_AICI"))
            throw new IllegalStateException("Completeaza parola PostgreSQL reala in config.properties");
        config.setProperty("repository.type", "DATABASE");

        RepositoryFactory factory = new RepositoryFactory(config);
        Repository<Long, User> userRepo = factory.createUtilizatorRepository(new StrictUserValidator());
        Repository<FriendshipId, Friendship> friendRepo = factory.createPrietenieRepository(
                new FriendshipValidator(userRepo));
        PagingRepository<Long, User> users = (PagingRepository<Long, User>) userRepo;
        PagingFriendshipRepository friendships = (PagingFriendshipRepository) friendRepo;
        List<Long> created = new ArrayList<>();
        try {
            long before = users.findAllOnPage(new Pageable(0, 2)).totalNumberOfElements();
            List<User> items = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                User entity = new User("Ana", "Testmap");
                check(users.save(entity) == null, "insert generated-ID user");
                check(entity.getId() != null && entity.getId() > 0, "generated ID assigned");
                created.add(entity.getId());
                items.add(entity);
            }
            Page<User> first = users.findAllOnPage(new Pageable(0, 2));
            check(first.totalNumberOfElements() == before + 5, "total grows after insert");
            check(first.elementsOnPage().size() <= 2, "SQL page contains at most two users");
            check(first.totalPages(2) == (before + 5 + 1) / 2, "total page count after insert");
            Page<User> far = users.findAllOnPage(new Pageable(Integer.MAX_VALUE, 5));
            check(far.elementsOnPage().isEmpty(), "out-of-range SQL page is empty");
            check(far.totalNumberOfElements() == before + 5, "out-of-range page retains count");
            if (first.elementsOnPage().size() > 1)
                check(first.elementsOnPage().get(0).getId() < first.elementsOnPage().get(1).getId(),
                        "users ordered by ID");

            long owner = items.get(0).getId();
            for (int i = 1; i <= 3; i++)
                check(friendships.save(new Friendship(owner, items.get(i).getId())) == null,
                        "friendship inserted");
            Page<User> friendFirst = friendships.findFriendsOnPage(owner, new Pageable(0, 2));
            check(friendFirst.totalNumberOfElements() == 3, "JOIN counts three direct friends");
            check(friendFirst.elementsOnPage().size() == 2, "first friends page size");
            check(friendFirst.elementsOnPage().get(0).getId() < friendFirst.elementsOnPage().get(1).getId(),
                    "friends sorted by ID");
            Page<User> friendSecond = friendships.findFriendsOnPage(owner, new Pageable(1, 2));
            check(friendSecond.elementsOnPage().size() == 1, "last friends page size");
            check(friendships.findFriendsOnPage(owner, new Pageable(2, 2)).elementsOnPage().isEmpty(),
                    "past-last friends page empty");
            check(friendships.findFriendsOnPage(items.get(4).getId(), new Pageable(0, 2))
                    .totalNumberOfElements() == 0, "isolated user has no friends");

            check(friendships.save(new Friendship(owner, items.get(4).getId())) == null,
                    "fourth friendship inserted");
            check(friendships.findFriendsOnPage(owner, new Pageable(0, 2)).totalNumberOfElements() == 4,
                    "friend count updated after insert");
            check(friendships.delete(FriendshipId.of(owner, items.get(4).getId())) != null,
                    "temporary friendship deleted");
            check(friendships.findFriendsOnPage(owner, new Pageable(0, 2)).totalNumberOfElements() == 3,
                    "friend count updated after delete");

            users.delete(items.get(3).getId());
            check(users.findAllOnPage(new Pageable(0, 2)).totalNumberOfElements() == before + 4,
                    "user count updated after delete");
            check(friendships.findFriendsOnPage(owner, new Pageable(0, 2)).totalNumberOfElements() == 2,
                    "ON DELETE CASCADE reduces friend count");
            users.delete(owner);
            check(friendships.findFriendsOnPage(owner, new Pageable(0, 2)).totalNumberOfElements() == 0,
                    "ON DELETE CASCADE removes all owner's friendships");
            System.out.println("Lab6DatabaseTests: " + checks + " checks OK (real PostgreSQL)");
        } finally {
            // Remove only the users created above. Cascading FK removes their friendships.
            for (Long id : created) userRepo.delete(id);
        }
    }
}
