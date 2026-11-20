package ro.ubb.map.ui;

import java.util.*;
import java.util.stream.IntStream;
import ro.ubb.map.domain.*;
import ro.ubb.map.exception.*;
import ro.ubb.map.service.*;

/** Simple command-line user interface delegating business rules to the service. */
public final class ConsoleUI {
    private final SocialNetworkService service;
    private final Scanner scanner;

    /** Creates the UI.
     * @param service domain application service
     * @param scanner console input source
     */
    public ConsoleUI(SocialNetworkService service, Scanner scanner) {
        this.service = Objects.requireNonNull(service);
        this.scanner = Objects.requireNonNull(scanner);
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
                List<User> allUsers = service.getUsers();
                if (allUsers.isEmpty()) System.out.println("Nu exista utilizatori.");
                else {
                    allUsers.forEach(System.out::println);
                }
                break;
            case "friendships":
                List<Friendship> allFriendships = service.getFriendships();
                if (allFriendships.isEmpty()) System.out.println("Nu exista prietenii.");
                else {
                    allFriendships.forEach(System.out::println);
                }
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
                break;
            case "remove-user":
                checkArgs(p, 2, "remove-user ID");
                service.removeUser(parseId(p[1]));
                System.out.println("Utilizator si prietenii asociate sterse.");
                break;
            case "add-friend":
                checkArgs(p, 3, "add-friend ID1 ID2");
                service.addFriendship(parseId(p[1]), parseId(p[2]));
                System.out.println("Prietenie adaugata.");
                break;
            case "remove-friend":
                checkArgs(p, 3, "remove-friend ID1 ID2");
                service.removeFriendship(parseId(p[1]), parseId(p[2]));
                System.out.println("Prietenie stearsa.");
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

    private long parseId(String text) {
        try { return Long.parseLong(text); }
        catch (NumberFormatException e) { throw new ValidationException("ID-ul trebuie sa fie un numar intreg"); }
    }

    private void checkArgs(String[] args, int expected, String syntax) {
        if (args.length != expected) throw new ValidationException("Sintaxa: " + syntax);
    }

    private void showHelp() {
        System.out.println("""
            Comenzi disponibile:
              users                   - afiseaza utilizatorii
              friendships             - afiseaza prieteniile
              %s
              remove-user ID          - sterge si prieteniile utilizatorului
              add-friend ID1 ID2
              remove-friend ID1 ID2
              communities             - numarul si membrii comunitatilor
              community ID            - comunitatea unui utilizator
              most-social             - cea mai sociabila comunitate
              help                    - arata comenzile
              exit                    - inchide aplicatia
            """.formatted(service.generatesUserIds()
                ? "add-user PRENUME NUME"
                : "add-user ID PRENUME NUME"));
    }
}
