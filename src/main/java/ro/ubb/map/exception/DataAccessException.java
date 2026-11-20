package ro.ubb.map.exception;

/** Backward-compatible persistence exception used in the service layer. */
public class DataAccessException extends RepositoryException {
    /** Creates a service-level data error.
     * @param message description
     */
    public DataAccessException(String message) { super(message); }
    /** Creates a chained service-level data error.
     * @param message description
     * @param cause original failure
     */
    public DataAccessException(String message, Throwable cause) { super(message, cause); }
}
