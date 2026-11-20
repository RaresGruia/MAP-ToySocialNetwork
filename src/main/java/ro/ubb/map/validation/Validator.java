package ro.ubb.map.validation;

import java.util.Objects;

/** Strategy contract for validating entity data.
 * @param <T> entity type
 */
@FunctionalInterface
public interface Validator<T> {
    /** Validates one entity.
     * @param value the entity
     * @throws ro.ubb.map.exception.ValidationException on invalid data
     */
    void validate(T value);

    /** Runs this validator first, then another one.
     * @param other additional validation rule
     * @return a validator combining both rules
     * @throws NullPointerException if other is null
     */
    default Validator<T> andThen(Validator<T> other) {
        Objects.requireNonNull(other, "Validator suplimentar lipsa");
        return value -> {
            validate(value);
            other.validate(value);
        };
    }
}
