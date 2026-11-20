package ro.ubb.map.validation;

import ro.ubb.map.domain.User;
import ro.ubb.map.exception.ValidationException;

/** Strict validation: a positive ID when assigned, and 2-40 character names. */
public final class StrictUserValidator implements Validator<User> {
    /** Creates the strict validation policy. */
    public StrictUserValidator() { }
    /** Validates existing users and new users before database-generated IDs.
     * @param user user to validate; a null ID is permitted only before persistence
     * @throws ValidationException if names or assigned ID are invalid
     */
    @Override public void validate(User user) {
        if (user == null) throw new ValidationException("Utilizatorul nu poate fi null");
        if (user.getId() != null && user.getId() <= 0) throw new ValidationException("ID-ul trebuie sa fie pozitiv");
        validateName(user.getFirstName(), "Prenumele");
        validateName(user.getLastName(), "Numele");
    }

    private void validateName(String name, String field) {
        if (name == null || name.isBlank() || name.length() < 2 || name.length() > 40)
            throw new ValidationException(field + " trebuie sa aiba intre 2 si 40 de caractere");
        boolean valid = name.chars().allMatch(c ->
                Character.isLetter((char) c) || c == ' ' || c == '-' || c == '\'');
        if (!valid)
            throw new ValidationException(field + " poate contine doar litere, spatiu, cratima si apostrof");
    }
}
