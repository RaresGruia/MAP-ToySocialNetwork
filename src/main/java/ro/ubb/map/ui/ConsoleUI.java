package ro.ubb.map.ui;

import java.util.*;
import java.util.stream.IntStream;
import ro.ubb.map.domain.*;
import ro.ubb.map.exception.*;
import ro.ubb.map.service.*;
import ro.ubb.map.util.paging.Page;
import ro.ubb.map.util.paging.Pageable;

/** Console user interface; pagination is available only for DATABASE mode. */
public final class ConsoleUI {
    private final SocialNetworkService service;
    private final Scanner scanner;
    private final int pageSize;

    private enum View { NONE, USERS, FRIENDS }
    private View view = View.NONE;
    private int pageNumber = 0; // internally zero-based
    private long viewedUserId;
    private long totalPages = 1;

    /** Creates the UI with a default page size of three for older callers.
     * @param service domain application service
     * @param scanner console input source
     */
    public ConsoleUI(SocialNetworkService service, Scanner scanner) {
        this(service, scanner, 3);
    }

    /** Creates the UI with the configured page size.
     * @param service domain application service
     * @param scanner console input source
     * @param pageSize positive size of a page, from config.properties
     * @throws IllegalArgumentException if pageSize is not positive
     */
    public ConsoleUI(SocialNetworkService service, Scanner scanner, int pageSize) {
        this.service = Objects.requireNonNull(service);
        this.scanner = Objects.requireNonNull(scanner);
        if (pageSize <= 0) throw new IllegalArgumentException("Marimea paginii trebuie sa fie pozitiva");
        this.pageSize = pageSize;
    }

    /** Reads commands until exit or end-of-input. */
    public void run() {
        System.out.println("MAP ToySocialNetwork | tastati 'help' pentru comenzi");
        while (true) {
            System.out.print("map> ");
            if (!scanner.hasNextLine()) { System.out.println(); break; }
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) continue;
            if (line.equalsIgnoreCase("exit") || line.equalsIgnoreCase("quit")) break;
            try {
                process(line);
            } catch (ValidationException | AlreadyExistsException | NotFoundException |
                     RepositoryException | IllegalArgumentException | UnsupportedOperationException ex) {
                System.out.println("Eroare: " + ex.getMessage());
            }
        }
        System.out.println("La revedere!");
    }

    private void process(String line) {
        String[] p = line.split("\\s+");
        switch (p[0].toLowerCase(Locale.ROOT)) {
            case "help":
                showHelp();
                break;
            case "users":
                checkArgs(p, 1, "users");
                if (service.supportsPaging()) {
                    view = View.USERS;
                    pageNumber = 0;
                    showCurrentPage();
                } else {
                    List<User> allUsers = service.getUsers();
                    if (allUsers.isEmpty()) System.out.println("Nu exista utilizatori.");
                    else allUsers.forEach(System.out::println);
                }
                break;
            case "friends":
                checkArgs(p, 2, "friends ID");
                if (!service.supportsPaging())
                    throw new UnsupportedOperationException("Lista paginata de prieteni este doar in DATABASE");
                long id = parseId(p[1]);
                // Only change the current view after checking that the user exists.
                Page<User> friends = service.getFriendsOnPage(id, new Pageable(0, pageSize));
                viewedUserId = id;
                view = View.FRIENDS;
                pageNumber = 0;
                displayPage(friends);
                break;
            case "next":
                checkArgs(p, 1, "next");
                requireActivePage();
                // Refresh the total quietly in case rows were added since last display.
                Page<User> latest = fetchCurrentPage();
                totalPages = Math.max(1, latest.totalPages(pageSize));
                if ((long) pageNumber + 1 >= totalPages) {
                    System.out.println("Esti deja la ultima pagina.");
                } else {
                    pageNumber++;
                    showCurrentPage();
                }
                break;
            case "prev":
                checkArgs(p, 1, "prev");
                requireActivePage();
                if (pageNumber == 0) {
                    System.out.println("Esti deja la prima pagina.");
                } else {
                    pageNumber--;
                    showCurrentPage();
                }
                break;
            case "page":
                checkArgs(p, 2, "page NUMAR");
                requireActivePage();
                int requested = parsePage(p[1]);
                pageNumber = requested - 1;
                // Even a page beyond the end is legal and displays zero rows.
                showCurrentPage(true);
                break;
            case "friendships":
                List<Friendship> allFriendships = service.getFriendships();
                if (allFriendships.isEmpty()) System.out.println("Nu exista prietenii.");
                else allFriendships.forEach(System.out::println);
                break;
            case "add-user":
                if (service.generatesUserIds()) {
                    checkArgs(p, 3, "add-user PRENUME NUME");
                    User created = service.addUser(p[1], p[2]);
                    System.out.println("Utilizator adaugat cu ID-ul " + created.getId());
                } else {
                    checkArgs(p, 4, "add-user ID PRENUME NUME");
                    service.addUser(parseId(p[1]), p[2], p[3]);
                    System.out.println("Utilizator adaugat.");
                }
                refreshCurrentPage();
                break;
            case "update-user":
                checkArgs(p, 4, "update-user ID PRENUME NUME");
                service.updateUser(parseId(p[1]), p[2], p[3]);
                System.out.println("Utilizator actualizat.");
                refreshCurrentPage();
                break;
            case "remove-user":
                checkArgs(p, 2, "remove-user ID");
                long removedId = parseId(p[1]);
                service.removeUser(removedId);
                System.out.println("Utilizator si prietenii asociate sterse.");
                if (view == View.FRIENDS && viewedUserId == removedId) {
                    view = View.NONE; // the owner of this friend list no longer exists
                } else {
                    refreshCurrentPage();
                }
                break;
            case "add-friend":
                checkArgs(p, 3, "add-friend ID1 ID2");
                service.addFriendship(parseId(p[1]), parseId(p[2]));
                System.out.println("Prietenie adaugata.");
                refreshCurrentPage();
                break;
            case "remove-friend":
                checkArgs(p, 3, "remove-friend ID1 ID2");
                service.removeFriendship(parseId(p[1]), parseId(p[2]));
                System.out.println("Prietenie stearsa.");
                refreshCurrentPage();
                break;
            case "communities":
                List<List<Long>> communities = service.getCommunities();
                System.out.println("Numar comunitati: " + communities.size());
                IntStream.range(0, communities.size()).forEach(i ->
                    System.out.println("  Comunitatea " + (i + 1) + ": " + communities.get(i)));
                break;
            case "community":
                checkArgs(p, 2, "community ID");
                System.out.println("Comunitatea utilizatorului: " + service.communityOf(parseId(p[1])));
                break;
            case "most-social":
                Optional<CommunityInfo> info = service.mostSociableCommunity();
                info.ifPresentOrElse(best -> {
                    System.out.println("Cea mai sociabila comunitate: " + best.members());
                    System.out.println("Cel mai lung drum simplu: " + best.longestPath());
                    System.out.println("Lungime (muchii): " + best.pathLength());
                }, () -> System.out.println("Nu exista utilizatori."));
                break;
            default:
                System.out.println("Comanda necunoscuta. Tastati help.");
        }
    }

    /** Rejects pagination commands before selecting a paginated view.
     * @throws UnsupportedOperationException outside DATABASE mode
     * @throws IllegalArgumentException if no list has been selected
     */
    private void requireActivePage() {
        if (!service.supportsPaging())
            throw new UnsupportedOperationException("Paginarea este disponibila doar in DATABASE");
        if (view == View.NONE)
            throw new IllegalArgumentException("Deschide mai intai 'users' sau 'friends ID'");
    }

    /** Refreshes visible totals after data changes, when paging is active. */
    private void refreshCurrentPage() {
        if (service.supportsPaging() && view != View.NONE) showCurrentPage();
    }

    /** Loads the current user/friend page through the service.
     * @return current page including total row count
     */
    private Page<User> fetchCurrentPage() {
        Pageable pageable = new Pageable(pageNumber, pageSize);
        return view == View.USERS
                ? service.getUsersOnPage(pageable)
                : service.getFriendsOnPage(viewedUserId, pageable);
    }

    /** Shows the current page, clamping after deletion when necessary. */
    private void showCurrentPage() { showCurrentPage(false); }

    /** Shows the selected page, optionally preserving a request past the last page.
     * @param allowPageBeyondLast true for explicit requests to a non-existent page
     */
    private void showCurrentPage(boolean allowPageBeyondLast) {
        if (view == View.NONE) return;
        Page<User> result = fetchCurrentPage();
        long actualPages = Math.max(1, result.totalPages(pageSize));
        // After a deletion, the currently selected page might no longer exist.
        if (!allowPageBeyondLast && (long) pageNumber >= actualPages) {
            pageNumber = (int) Math.min(Integer.MAX_VALUE, actualPages - 1);
            result = fetchCurrentPage();
        }
        displayPage(result);
    }

    /** Prints the page contents and one-based page indicator.
     * @param result page retrieved by the service
     */
    private void displayPage(Page<User> result) {
        totalPages = Math.max(1, result.totalPages(pageSize));
        if (view == View.FRIENDS)
            System.out.println("Prietenii utilizatorului " + viewedUserId + ":");
        if (result.elementsOnPage().isEmpty()) {
            System.out.println(view == View.FRIENDS
                    ? "Nu exista prieteni pe aceasta pagina."
                    : "Nu exista utilizatori pe aceasta pagina.");
        } else {
            result.elementsOnPage().forEach(System.out::println);
        }
        System.out.println("Pagina " + ((long) pageNumber + 1) + " din " + totalPages
                + " | Total: " + result.totalNumberOfElements());
    }

    /** Parses a one-based page number typed by a user.
     * @param text number in decimal notation
     * @return positive one-based page number
     * @throws IllegalArgumentException if text is not a positive integer
     */
    private int parsePage(String text) {
        try {
            int number = Integer.parseInt(text);
            if (number < 1) throw new IllegalArgumentException("Numarul paginii trebuie sa fie cel putin 1");
            return number;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Numarul paginii trebuie sa fie un intreg", e);
        }
    }

    private long parseId(String text) {
        try { return Long.parseLong(text); }
        catch (NumberFormatException e) { throw new ValidationException("ID-ul trebuie sa fie un numar intreg"); }
    }

    private void checkArgs(String[] args, int expected, String syntax) {
        if (args.length != expected) throw new ValidationException("Sintaxa: " + syntax);
    }

    private void showHelp() {
        String add = service.generatesUserIds()
                ? "add-user PRENUME NUME"
                : "add-user ID PRENUME NUME";
        System.out.println("Comenzi disponibile:");
        System.out.println("  users                   - afiseaza utilizatorii" +
                (service.supportsPaging() ? " pe pagini" : ""));
        System.out.println("  friendships             - afiseaza prieteniile");
        System.out.println("  " + add);
        System.out.println("  update-user ID PRENUME NUME - modifica un utilizator");
        System.out.println("  remove-user ID          - sterge si prieteniile utilizatorului");
        System.out.println("  add-friend ID1 ID2");
        System.out.println("  remove-friend ID1 ID2");
        if (service.supportsPaging()) {
            System.out.println("  friends ID              - prietenii utilizatorului, pe pagini");
            System.out.println("  next / prev             - pagina urmatoare / anterioara");
            System.out.println("  page NUMAR              - acceseaza direct o pagina (de la 1)");
        }
        System.out.println("  communities             - numarul si membrii comunitatilor");
        System.out.println("  community ID            - comunitatea unui utilizator");
        System.out.println("  most-social             - cea mai sociabila comunitate");
        System.out.println("  help                    - arata comenzile");
        System.out.println("  exit                    - inchide aplicatia");
    }
}
