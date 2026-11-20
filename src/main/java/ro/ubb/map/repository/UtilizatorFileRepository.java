package ro.ubb.map.repository;

import java.nio.file.Path;
import ro.ubb.map.domain.User;
import ro.ubb.map.exception.RepositoryException;
import ro.ubb.map.validation.Validator;

/** Text-file repository for users: id;firstName;lastName. */
public final class UtilizatorFileRepository extends AbstractFileRepository<Long, User> {
    /** Creates a user file repository.
     * @param path target path
     * @param validator required user validator
     * @throws RepositoryException if existing data is corrupt
     */
    public UtilizatorFileRepository(Path path, Validator<User> validator) {
        super(path, validator);
        loadFromFile();
    }
    /** {@inheritDoc} */
    @Override protected User extractEntity(String line) {
        String[] fields = line.split(";", -1);
        if (fields.length != 3) throw new RepositoryException("3 campuri asteptate pentru utilizator");
        return new User(Long.parseLong(fields[0]), fields[1], fields[2]);
    }
    /** {@inheritDoc} */
    @Override protected String createEntityAsString(User user) {
        return user.getId() + ";" + user.getFirstName() + ";" + user.getLastName();
    }
}
