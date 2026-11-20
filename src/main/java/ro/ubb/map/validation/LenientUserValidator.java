package ro.ubb.map.validation;

import ro.ubb.map.domain.User;
import ro.ubb.map.exception.ValidationException;

/** Optional lenient validation policy used as a Strategy example. */
public final class LenientUserValidator implements Validator<User> {
    /** Creates the optional lenient validation policy. */
    public LenientUserValidator() { }
    /** Validates a user with relaxed name rules, accepting a not-yet-assigned ID.
     * @param user user to validate
     * @throws ValidationException if data is invalid
     */
    @Override public void validate(User user) {
        if (user == null) throw new ValidationException("Utilizatorul nu poate fi null");
        if (user.getId() != null && user.getId() <= 0) throw new ValidationException("ID-ul trebuie sa fie pozitiv");
        if (invalid(user.getFirstName()) || invalid(user.getLastName()))
            throw new ValidationException("Numele/prenumele trebuie sa aiba 1-100 caractere si fara randuri noi");
    }
    private boolean invalid(String text) {
        return text == null || text.isBlank() || text.length() > 100 || text.contains("\n") || text.contains("\r");
    }
}
