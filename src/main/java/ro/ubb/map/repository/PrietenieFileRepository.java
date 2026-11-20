package ro.ubb.map.repository;

import java.nio.file.Path;
import java.time.LocalDateTime;
import ro.ubb.map.domain.Friendship;
import ro.ubb.map.domain.FriendshipId;
import ro.ubb.map.exception.RepositoryException;
import ro.ubb.map.validation.Validator;

/** Text-file repository for friendships: user1;user2;ISO-date. */
public final class PrietenieFileRepository extends AbstractFileRepository<FriendshipId, Friendship> {
    /** Creates a friendship file repository.
     * @param path target file
     * @param validator validator including existence of both users
     * @throws RepositoryException if the file has invalid records
     */
    public PrietenieFileRepository(Path path, Validator<Friendship> validator) {
        super(path, validator);
        loadFromFile();
    }
    /** {@inheritDoc} */
    @Override protected Friendship extractEntity(String line) {
        String[] fields = line.split(";", -1);
        if (fields.length != 3) throw new RepositoryException("3 campuri asteptate pentru prietenie");
        return new Friendship(Long.parseLong(fields[0]), Long.parseLong(fields[1]),
                LocalDateTime.parse(fields[2]));
    }
    /** {@inheritDoc} */
    @Override protected String createEntityAsString(Friendship friendship) {
        return friendship.getFirstUserId() + ";" + friendship.getSecondUserId() + ";" + friendship.getDate();
    }
}
