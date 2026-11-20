package ro.ubb.map.repository;

import ro.ubb.map.domain.Entity;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/** Generic CRUD contract, independent of persistence technology.
 * @param <ID> identifier type
 * @param <E> entity type with an ID
 */
public interface Repository<ID, E extends Entity<ID>> {
    /** Looks up an entity.
     * @param id non-null entity ID
     * @return the entity, or null if absent
     * @throws IllegalArgumentException if id is null
     */
    E findOne(ID id);
    /** Lists all stored entities.
     * @return iterable over stored entities
     */
    Iterable<E> findAll();
    /** Lists entities satisfying a condition, without changing the repository.
     * @param filter condition selecting the desired entities
     * @return list of matching entities
     * @throws NullPointerException if filter is null
     */
    default List<E> findAll(Predicate<E> filter) {
        Objects.requireNonNull(filter, "Filtru lipsa");
        return StreamSupport.stream(findAll().spliterator(), false)
                .filter(filter)
                .collect(Collectors.toList());
    }

    /** Adds an entity only if its identifier is unused.
     * In auto-generated-ID repositories, the entity initially has a null ID;
     * save assigns the generated ID to that entity before returning.
     * @param entity non-null entity
     * @return null on success; existing entity for duplicate ID
     * @throws IllegalArgumentException if entity is null
     * @throws ro.ubb.map.exception.ValidationException if entity is invalid
     * @throws ro.ubb.map.exception.RepositoryException if persistence fails
     */
    E save(E entity);
    /** Removes an entity by ID.
     * @param id non-null ID
     * @return removed entity, or null if not found
     * @throws IllegalArgumentException if id is null
     * @throws ro.ubb.map.exception.RepositoryException if persistence fails
     */
    E delete(ID id);
    /** Replaces an existing entity.
     * @param entity replacement entity, not null
     * @return null on success; given entity if absent
     * @throws IllegalArgumentException if entity is null
     * @throws ro.ubb.map.exception.ValidationException if entity is invalid
     * @throws ro.ubb.map.exception.RepositoryException if persistence fails
     */
    E update(E entity);

    /** Whether the repository generates user IDs during insertion.
     * @return true for an auto-ID repository
     */
    default boolean generatesIds() { return false; }
}
