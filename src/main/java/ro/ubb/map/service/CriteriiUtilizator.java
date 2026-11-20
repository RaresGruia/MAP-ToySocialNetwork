package ro.ubb.map.service;

import java.util.function.Predicate;
import ro.ubb.map.domain.User;

/** Reusable conditions for searching users. */
public final class CriteriiUtilizator {
    private CriteriiUtilizator() { }

    /** Selects users having the requested last name.
     * @param nume searched last name
     * @return matching predicate
     */
    public static Predicate<User> numeEste(String nume) {
        return user -> user.getLastName().equalsIgnoreCase(nume);
    }

    /** Selects users whose first name starts with a prefix.
     * @param prefix searched prefix
     * @return matching predicate
     */
    public static Predicate<User> prenumeIncepeCu(String prefix) {
        return user -> user.getFirstName().startsWith(prefix);
    }

    /** Checks that the ID is positive (example of a static method reference).
     * @param user user to check
     * @return true for a positive ID
     */
    public static boolean idPozitiv(User user) {
        return user.getId() > 0;
    }
}
