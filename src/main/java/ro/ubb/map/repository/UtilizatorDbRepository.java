package ro.ubb.map.repository;

import ro.ubb.map.domain.User;
import ro.ubb.map.exception.RepositoryException;
import ro.ubb.map.validation.Validator;
import ro.ubb.map.util.paging.Page;
import ro.ubb.map.util.paging.Pageable;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** JDBC repository for users stored in PostgreSQL. */
public final class UtilizatorDbRepository implements PagingRepository<Long, User> {
    private final Validator<User> validator;
    private final String url;
    private final String user;
    private final String password;

    /** Creates a database-backed user repository.
     * @param validator user validation policy
     * @param url JDBC connection URL
     * @param user PostgreSQL username
     * @param password PostgreSQL password
     */
    public UtilizatorDbRepository(Validator<User> validator, String url,
                                 String user, String password) {
        this.validator = Objects.requireNonNull(validator);
        this.url = Objects.requireNonNull(url);
        this.user = Objects.requireNonNull(user);
        this.password = Objects.requireNonNull(password);
    }

    /** {@inheritDoc} */
    @Override
    public boolean generatesIds() { return true; }

    /** {@inheritDoc} */
    @Override
    public User findOne(Long id) {
        if (id == null)
            throw new IllegalArgumentException("ID-ul nu poate fi null");
        String sql = "select id, first_name, last_name from users where id = ?";
        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next())
                    return new User(resultSet.getLong("id"),
                            resultSet.getString("first_name"), resultSet.getString("last_name"));
                return null;
            }
        } catch (SQLException e) {
            throw new RepositoryException("Eroare la cautarea utilizatorului: " + e.getMessage(), e);
        }
    }

    /** {@inheritDoc} */
    @Override
    public Iterable<User> findAll() {
        List<User> users = new ArrayList<>();
        String sql = "select id, first_name, last_name from users order by id";
        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                users.add(new User(resultSet.getLong("id"),
                        resultSet.getString("first_name"), resultSet.getString("last_name")));
            }
        } catch (SQLException e) {
            throw new RepositoryException("Eroare la citirea utilizatorilor: " + e.getMessage(), e);
        }
        return users;
    }

    /** {@inheritDoc}
     * Both count and page SELECT run on the same JDBC connection.
     */
    @Override
    public Page<User> findAllOnPage(Pageable pageable) {
        Objects.requireNonNull(pageable, "Lipseste cererea de paginare");
        String countSql = "select count(*) from users";
        String pageSql = "select id, first_name, last_name from users "
                + "order by id limit ? offset ?";
        List<User> result = new ArrayList<>();

        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement countStatement = connection.prepareStatement(countSql);
             PreparedStatement pageStatement = connection.prepareStatement(pageSql)) {

            long total;
            try (ResultSet counts = countStatement.executeQuery()) {
                counts.next();
                total = counts.getLong(1);
            }

            pageStatement.setInt(1, pageable.pageSize());
            pageStatement.setLong(2, pageable.offset());
            try (ResultSet rows = pageStatement.executeQuery()) {
                while (rows.next()) {
                    result.add(new User(rows.getLong("id"),
                            rows.getString("first_name"), rows.getString("last_name")));
                }
            }
            return new Page<>(result, total);
        } catch (SQLException e) {
            throw new RepositoryException("Eroare la paginarea utilizatorilor: " + e.getMessage(), e);
        }
    }

    /** Inserts a user without specifying an ID; updates the object with the DB-generated ID.
     * @param entity new user with a null ID
     * @return null on success; existing user for a duplicate ID
     * @throws RepositoryException if the database fails
     */
    @Override
    public User save(User entity) {
        if (entity == null)
            throw new IllegalArgumentException("Utilizatorul nu poate fi null");
        validator.validate(entity);
        if (entity.getId() != null) {
            User existing = findOne(entity.getId());
            if (existing != null) return existing;
            throw new IllegalArgumentException("In DATABASE utilizatorul nou nu trebuie sa aiba ID");
        }

        String sql = "insert into users (first_name, last_name) values (?, ?)";
        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, entity.getFirstName());
            statement.setString(2, entity.getLastName());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next())
                    throw new RepositoryException("Baza de date nu a returnat ID-ul utilizatorului");
                long generatedId = keys.getLong(1);
                if (generatedId <= 0)
                    throw new RepositoryException("ID generat invalid: " + generatedId);
                entity.setId(generatedId);
            }
            return null;
        } catch (SQLException e) {
            throw new RepositoryException("Eroare la adaugarea utilizatorului: " + e.getMessage(), e);
        }
    }

    /**
     * Updates the name of an existing user; does not change the identity column.
     *
     * @param entity replacement user carrying an existing ID
     * @return null if updated, or the supplied entity if no row matches
     * @throws IllegalArgumentException if the user or ID is null
     * @throws ro.ubb.map.exception.ValidationException if user data is invalid
     * @throws RepositoryException if the database update fails
     */
    @Override
    public User update(User entity) {
        if (entity == null || entity.getId() == null)
            throw new IllegalArgumentException("Actualizarea necesita ID existent");
        validator.validate(entity);
        String sql = "update users set first_name = ?, last_name = ? where id = ?";
        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, entity.getFirstName());
            statement.setString(2, entity.getLastName());
            statement.setLong(3, entity.getId());
            int rows = statement.executeUpdate();
            return rows == 0 ? entity : null;
        } catch (SQLException e) {
            throw new RepositoryException("Eroare la actualizarea utilizatorului: " + e.getMessage(), e);
        }
    }

    /**
     * Deletes a user. Foreign keys with ON DELETE CASCADE remove its friendships.
     *
     * @param id identifier to remove
     * @return deleted user or null when no such user exists
     * @throws IllegalArgumentException if ID is null
     * @throws RepositoryException if the database delete fails
     */
    @Override
    public User delete(Long id) {
        if (id == null)
            throw new IllegalArgumentException("ID-ul nu poate fi null");
        User existing = findOne(id);
        if (existing == null) return null;
        String sql = "delete from users where id = ?";
        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            int rows = statement.executeUpdate();
            return rows == 0 ? null : existing;
        } catch (SQLException e) {
            throw new RepositoryException("Eroare la stergerea utilizatorului: " + e.getMessage(), e);
        }
    }
}
