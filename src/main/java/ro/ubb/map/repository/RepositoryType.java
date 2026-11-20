package ro.ubb.map.repository;

/** Supported persistence modes; DATABASE is a deliberate Lab 4 placeholder. */
public enum RepositoryType {
    /** Volatile in-memory storage. */
    MEMORY,
    /** UTF-8 text files. */
    FILE,
    /** JDBC placeholder reserved for Lab 4. */
    DATABASE
}
