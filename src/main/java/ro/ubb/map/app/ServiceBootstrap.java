package ro.ubb.map.app;

import ro.ubb.map.domain.Friendship;
import ro.ubb.map.domain.FriendshipId;
import ro.ubb.map.domain.User;
import ro.ubb.map.exception.ValidationException;
import ro.ubb.map.repository.FriendRequestRepository;
import ro.ubb.map.repository.Repository;
import ro.ubb.map.repository.RepositoryFactory;
import ro.ubb.map.repository.RepositoryType;
import ro.ubb.map.service.SocialNetworkService;
import ro.ubb.map.validation.FriendshipValidator;
import ro.ubb.map.validation.StrictUserValidator;
import ro.ubb.map.validation.Validator;

/** Creates JavaFX business services through the existing Lab 6 RepositoryFactory. */
public final class ServiceBootstrap {
    private ServiceBootstrap() { }

    /** Composes database-backed users, friendships and friend requests.
     * @param factory loaded repository configuration
     * @return service observed by JavaFX controllers
     */
    public static SocialNetworkService create(RepositoryFactory factory) {
        if (factory.getType() != RepositoryType.DATABASE)
            throw new IllegalArgumentException(
                    "Lab 7 JavaFX necesita repository.type=DATABASE in config.properties");
        Validator<User> userValidator = new StrictUserValidator().andThen(user -> {
            if (!Character.isUpperCase(user.getFirstName().charAt(0)))
                throw new ValidationException("Prenumele trebuie sa inceapa cu litera mare");
        });
        Repository<Long, User> users = factory.createUtilizatorRepository(userValidator);
        Validator<Friendship> friendshipValidator = new FriendshipValidator(users);
        Repository<FriendshipId, Friendship> friendships =
                factory.createPrietenieRepository(friendshipValidator);
        FriendRequestRepository requests = factory.createCererePrietenieRepository();
        return new SocialNetworkService(users, friendships, userValidator,
                friendshipValidator, requests);
    }
}
