package ro.ubb.map.validation;

import ro.ubb.map.domain.Friendship;
import ro.ubb.map.domain.User;
import ro.ubb.map.exception.ValidationException;
import ro.ubb.map.repository.Repository;

/** Friendship strategy: validates IDs and optionally checks user existence. */
public final class FriendshipValidator implements Validator<Friendship> {
    private final Repository<Long, User> users;

    /** Creates an ID-only validator (useful for standalone tests). */
    public FriendshipValidator() { users = null; }

    /** Enables referential validation during file loading and persistence.
     * @param users abstract user repository
     */
    public FriendshipValidator(Repository<Long, User> users) { this.users = users; }

    /** {@inheritDoc} */
    @Override public void validate(Friendship f) {
        if (f == null) throw new ValidationException("Prietenia lipseste");
        if (f.getFirstUserId() <= 0 || f.getSecondUserId() <= 0)
            throw new ValidationException("ID-uri invalide la prietenie");
        if (users != null && (users.findOne(f.getFirstUserId()) == null ||
                users.findOne(f.getSecondUserId()) == null)) {
            throw new ValidationException("Prietenia " + f.getId()
                    + " face referire la utilizatori inexistenti");
        }
    }
}
