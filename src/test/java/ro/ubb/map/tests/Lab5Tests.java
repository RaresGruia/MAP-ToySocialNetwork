package ro.ubb.map.tests;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Scanner;

import ro.ubb.map.domain.Friendship;
import ro.ubb.map.domain.FriendshipId;
import ro.ubb.map.domain.User;
import ro.ubb.map.exception.ValidationException;
import ro.ubb.map.repository.InMemoryRepository;
import ro.ubb.map.repository.Repository;
import ro.ubb.map.service.SocialNetworkService;
import ro.ubb.map.ui.ConsoleUI;
import ro.ubb.map.validation.FriendshipValidator;
import ro.ubb.map.validation.StrictUserValidator;
import ro.ubb.map.validation.Validator;

/** Lab 5 tests that do not need a running database. Run main() or Gradle lab5Regression. */
public final class Lab5Tests {
    private static int checks;
    private Lab5Tests() { }

    private static void check(boolean condition, String explanation) {
        checks++;
        if (!condition) throw new AssertionError(explanation);
    }

    private static void expects(Class<? extends Throwable> type, Runnable action) {
        checks++;
        try {
            action.run();
        } catch (Throwable ex) {
            if (type.isInstance(ex)) return;
            throw new AssertionError("Expected " + type.getSimpleName() + ", got " + ex, ex);
        }
        throw new AssertionError("Expected " + type.getSimpleName());
    }

    /** Mimics the auto-ID contract without an external database. */
    private static final class GeneratedIdStub implements Repository<Long, User> {
        private final Map<Long, User> data = new LinkedHashMap<>();
        private long nextId = 100;

        @Override public boolean generatesIds() { return true; }
        @Override public User findOne(Long id) { return data.get(id); }
        @Override public Iterable<User> findAll() { return data.values(); }
        @Override public User save(User u) {
            if (u.getId() != null) throw new IllegalArgumentException("ID must be generated");
            u.setId(nextId++);
            data.put(u.getId(), u);
            return null;
        }
        @Override public User delete(Long id) { return data.remove(id); }
        @Override public User update(User u) {
            if (!data.containsKey(u.getId())) return u;
            data.put(u.getId(), u);
            return null;
        }
    }

    private static SocialNetworkService service(Repository<Long, User> users) {
        Validator<User> userValidator = new StrictUserValidator();
        Repository<FriendshipId, Friendship> friends = new InMemoryRepository<>();
        return new SocialNetworkService(users, friends, userValidator, new FriendshipValidator(users));
    }

    /** Runs user-ID, compatibility, validation and console checks without PostgreSQL. */
    public static void main(String[] args) throws Exception {
        GeneratedIdStub generated = new GeneratedIdStub();
        SocialNetworkService dbService = service(generated);
        check(dbService.generatesUserIds(), "auto-ID repository detected");

        User fresh = new User("Ana", "Pop");
        check(fresh.getId() == null, "user initially has no ID");
        new StrictUserValidator().validate(fresh);
        fresh.setId(5L);
        check(fresh.getId() == 5L, "setId works once");
        expects(IllegalStateException.class, () -> fresh.setId(6L));
        check(!fresh.equals(new User("Ana", "Pop")), "unsaved users are distinct");

        User added = dbService.addUser("Ana", "Pop");
        check(added.getId() == 100L, "generated ID propagated to Service");
        check(generated.findOne(100L) != null, "user saved by auto-ID repository");
        User next = dbService.addUser("Andrei", "O'Neil");
        check(next.getId() == 101L, "IDs are not assumed to be sequential by client");
        expects(ValidationException.class, () -> dbService.addUser("A", "Pop"));
        expects(ValidationException.class, () -> dbService.addUser(15, "Ana", "Pop"));

        Repository<Long, User> memory = new InMemoryRepository<>();
        SocialNetworkService memoryService = service(memory);
        check(!memoryService.generatesUserIds(), "MEMORY mode keeps manual IDs");
        memoryService.addUser(7, "Ana", "Pop");
        check(memory.findOne(7L) != null, "legacy add-user works");
        expects(IllegalStateException.class, () -> memoryService.addUser("Ana", "Pop"));
        expects(IllegalArgumentException.class, () -> memory.save(new User("Ana", "Pop")));

        PrintStream original = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
            new ConsoleUI(dbService, new Scanner("help\nadd-user Andreea Test\nusers\nexit\n")).run();
        } finally {
            System.setOut(original);
        }
        String console = output.toString(StandardCharsets.UTF_8);
        check(console.contains("add-user PRENUME NUME"), "database help shows no ID");
        check(console.contains("Utilizator adaugat cu ID-ul 102"), "console shows generated ID");
        check(console.contains("102 | Andreea Test"), "new user appears in listing");

        System.out.println("Lab5Tests: " + checks + " checks OK (without PostgreSQL)");
    }
}
