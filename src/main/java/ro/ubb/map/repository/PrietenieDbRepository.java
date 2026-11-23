
package ro.ubb.map.repository;

import ro.ubb.map.domain.Friendship;
import ro.ubb.map.domain.FriendshipId;
import ro.ubb.map.domain.User;
import ro.ubb.map.util.paging.Page;
import ro.ubb.map.util.paging.Pageable;
import ro.ubb.map.exception.RepositoryException;
import ro.ubb.map.validation.Validator;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** JDBC repository for friendships stored in PostgreSQL. */
public final class PrietenieDbRepository implements PagingFriendshipRepository {

    private final Validator<Friendship> validator;
    private final String url;
    private final String user;
    private final String password;

    /**
     * Creates a repository for undirected friendships stored in PostgreSQL.
     *
     * @param validator friendship validation policy
     * @param url JDBC URL
     * @param user PostgreSQL username
     * @param password PostgreSQL password
     */
    public PrietenieDbRepository(Validator<Friendship> validator, String url,
                                 String user, String password) {
        this.validator = Objects.requireNonNull(validator);
        this.url = Objects.requireNonNull(url);
        this.user = Objects.requireNonNull(user);
        this.password = Objects.requireNonNull(password);
    }

    /**
     * @param id canonical friendship ID
     * @return friendship, or null if not found
     * @throws RepositoryException if the query fails
     */
    @Override
    public Friendship findOne(FriendshipId id) {
        if (id == null)
            throw new IllegalArgumentException("ID-ul prieteniei nu poate fi null");

        String sql = "select id1, id2, friends_from from friendships where id1 = ? and id2 = ?";

        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id.first());
            statement.setLong(2, id.second());

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return new Friendship(
                            resultSet.getLong("id1"),
                            resultSet.getLong("id2"),
                            resultSet.getTimestamp("friends_from").toLocalDateTime()
                    );
                }
                return null;
            }

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Eroare la cautarea prieteniei: " + e.getMessage(), e);
        }
    }

    /**
     * @return all friendships ordered by their user IDs
     * @throws RepositoryException if the query fails
     */
    @Override
    public Iterable<Friendship> findAll() {
        List<Friendship> friendships = new ArrayList<>();
        String sql = "select id1, id2, friends_from from friendships order by id1, id2";

        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                Friendship friendship = new Friendship(
                        resultSet.getLong("id1"),
                        resultSet.getLong("id2"),
                        resultSet.getTimestamp("friends_from").toLocalDateTime()
                );
                friendships.add(friendship);
            }

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Eroare la citirea prieteniilor: " + e.getMessage(), e);
        }

        return friendships;
    }

    /** {@inheritDoc}
     * Loads just one page of direct friends with a JOIN, not Java-side filtering.
     */
    @Override
    public Page<User> findFriendsOnPage(Long userId, Pageable pageable) {
        Objects.requireNonNull(userId, "ID utilizator lipsa");
        Objects.requireNonNull(pageable, "Lipseste cererea de paginare");
        String countSql = "select count(*) from friendships where id1 = ? or id2 = ?";
        String pageSql = "select u.id, u.first_name, u.last_name "
                + "from friendships f "
                + "join users u on ((f.id1 = ? and u.id = f.id2) "
                + "or (f.id2 = ? and u.id = f.id1)) "
                + "order by u.id limit ? offset ?";
        List<User> result = new ArrayList<>();

        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement countStatement = connection.prepareStatement(countSql);
             PreparedStatement pageStatement = connection.prepareStatement(pageSql)) {

            countStatement.setLong(1, userId);
            countStatement.setLong(2, userId);
            long total;
            try (ResultSet counts = countStatement.executeQuery()) {
                counts.next();
                total = counts.getLong(1);
            }

            pageStatement.setLong(1, userId);
            pageStatement.setLong(2, userId);
            pageStatement.setInt(3, pageable.pageSize());
            pageStatement.setLong(4, pageable.offset());
            try (ResultSet rows = pageStatement.executeQuery()) {
                while (rows.next()) {
                    result.add(new User(rows.getLong("id"),
                            rows.getString("first_name"), rows.getString("last_name")));
                }
            }
            return new Page<>(result, total);
        } catch (SQLException e) {
            throw new RepositoryException("Eroare la paginarea prietenilor: " + e.getMessage(), e);
        }
    }

    /**
     * @param entity friendship to insert
     * @return null on success, or the existing friendship if duplicate
     * @throws RepositoryException if insertion fails
     */
    @Override
    public Friendship save(Friendship entity) {
        if (entity == null)
            throw new IllegalArgumentException("Prietenia nu poate fi null");

        validator.validate(entity);

        String sql = "insert into friendships (id1, id2, friends_from) values (?, ?, ?) "
                + "on conflict (id1, id2) do nothing";

        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, entity.getFirstUserId());
            statement.setLong(2, entity.getSecondUserId());
            statement.setTimestamp(3, Timestamp.valueOf(entity.getDate()));

            int rows = statement.executeUpdate();
            if (rows == 0)
                return findOne(entity.getId());
            return null;

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Eroare la adaugarea prieteniei: " + e.getMessage(), e);
        }
    }

    /**
     * @param id friendship ID to remove
     * @return deleted friendship, or null if it did not exist
     * @throws RepositoryException if deletion fails
     */
    @Override
    public Friendship delete(FriendshipId id) {
        if (id == null)
            throw new IllegalArgumentException("ID-ul prieteniei nu poate fi null");

        Friendship existing = findOne(id);
        if (existing == null)
            return null;

        String sql = "delete from friendships where id1 = ? and id2 = ?";

        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id.first());
            statement.setLong(2, id.second());

            int rows = statement.executeUpdate();
            return rows == 0 ? null : existing;

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Eroare la stergerea prieteniei: " + e.getMessage(), e);
        }
    }

    /**
     * @param entity friendship with an updated date
     * @return null on success, or entity if the friendship was absent
     * @throws RepositoryException if the update fails
     */
    @Override
    public Friendship update(Friendship entity) {
        if (entity == null)
            throw new IllegalArgumentException("Prietenia nu poate fi null");

        validator.validate(entity);

        String sql = "update friendships set friends_from = ? where id1 = ? and id2 = ?";

        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setTimestamp(1, Timestamp.valueOf(entity.getDate()));
            statement.setLong(2, entity.getFirstUserId());
            statement.setLong(3, entity.getSecondUserId());

            int rows = statement.executeUpdate();
            return rows == 0 ? entity : null;

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Eroare la actualizarea prieteniei: " + e.getMessage(), e);
        }
    }
}
