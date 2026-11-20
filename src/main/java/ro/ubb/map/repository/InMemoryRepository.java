package ro.ubb.map.repository;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import ro.ubb.map.domain.Entity;

/** In-memory CRUD implementation; insertion order is deterministic.
 * @param <ID> identifier type
 * @param <E> entity type
 */
public class InMemoryRepository<ID, E extends Entity<ID>> implements Repository<ID, E> {
    /** Creates an empty in-memory repository. */
    public InMemoryRepository() { }
    private final Map<ID, E> entities = new LinkedHashMap<>();

    /** {@inheritDoc} */
    @Override public E findOne(ID id) {
        requireId(id);
        return entities.get(id);
    }

    /** {@inheritDoc} */
    @Override public Iterable<E> findAll() {
        Collection<E> values = entities.values();
        return Collections.unmodifiableCollection(values);
    }

    /** {@inheritDoc} */
    @Override public E save(E entity) {
        requireEntity(entity);
        if (entities.containsKey(entity.getId())) return entities.get(entity.getId());
        entities.put(entity.getId(), entity);
        return null;
    }

    /** {@inheritDoc} */
    @Override public E delete(ID id) {
        requireId(id);
        return entities.remove(id);
    }

    /** {@inheritDoc} */
    @Override public E update(E entity) {
        requireEntity(entity);
        if (!entities.containsKey(entity.getId())) return entity;
        entities.put(entity.getId(), entity);
        return null;
    }

    private void requireId(ID id) {
        if (id == null) throw new IllegalArgumentException("ID-ul nu poate fi null");
    }
    private void requireEntity(E entity) {
        if (entity == null) throw new IllegalArgumentException("Entitatea nu poate fi null");
        if (entity.getId() == null)
            throw new IllegalArgumentException("MEMORY/FILE necesita un ID deja atribuit");
    }
}
