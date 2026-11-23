package ro.ubb.map.app;

import java.util.Scanner;
import ro.ubb.map.domain.Friendship;
import ro.ubb.map.domain.FriendshipId;
import ro.ubb.map.domain.User;
import ro.ubb.map.exception.RepositoryException;
import ro.ubb.map.repository.Repository;
import ro.ubb.map.repository.RepositoryFactory;
import ro.ubb.map.repository.RepositoryType;
import ro.ubb.map.service.SocialNetworkService;
import ro.ubb.map.ui.ConsoleUI;
import ro.ubb.map.validation.FriendshipValidator;
import ro.ubb.map.validation.StrictUserValidator;
import ro.ubb.map.validation.Validator;

/** Composes the application using only repository abstractions. */
public final class Main {
    private Main() { }

    /** Starts the console application.
     * @param args unused; all persistence settings come from config.properties
     */
    public static void main(String[] args) {
        try {
            RepositoryFactory factory = new RepositoryFactory();
            // Lab 4: one additional validation rule, written without a new class.
            Validator<User> userValidator = new StrictUserValidator().andThen(user -> {
                if (!Character.isUpperCase(user.getFirstName().charAt(0)))
                    throw new ro.ubb.map.exception.ValidationException(
                            "Prenumele trebuie sa inceapa cu litera mare");
            });
            Repository<Long, User> users = factory.createUtilizatorRepository(userValidator);

            Validator<Friendship> friendshipValidator = new FriendshipValidator(users);

            Repository<FriendshipId, Friendship> friendships =
                    factory.createPrietenieRepository(friendshipValidator);

            SocialNetworkService service = new SocialNetworkService(users, friendships,
                    userValidator, friendshipValidator);

            System.out.println("Mod persistenta: " + factory.getType());

            int pageSize = factory.getType() == RepositoryType.DATABASE
                    ? factory.getPageSize() : 3;
            new ConsoleUI(service, new Scanner(System.in), pageSize).run();

        } catch (RepositoryException | UnsupportedOperationException | IllegalArgumentException ex) {
            System.err.println("Pornirea a fost oprita: " + ex.getMessage());
        }
    }
}
