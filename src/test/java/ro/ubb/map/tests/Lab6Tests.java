package ro.ubb.map.tests;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.Scanner;
import java.util.stream.StreamSupport;
import ro.ubb.map.domain.Friendship;
import ro.ubb.map.domain.FriendshipId;
import ro.ubb.map.domain.User;
import ro.ubb.map.exception.NotFoundException;
import ro.ubb.map.repository.InMemoryRepository;
import ro.ubb.map.repository.PagingFriendshipRepository;
import ro.ubb.map.repository.PagingRepository;
import ro.ubb.map.repository.RepositoryFactory;
import ro.ubb.map.service.SocialNetworkService;
import ro.ubb.map.ui.ConsoleUI;
import ro.ubb.map.util.paging.Page;
import ro.ubb.map.util.paging.Pageable;
import ro.ubb.map.validation.FriendshipValidator;
import ro.ubb.map.validation.StrictUserValidator;

/** Lab 6 pagination and console tests using repository stubs, without PostgreSQL. */
public final class Lab6Tests {
    private Lab6Tests() { }
    private static int checks;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static void expects(Class<? extends Throwable> type, Runnable action) {
        checks++;
        try {
            action.run();
        } catch (Throwable thrown) {
            if (type.isInstance(thrown)) return;
            throw new AssertionError("Wrong exception: " + thrown, thrown);
        }
        throw new AssertionError("Expected " + type.getSimpleName());
    }

    private static <T> Page<T> slice(List<T> items, Pageable request) {
        long from = request.offset();
        if (from >= items.size()) return new Page<>(List.of(), items.size());
        int start = (int) from;
        int end = (int) Math.min(items.size(), from + request.pageSize());
        return new Page<>(items.subList(start, end), items.size());
    }

    private static final class PagedUsers extends InMemoryRepository<Long, User>
            implements PagingRepository<Long, User> {
        @Override
        public Page<User> findAllOnPage(Pageable pageable) {
            List<User> sorted = StreamSupport.stream(findAll().spliterator(), false)
                    .sorted(Comparator.comparing(User::getId)).toList();
            return slice(sorted, pageable);
        }
    }

    private static final class PagedFriends extends InMemoryRepository<FriendshipId, Friendship>
            implements PagingFriendshipRepository {
        private final PagedUsers users;
        private PagedFriends(PagedUsers users) { this.users = users; }

        @Override
        public Page<User> findFriendsOnPage(Long userId, Pageable pageable) {
            List<User> sorted = StreamSupport.stream(findAll().spliterator(), false)
                    .filter(f -> f.getFirstUserId() == userId || f.getSecondUserId() == userId)
                    .map(f -> users.findOne(f.getFirstUserId() == userId
                            ? f.getSecondUserId() : f.getFirstUserId()))
                    .sorted(Comparator.comparing(User::getId)).toList();
            return slice(sorted, pageable);
        }
    }

    /** Runs boundary, configuration, service and UI checks.
     * @param args unused
     */
    public static void main(String[] args) {
        expects(IllegalArgumentException.class, () -> new Pageable(-1, 3));
        expects(IllegalArgumentException.class, () -> new Pageable(0, 0));
        expects(IllegalArgumentException.class, () -> new Pageable(0, -2));
        check(new Pageable(3, 10).offset() == 30L, "offset calculation");
        check(new Pageable(Integer.MAX_VALUE, Integer.MAX_VALUE).offset() > Integer.MAX_VALUE,
                "offset uses long, not int");
        check(new Page<>(List.of(), 0).totalPages(3) == 0, "zero pages for empty data");
        check(new Page<>(List.of(), 5).totalPages(2) == 3, "ceiling page count");
        expects(IllegalArgumentException.class, () -> new Page<>(List.of(), -1));
        expects(IllegalArgumentException.class, () -> new Page<>(List.of(), 2).totalPages(0));
        expects(NullPointerException.class, () -> new Page<String>(null, 0));

        Properties config = new Properties();
        config.setProperty("repository.type", "MEMORY");
        config.setProperty("paging.pageSize", "2");
        check(new RepositoryFactory(config).getPageSize() == 2, "page size from config");
        config.setProperty("paging.pageSize", "0");
        expects(IllegalArgumentException.class, () -> new RepositoryFactory(config).getPageSize());
        config.setProperty("paging.pageSize", "abc");
        expects(IllegalArgumentException.class, () -> new RepositoryFactory(config).getPageSize());

        PagedUsers users = new PagedUsers();
        PagedFriends friends = new PagedFriends(users);
        SocialNetworkService service = new SocialNetworkService(users, friends,
                new StrictUserValidator(), new FriendshipValidator(users));
        check(service.supportsPaging(), "paging supported by both repositories");
        for (int i = 1; i <= 5; i++) {
            users.save(new User((long) i, "Ana", "Test"));
        }
        friends.save(new Friendship(1, 2));
        friends.save(new Friendship(1, 3));
        friends.save(new Friendship(1, 4));

        Page<User> first = service.getUsersOnPage(new Pageable(0, 2));
        check(first.totalNumberOfElements() == 5, "all users counted");
        check(first.elementsOnPage().size() == 2, "first page has two users");
        check(first.elementsOnPage().get(0).getId() == 1, "first page sorted by ID");
        check(service.getUsersOnPage(new Pageable(2, 2)).elementsOnPage().size() == 1,
                "last page has only one item");
        check(service.getUsersOnPage(new Pageable(3, 2)).elementsOnPage().isEmpty(),
                "page beyond last is empty");
        check(service.getUsersOnPage(new Pageable(3, 2)).totalNumberOfElements() == 5,
                "beyond-last page still reports full count");

        Page<User> friendPage = service.getFriendsOnPage(1, new Pageable(0, 2));
        check(friendPage.totalNumberOfElements() == 3, "three direct friends");
        check(friendPage.elementsOnPage().get(0).getId() == 2, "friend users returned sorted");
        check(service.getFriendsOnPage(1, new Pageable(1, 2)).elementsOnPage().get(0).getId() == 4,
                "second friends page");
        check(service.getFriendsOnPage(1, new Pageable(2, 2)).elementsOnPage().isEmpty(),
                "page after last friend is empty");
        check(service.getFriendsOnPage(5, new Pageable(0, 2)).totalNumberOfElements() == 0,
                "user without friends");
        expects(NotFoundException.class, () -> service.getFriendsOnPage(99, new Pageable(0, 2)));

        PrintStream old = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
            new ConsoleUI(service, new Scanner("help\nusers\nnext\nnext\nprev\n" +
                    "friends 1\nnext\nprev\npage 8\nfriends 5\n" +
                    "users\nadd-user 6 Ana Nou\nadd-user 7 Ana Nou\n" +
                    "remove-user 7\nupdate-user 6 Ana Schimbat\nusers\nexit\n"), 2).run();
        } finally {
            System.setOut(old);
        }
        String log = output.toString(StandardCharsets.UTF_8);
        check(log.contains("friends ID"), "new command in help");
        check(log.contains("Pagina 1 din 3"), "user page indicator");
        check(log.contains("Pagina 2 din 3"), "next page indicator");
        check(log.contains("Pagina 3 din 3"), "third page indicator");
        check(log.contains("Prietenii utilizatorului 1"), "friend page title");
        check(log.contains("Pagina 1 din 2"), "friends total pages");
        check(log.contains("Pagina 8 din 2"), "direct request after last yields empty page");
        check(log.contains("Nu exista prieteni pe aceasta pagina"), "user without friends displayed");
        check(log.contains("Pagina 1 din 4"), "page count updated after user addition");
        check(log.contains("Total: 6"), "page count updated after deletion");
        check(users.findOne(6L).getLastName().equals("Schimbat"), "update-user works");
        check(!log.contains("Eroare:"), "valid commands do not fail");
        System.out.println("Lab6Tests: " + checks + " checks OK (without PostgreSQL)");
    }
}
