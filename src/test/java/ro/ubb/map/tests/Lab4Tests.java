package ro.ubb.map.tests;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import ro.ubb.map.domain.Friendship;
import ro.ubb.map.domain.FriendshipId;
import ro.ubb.map.domain.User;
import ro.ubb.map.exception.RepositoryException;
import ro.ubb.map.exception.ValidationException;
import ro.ubb.map.repository.InMemoryRepository;
import ro.ubb.map.repository.Repository;
import ro.ubb.map.repository.RepositoryFactory;
import ro.ubb.map.repository.RepositoryType;
import ro.ubb.map.service.CriteriiUtilizator;
import ro.ubb.map.service.CommunityInfo;
import ro.ubb.map.service.SocialNetworkService;
import ro.ubb.map.validation.FriendshipValidator;
import ro.ubb.map.validation.StrictUserValidator;
import ro.ubb.map.validation.Validator;

/** Lab 4 smoke/regression tests, no JUnit required. Run main() in IntelliJ. */
public final class Lab4Tests {
    private static int checks;
    private Lab4Tests() { }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static void expects(Class<? extends RuntimeException> type, String text, Runnable action) {
        checks++;
        try {
            action.run();
        } catch (RuntimeException e) {
            if (type.isInstance(e) && e.getMessage().contains(text)) return;
            throw new AssertionError("Expected " + type.getSimpleName() + ": " + text + ", got " + e, e);
        }
        throw new AssertionError("Expected " + type.getSimpleName());
    }

    private static Properties config(String mode, Path users, Path friends) {
        Properties props = new Properties();
        props.setProperty("repository.type", mode);
        props.setProperty("file.users", users.toString());
        props.setProperty("file.friendships", friends.toString());
        props.setProperty("db.url", "jdbc:fake:test");
        props.setProperty("db.user", "fake");
        props.setProperty("db.password", "fake");
        return props;
    }

    /** Runs checks for all the new concepts and old application behavior. */
    public static void main(String[] args) throws Exception {
        Validator<User> original = new StrictUserValidator();
        Validator<User> extra = user -> {
            if (!Character.isUpperCase(user.getFirstName().charAt(0)))
                throw new ValidationException("litera mare");
        };
        Validator<User> combined = original.andThen(extra);
        combined.validate(new User(1L, "Ana", "Pop"));
        check(true, "combined validator accepts valid user");
        expects(ValidationException.class, "litera mare", () ->
                combined.validate(new User(2L, "ana", "Pop")));
        expects(ValidationException.class, "litere", () ->
                combined.validate(new User(3L, "An4", "Pop")));
        expects(NullPointerException.class, "Validator", () -> original.andThen(null));

        Repository<Long, User> mem = new InMemoryRepository<>();
        mem.save(new User(1L, "Ana", "Pop"));
        mem.save(new User(2L, "Andrei", "Ionescu"));
        mem.save(new User(3L, "Ion", "Pop"));
        mem.save(new User(4L, "Maria", "Stan"));
        Predicate<User> pop = CriteriiUtilizator.numeEste("pop");
        Predicate<User> startsA = CriteriiUtilizator.prenumeIncepeCu("A");
        check(mem.findAll(pop).size() == 2, "Predicate by last name");
        check(mem.findAll(pop.and(startsA)).size() == 1, "Predicate.and");
        check(mem.findAll(pop.or(startsA)).size() == 3, "Predicate.or");
        check(mem.findAll(pop.negate()).size() == 2, "Predicate.negate");
        check(mem.findAll(Predicate.not(pop)).size() == 2, "Predicate.not");
        check(mem.findAll(CriteriiUtilizator::idPozitiv).size() == 4, "static method reference");
        check(mem.findAll(u -> true).size() == 4, "true filter");
        expects(NullPointerException.class, "Filtru", () -> mem.findAll(null));
        check(mem.findOne(1L) != null, "filters did not modify memory");

        // The 4 kinds of method reference: static above, instance method,
        // arbitrary instance method, and constructor.
        List<String> printed = new ArrayList<>();
        mem.findAll(u -> true).stream().map(User::getFirstName).forEach(printed::add);
        check(printed.size() == 4 && printed.contains("Ana"), "instance method references");
        Supplier<List<User>> newList = ArrayList::new;
        check(newList.get().isEmpty(), "constructor reference to ArrayList");
        Supplier<Repository<Long, User>> newRepo = InMemoryRepository::new;
        check(!newRepo.get().findAll().iterator().hasNext(), "constructor reference to repository");

        List<String> streamNames = mem.findAll(u -> true).stream()
                .map(User::getLastName)
                .filter(name -> name.startsWith("P"))
                .distinct()
                .sorted()
                .collect(Collectors.toList());
        check(streamNames.equals(List.of("Pop")), "filter/map/distinct/sorted/collect");
        check(Stream.of(1, 2, 3).anyMatch(n -> n == 2), "anyMatch");
        check(Stream.of(1, 2, 3).allMatch(n -> n > 0), "allMatch");
        check(Stream.of(1, 2, 3).noneMatch(n -> n < 0), "noneMatch");
        check(Stream.of(3, 1, 2).min(Comparator.naturalOrder()).orElseThrow() == 1, "min Optional");
        check(Stream.of(3, 1, 2).max(Comparator.naturalOrder()).orElseThrow() == 3, "max Optional");
        check(Stream.of(1, 2, 3).reduce(0, Integer::sum) == 6, "reduce with static method reference");
        check(Stream.of("a", "b").collect(Collectors.joining(",")).equals("a,b"), "joining");
        check(Stream.of("Ana", "Ion").collect(Collectors.toMap(s -> s, String::length)).size() == 2,
                "toMap");
        check(Stream.of("Pop", "Pop", "Stan")
                .collect(Collectors.groupingBy(s -> s, Collectors.counting())).get("Pop") == 2L,
                "groupingBy counting");

        Path dir = Files.createTempDirectory("map-lab4-tests-");
        Path userFile = dir.resolve("data/users.txt");
        Path friendFile = dir.resolve("data/friends.txt");
        RepositoryFactory factory = new RepositoryFactory(config("FILE", userFile, friendFile));
        check(factory.getType() == RepositoryType.FILE, "factory FILE mode");
        Repository<Long, User> users = factory.createUtilizatorRepository(original);
        Repository<FriendshipId, Friendship> friends =
                factory.createPrietenieRepository(new FriendshipValidator(users));
        check(!Files.exists(userFile), "missing file is not created on load");
        SocialNetworkService svc = new SocialNetworkService(users, friends, original,
                new FriendshipValidator(users));
        check(svc.getCommunities().isEmpty(), "empty communities");
        check(svc.mostSociableCommunity().isEmpty(), "Optional.empty on empty graph");
        svc.addUser(1, "Ana", "Pop");
        svc.addUser(2, "Dan", "Stan");
        svc.addUser(3, "Ion", "Dan");
        svc.addUser(4, "Maria", "Pop");
        svc.addUser(5, "Paul", "Stan");
        svc.addUser(6, "Elena", "Pop");
        svc.addUser(7, "Alex", "Pop");
        check(Files.exists(userFile), "file created on save");
        check(Files.readAllLines(userFile, StandardCharsets.UTF_8).size() == 7, "7 users persisted");
        svc.addFriendship(1, 2);
        svc.addFriendship(2, 3);
        svc.addFriendship(3, 4);
        svc.addFriendship(5, 6);
        check(Files.exists(friendFile), "friendships persisted");
        check(svc.communityCount() == 3, "three communities incl isolated user");
        check(svc.getCommunities().equals(List.of(List.of(1L, 2L, 3L, 4L),
                List.of(5L, 6L), List.of(7L))), "community member sets");
        check(svc.communityOf(2L).equals(List.of(1L, 2L, 3L, 4L)), "communityOf stream");
        check(svc.friendIdsOf(2L).equals(List.of(1L, 3L)), "flatMap of friend IDs");
        check(svc.friendIdsOf(7L).isEmpty(), "isolated user has no friends");
        check(svc.friendCounts().get(2L) == 2L, "groupingBy counts connected user");
        check(svc.friendCounts().get(7L) == 0L, "isolated user count zero");
        Optional<CommunityInfo> most = svc.mostSociableCommunity();
        check(most.isPresent() && most.orElseThrow().pathLength() == 3, "longest simple path");
        check(svc.getUsers().get(0).getId() == 1L, "users sorted");
        check(svc.getFriendships().get(0).getFirstUserId() == 1L, "friendships sorted");
        check(users.findAll(CriteriiUtilizator.numeEste("Pop")).size() == 4,
                "file repository supports predicate search");
        Repository<Long, User> loadedUsers = factory.createUtilizatorRepository(original);
        Repository<FriendshipId, Friendship> loadedFriends =
                factory.createPrietenieRepository(new FriendshipValidator(loadedUsers));
        check(loadedFriends.findOne(FriendshipId.of(1, 2)) != null, "file reload");
        check(loadedUsers.findOne(7L) != null, "users reload");
        svc.removeUser(2L);
        check(friends.findOne(FriendshipId.of(1, 2)) == null, "cascade first friendship");
        check(friends.findOne(FriendshipId.of(2, 3)) == null, "cascade second friendship");
        check(Files.readAllLines(friendFile).size() == 2, "cascade persisted to file");
        check(Files.readAllLines(userFile).size() == 6, "user deletion persisted");

        // Strict corrupted-line policy, with physical line number and chained cause.
        Files.writeString(userFile, "1;Ana;Pop\nnotANumber;Ion;Stan\n", StandardCharsets.UTF_8);
        checks++;
        try {
            factory.createUtilizatorRepository(original);
            throw new AssertionError("corrupt input should fail");
        } catch (RepositoryException ex) {
            if (!ex.getMessage().contains("linia 2") || ex.getCause() == null)
                throw new AssertionError("corrupt input should have line and cause", ex);
        }

        RepositoryFactory memory = new RepositoryFactory(config("MEMORY", userFile, friendFile));
        check(memory.createUtilizatorRepository(original).findOne(1L) == null, "MEMORY does not read file");
        RepositoryFactory db = new RepositoryFactory(config("DATABASE", userFile, friendFile));
        expects(RepositoryException.class, "No suitable driver", () ->
                db.createUtilizatorRepository(original).findAll());
        check(checks >= 45, "test coverage");
        System.out.println("TESTE LAB4: " + checks + " verificari trecute.");
    }
}
