package ro.ubb.map.repository;

import ro.ubb.map.domain.Entity;
import ro.ubb.map.util.paging.Page;
import ro.ubb.map.util.paging.Pageable;

/** Repository contract for database-backed paginated queries.
 * @param <ID> entity identifier type
 * @param <E> entity type
 */
public interface PagingRepository<ID, E extends Entity<ID>> extends Repository<ID, E> {
    /** Returns one page of entities and the full row count.
     * @param pageable zero-based page request
     * @return requested page; an out-of-range page has no elements
     * @throws ro.ubb.map.exception.RepositoryException if the database query fails
     */
    Page<E> findAllOnPage(Pageable pageable);
}
