package ro.ubb.map.domain;

import java.util.Objects;

/** Base class for entities with an ID assigned at creation or after persistence.
 * @param <ID> identifier type
 */
public abstract class Entity<ID> {
    private ID id;

    /** Constructs an entity; null is allowed for a not-yet-persisted user.
     * @param id existing ID or null for a newly created entity
     */
    protected Entity(ID id) { this.id = id; }

    /** Returns the entity ID, which can be null before database insertion.
     * @return entity identifier, or null before persistence
     */
    public ID getId() { return id; }

    /** Assigns the ID once, after PostgreSQL has generated it.
     * @param id database-generated, non-null identifier
     * @throws IllegalStateException if the entity already has an ID
     */
    public void setId(ID id) {
        if (this.id != null)
            throw new IllegalStateException("Entitatea are deja ID");
        this.id = Objects.requireNonNull(id, "ID-ul nu poate fi null");
    }

    @Override
    public final boolean equals(Object other) {
        if (this == other) return true;
        if (other == null || getClass() != other.getClass()) return false;
        Entity<?> that = (Entity<?>) other;
        return id != null && id.equals(that.id);
    }

    @Override
    public final int hashCode() {
        return id == null ? System.identityHashCode(this) : Objects.hash(getClass(), id);
    }
}
