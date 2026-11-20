package ro.ubb.map.exception;
/** Unchecked exception for invalid entity data. */
public class ValidationException extends RuntimeException {
    /** Creates an error for invalid entity data.
     * @param message user-readable explanation
     */
    public ValidationException(String message) { super(message); }
}
