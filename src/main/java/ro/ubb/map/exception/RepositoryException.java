package ro.ubb.map.exception;

/** Unchecked persistence or configuration failure. */
public class RepositoryException extends RuntimeException {
    /** Creates a failure without a nested exception.
     * @param message user-readable explanation
     */
    public RepositoryException(String message) { super(message); }
    /** Creates a chained persistence failure.
     * @param message user-readable explanation
     * @param cause original low-level error (exception chaining)
     */
    public RepositoryException(String message, Throwable cause) { super(message, cause); }
}
