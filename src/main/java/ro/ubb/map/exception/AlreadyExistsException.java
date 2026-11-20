package ro.ubb.map.exception;
/** Unchecked exception for duplicate entities. */
public class AlreadyExistsException extends RuntimeException {
    /** Creates an error for duplicate entities.
     * @param message user-readable explanation
     */
    public AlreadyExistsException(String message) { super(message); }
}
