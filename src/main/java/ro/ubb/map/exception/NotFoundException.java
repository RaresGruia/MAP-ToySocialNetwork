package ro.ubb.map.exception;
/** Unchecked exception for missing entities. */
public class NotFoundException extends RuntimeException {
    /** Creates an error for missing entities.
     * @param message user-readable explanation
     */
    public NotFoundException(String message) { super(message); }
}
