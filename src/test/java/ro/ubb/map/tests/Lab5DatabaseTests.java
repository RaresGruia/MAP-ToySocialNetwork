package ro.ubb.map.tests;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.Properties;

import ro.ubb.map.domain.Friendship;
import ro.ubb.map.domain.FriendshipId;
import ro.ubb.map.domain.User;
import ro.ubb.map.exception.AlreadyExistsException;
import ro.ubb.map.repository.Repository;
import ro.ubb.map.repository.RepositoryFactory;
import ro.ubb.map.service.SocialNetworkService;
import ro.ubb.map.validation.FriendshipValidator;
import ro.ubb.map.validation.StrictUserValidator;
import ro.ubb.map.validation.Validator;

/** Optional integration checks against a running local PostgreSQL database.
 * The test inserts two temporary users and removes them in finally.
 */
public final class Lab5DatabaseTests {
    private Lab5DatabaseTests() { }
    private static int checks;

    private static void check(boolean value, String explanation) {
        checks++;
        if (!value) throw new AssertionError(explanation);
    }

    /** Executes non-destructive CRUD checks in the configured PostgreSQL database.
     * @param args unused
     * @throws IOException if local config cannot be read
     */
    public static void main(String[] args) throws IOException {
        Properties config = new Properties();
        try (InputStream input = Lab5DatabaseTests.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (input == null) throw new IllegalStateException("Copy config.example.properties to config.properties");
            config.load(input);
        }
        if (config.getProperty("db.password", "").contains("PAROLA_TA_AICI"))
            throw new IllegalStateException("Seteaza parola PostgreSQL reala in config.properties");
        config.setProperty("repository.type", "DATABASE");

        RepositoryFactory factory = new RepositoryFactory(config);
        Validator<User> userValidator = new StrictUserValidator();
        Repository<Long, User> users = factory.createUtilizatorRepository(userValidator);
        Validator<Friendship> friendshipValidator = new FriendshipValidator(users);
        Repository<FriendshipId, Friendship> friends = factory.createPrietenieRepository(friendshipValidator);
        SocialNetworkService service = new SocialNetworkService(users, friends, userValidator, friendshipValidator);
        Long firstId = null;
        Long secondId = null;
        try {
            // The SQL INSERT must omit the ID and retrieve it via getGeneratedKeys().
            User first = service.addUser("Ana", "Testmap");
            firstId = first.getId();
            check(firstId != null && firstId > 0, "DB generated first ID");
            check(users.findOne(firstId) != null, "first user persisted");
            // A name with an apostrophe tests PreparedStatement parameter binding.
            User second = service.addUser("Andrei", "O'Neil");
            secondId = second.getId();
            check(secondId != null && secondId > firstId, "DB generated second ID");
            check(users.findOne(secondId).getLastName().equals("O'Neil"), "apostrophe stored literally");

            service.addFriendship(firstId, secondId);
            FriendshipId friendshipId = FriendshipId.of(firstId, secondId);
            Friendship existing = friends.findOne(friendshipId);
            check(existing != null, "friendship persisted");
            check(existing.getDate() != null, "PostgreSQL timestamp round trip");
            try {
                service.addFriendship(firstId, secondId);
                throw new AssertionError("Duplicate friendship should have failed");
            } catch (AlreadyExistsException expected) {
                checks++;
            }

            User renamed = new User(firstId, "Ana", "Schimbat");
            check(users.update(renamed) == null, "update existing user");
            check(users.findOne(firstId).getLastName().equals("Schimbat"), "updated name persisted");
            check(users.update(new User(Long.MAX_VALUE, "Ana", "Absent")) != null,
                    "update missing ID returns entity");
            check(users.delete(Long.MAX_VALUE) == null, "delete absent user returns null");

            // Service delegates deletion to PostgreSQL ON DELETE CASCADE.
            service.removeUser(firstId);
            firstId = null;
            check(friends.findOne(friendshipId) == null, "ON DELETE CASCADE removed friendship");
            System.out.println("Lab5DatabaseTests: " + checks + " checks OK (real PostgreSQL)");
        } finally {
            // Only the two users created by this test can be removed here.
            if (firstId != null) users.delete(firstId);
            if (secondId != null) users.delete(secondId);
        }
    }
}
