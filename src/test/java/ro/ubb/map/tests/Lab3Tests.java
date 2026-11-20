package ro.ubb.map.tests;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Properties;
import ro.ubb.map.domain.*;
import ro.ubb.map.exception.*;
import ro.ubb.map.repository.*;
import ro.ubb.map.service.SocialNetworkService;
import ro.ubb.map.validation.*;

/** Standalone Lab 3 tests; run this class without JUnit or external libraries. */
public final class Lab3Tests {
    private static int checks = 0;
    private Lab3Tests() { }
    private static void check(boolean ok, String description) {
        checks++;
        if (!ok) throw new AssertionError("FAILED: " + description);
    }
    private static void expects(Class<? extends Throwable> type, String piece, Runnable action) {
        checks++;
        try {
            action.run();
        } catch (RuntimeException ex) {
            if (!type.isInstance(ex) || (piece != null && !ex.getMessage().contains(piece)))
                throw new AssertionError("Expected " + type.getName() + "/" + piece + " but got " + ex, ex);
            return;
        }
        throw new AssertionError("Expected " + type.getSimpleName());
    }
    private static Properties config(String type, Path users, Path friends) {
        Properties p = new Properties();
        p.setProperty("repository.type", type);
        p.setProperty("file.users", users.toString());
        p.setProperty("file.friendships", friends.toString());
        p.setProperty("db.url", "jdbc:fake:test");
        p.setProperty("db.user", "fake");
        p.setProperty("db.password", "fake");
        return p;
    }
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("map-lab3-test-");
        Path u = dir.resolve("nested/utilizatori.txt");
        Path f = dir.resolve("nested/prietenii.txt");
        Validator<User> userVal = new StrictUserValidator();
        RepositoryFactory factory = new RepositoryFactory(config("FILE", u, f));
        check(factory.getType() == RepositoryType.FILE, "factory FILE type");
        Repository<Long, User> users = factory.createUtilizatorRepository(userVal);
        Validator<Friendship> friendVal = new FriendshipValidator(users);
        Repository<FriendshipId, Friendship> friends = factory.createPrietenieRepository(friendVal);
        check(!Files.exists(u) && !Files.exists(f), "missing files are not created on load");
        check(users.findOne(1L) == null, "new repository empty");
        SocialNetworkService svc = new SocialNetworkService(users, friends, userVal, friendVal);
        check(svc.communityCount() == 0, "empty graph");
        check(svc.mostSociableCommunity().isEmpty(), "empty longest path");
        svc.addUser(1, "Ana", "Pop");
        check(Files.exists(u), "user file created on first save");
        check(!Files.exists(f), "friend file still absent");
        check(Files.readString(u).trim().equals("1;Ana;Pop"), "user line format");
        svc.addUser(2, "Dan", "Popescu");
        svc.addUser(3, "Ion", "Stan");
        check(svc.communityCount() == 3, "3 isolated communities");
        svc.addFriendship(2, 1);
        check(Files.exists(f), "friend file created on first save");
        check(Files.readString(f).startsWith("1;2;"), "canonical friend file");
        String[] parts = Files.readString(f).trim().split(";", -1);
        check(parts.length == 3, "friend 3 fields");
        LocalDateTime.parse(parts[2]); checks++;
        check(svc.communityCount() == 2, "connected count");
        check(svc.mostSociableCommunity().get().pathLength() == 1, "longest path length 1");
        expects(AlreadyExistsException.class, "exista", new Runnable() {
            public void run() { svc.addFriendship(1, 2); }
        });
        expects(ValidationException.class, "insuti", new Runnable() {
            public void run() { svc.addFriendship(1, 1); }
        });
        expects(ValidationException.class, "inexistenti", new Runnable() {
            public void run() { svc.addFriendship(1, 99); }
        });
        expects(ValidationException.class, "litere", new Runnable() {
            public void run() { svc.addUser(4, "Ana3", "Pop"); }
        });
        expects(AlreadyExistsException.class, "Exista", new Runnable() {
            public void run() { svc.addUser(1, "Ana", "Stan"); }
        });
        check(Files.readAllLines(f).size() == 1, "duplicate does not persist");
        Repository<Long, User> users2 = factory.createUtilizatorRepository(userVal);
        Repository<FriendshipId, Friendship> friends2 = factory.createPrietenieRepository(new FriendshipValidator(users2));
        check(users2.findOne(1L) != null, "users reloaded");
        check(friends2.findOne(FriendshipId.of(2, 1)) != null, "friend reloaded canonical");
        check(friends2.findOne(FriendshipId.of(1, 2)).getDate() != null, "date reloaded");
        check(users2.findOne(3L) != null, "third user reloaded");
        svc.removeUser(1);
        check(users.findOne(1L) == null, "deleted user removed from memory");
        check(friends.findOne(FriendshipId.of(1, 2)) == null, "cascade memory");
        check(Files.readString(f).isEmpty(), "cascade file");
        check(!Files.readString(u).contains("1;Ana;Pop"), "user deleted from file");
        check(svc.communityCount() == 2, "cascade changes communities");
        expects(IllegalArgumentException.class, "null", new Runnable() {
            public void run() { users.delete(null); }
        });
        expects(IllegalArgumentException.class, "null", new Runnable() {
            public void run() { users.findOne(null); }
        });
        check(new Tuple<String, Integer>("a", 2).equals(new Tuple<String, Integer>("a", 2)), "Tuple equals");
        check(new Tuple<String, Integer>("a", 2).hashCode() == new Tuple<String, Integer>("a", 2).hashCode(), "Tuple hash");
        check(FriendshipId.of(1, 2).equals(FriendshipId.of(2, 1)), "canonical equality");
        check(FriendshipId.of(1, 2).hashCode() == FriendshipId.of(2, 1).hashCode(), "canonical hash");
        check(!new Tuple<String, Integer>("a", 2).equals("a"), "Tuple other class");
        check(!new Tuple<String, Integer>("a", null).equals(null), "Tuple null");
        RepositoryFactory memoryFactory = new RepositoryFactory(config("MEMORY", u, f));
        check(memoryFactory.getType() == RepositoryType.MEMORY, "MEMORY factory type");
        Repository<Long, User> memU = memoryFactory.createUtilizatorRepository(userVal);
        check(memU.findOne(2L) == null, "MEMORY has no loaded file data");
        memU.save(new User(20L, "Alex", "Pop"));
        check(!Files.readString(u).contains("20;Alex;Pop"), "MEMORY does not write file");
        check(memoryFactory.createPrietenieRepository(new FriendshipValidator(memU)).findAll().iterator().hasNext() == false, "empty memory friendships");
        RepositoryFactory dbFactory = new RepositoryFactory(config("DATABASE", u, f));
        check(dbFactory.getType() == RepositoryType.DATABASE, "DATABASE factory type");
        Repository<Long, User> dbU = dbFactory.createUtilizatorRepository(userVal);
        check(dbU instanceof UtilizatorDbRepository, "user DB implementation");
        check(dbFactory.createPrietenieRepository(new FriendshipValidator(dbU)) instanceof PrietenieDbRepository, "friend DB implementation");
        expects(RepositoryException.class, "No suitable driver", new Runnable() {
            public void run() { dbU.findAll(); }
        });
        Properties missingType = config("FILE", u, f);
        missingType.remove("repository.type");
        expects(RepositoryException.class, "repository.type", new Runnable() {
            public void run() { new RepositoryFactory(missingType); }
        });
        Properties unknownType = config("???", u, f);
        expects(RepositoryException.class, "necunoscut", new Runnable() {
            public void run() { new RepositoryFactory(unknownType); }
        });
        Properties missingFile = config("FILE", u, f);
        missingFile.remove("file.users");
        expects(RepositoryException.class, "file.users", new Runnable() {
            public void run() { new RepositoryFactory(missingFile); }
        });
        Path badU = dir.resolve("bad-users.txt");
        Files.writeString(badU, "42;Ana\n", StandardCharsets.UTF_8);
        expects(RepositoryException.class, "linia 1", new Runnable() {
            public void run() { new UtilizatorFileRepository(badU, userVal); }
        });
        Files.writeString(badU, "42;Ana;Pop\n42;Alex;Dan\n", StandardCharsets.UTF_8);
        expects(RepositoryException.class, "linia 2", new Runnable() {
            public void run() { new UtilizatorFileRepository(badU, userVal); }
        });
        Files.writeString(badU, "42;An4;Pop\n", StandardCharsets.UTF_8);
        expects(RepositoryException.class, "linia 1", new Runnable() {
            public void run() { new UtilizatorFileRepository(badU, userVal); }
        });
        Path badF = dir.resolve("bad-friends.txt");
        Files.writeString(badF, "2;3;data_invalida\n", StandardCharsets.UTF_8);
        expects(RepositoryException.class, "linia 1", new Runnable() {
            public void run() { new PrietenieFileRepository(badF, new FriendshipValidator(users)); }
        });
        Files.writeString(badF, "2;999;2026-10-19T10:30\n", StandardCharsets.UTF_8);
        expects(RepositoryException.class, "inexistenti", new Runnable() {
            public void run() { new PrietenieFileRepository(badF, new FriendshipValidator(users)); }
        });
        Files.writeString(badF, "3;2;2026-10-19T10:30\n", StandardCharsets.UTF_8);
        PrietenieFileRepository normalized = new PrietenieFileRepository(badF, new FriendshipValidator(users));
        check(normalized.findOne(FriendshipId.of(2, 3)) != null, "reversed line normalized");
        check(Files.readString(badF).contains("3;2"), "load does not rewrite file");
        normalized.save(new Friendship(2, 3));
        check(Files.readString(badF).contains("3;2"), "duplicate save does not rewrite file");
        normalized.delete(FriendshipId.of(2, 3));
        check(Files.readString(badF).isEmpty(), "delete writes empty file");
        check(checks >= 45, "minimum test coverage checks");
        System.out.println("TESTE LAB3: " + checks + " verificari trecute.");
    }
}
