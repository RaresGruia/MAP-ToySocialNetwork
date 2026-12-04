package ro.ubb.map.repository;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Locale;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.Properties;
import ro.ubb.map.domain.Friendship;
import ro.ubb.map.domain.FriendshipId;
import ro.ubb.map.domain.User;
import ro.ubb.map.exception.RepositoryException;
import ro.ubb.map.validation.Validator;

/** Simple Factory: the only production class that knows concrete repositories. */
public final class RepositoryFactory {
    private final Properties properties;
    private final RepositoryType type;

    /** Loads classpath config.properties with try-with-resources.
     * @throws RepositoryException if configuration is missing, invalid or unreadable
     */
    public RepositoryFactory() {
        this(loadProperties());
    }

    /** Allows testing with provided properties.
     * @param properties configuration properties
     * @throws RepositoryException if settings are incomplete or invalid
     */
    public RepositoryFactory(Properties properties) {
        this.properties = new Properties();
        this.properties.putAll(properties);
        String name = require("repository.type").toUpperCase(Locale.ROOT);
        try {
            type = RepositoryType.valueOf(name);
        } catch (IllegalArgumentException ex) {
            throw new RepositoryException("repository.type necunoscut: " + name, ex);
        }
        Map<RepositoryType, List<String>> required = new EnumMap<>(RepositoryType.class);
        required.put(RepositoryType.MEMORY, List.of());
        required.put(RepositoryType.FILE, List.of("file.users", "file.friendships"));
        required.put(RepositoryType.DATABASE, List.of("db.url", "db.user", "db.password"));
        required.get(type).forEach(this::require);
    }

    private static Properties loadProperties() {
        Properties p = new Properties();
        try (InputStream input = RepositoryFactory.class.getClassLoader()
                .getResourceAsStream("config.properties")) {
            if (input == null) throw new RepositoryException("Lipseste src/main/resources/config.properties");
            p.load(input);
            return p;
        } catch (IOException ex) {
            throw new RepositoryException("Nu se poate citi config.properties", ex);
        }
    }

    private String require(String key) {
        String value = properties.getProperty(key);
        if (value == null || value.trim().isEmpty())
            throw new RepositoryException("Lipseste setarea obligatorie " + key + " in config.properties");
        return value.trim();
    }

    /** Reports the configured mode.
     * @return selected repository type
     */
    public RepositoryType getType() { return type; }

    /** Reads the required page size for DATABASE mode.
     * @return positive number of rows per page
     * @throws IllegalArgumentException if the size is not a positive integer
     * @throws RepositoryException if the setting is missing
     */
    public int getPageSize() {
        String text = require("paging.pageSize");
        try {
            int pageSize = Integer.parseInt(text);
            if (pageSize <= 0)
                throw new IllegalArgumentException("paging.pageSize trebuie sa fie pozitiv");
            return pageSize;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("paging.pageSize trebuie sa fie un numar intreg", e);
        }
    }

    /** Creates the user repository.
     * @param validator validation policy
     * @return abstract user repository
     * @throws RepositoryException on configuration/file problems
     */
    public Repository<Long, User> createUtilizatorRepository(Validator<User> validator) {
        Map<RepositoryType, Supplier<Repository<Long, User>>> creators =
                new EnumMap<>(RepositoryType.class);
        creators.put(RepositoryType.MEMORY, InMemoryRepository::new);
        creators.put(RepositoryType.FILE, () ->
                new UtilizatorFileRepository(Path.of(require("file.users")), validator));
        creators.put(RepositoryType.DATABASE, () ->
                new UtilizatorDbRepository(validator,
                        require("db.url"), require("db.user"), require("db.password")));
        return creators.get(type).get();
    }

    /** Creates a PostgreSQL-backed repository for persistent friend requests.
     * @return JDBC repository for invitations
     * @throws IllegalStateException unless DATABASE mode is selected
     */
    public FriendRequestRepository createCererePrietenieRepository() {
        if (type != RepositoryType.DATABASE)
            throw new IllegalStateException("Lab 7 foloseste PostgreSQL (repository.type=DATABASE)");
        return new CererePrietenieDbRepository(require("db.url"), require("db.user"), require("db.password"));
    }

    /** Creates the friendship repository.
     * @param validator validation policy
     * @return abstract friendship repository
     * @throws RepositoryException on configuration/file problems
     */
    public Repository<FriendshipId, Friendship> createPrietenieRepository(Validator<Friendship> validator) {
        Map<RepositoryType, Supplier<Repository<FriendshipId, Friendship>>> creators =
                new EnumMap<>(RepositoryType.class);
        creators.put(RepositoryType.MEMORY, InMemoryRepository::new);
        creators.put(RepositoryType.FILE, () ->
                new PrietenieFileRepository(Path.of(require("file.friendships")), validator));
        creators.put(RepositoryType.DATABASE, () ->
                new PrietenieDbRepository(validator,
                        require("db.url"), require("db.user"), require("db.password")));
        return creators.get(type).get();
    }
}
