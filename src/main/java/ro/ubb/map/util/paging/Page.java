package ro.ubb.map.util.paging;

import java.util.List;
import java.util.Objects;

/** Immutable slice of query results plus the total number of matching rows.
 * @param elementsOnPage items belonging to the requested page
 * @param totalNumberOfElements all matching rows, not only the current page
 * @param <E> item type
 */
public record Page<E>(List<E> elementsOnPage, long totalNumberOfElements) {
    /** Copies the elements and checks the total.
     * @param elementsOnPage items on the page
     * @param totalNumberOfElements total number of matching items
     * @throws NullPointerException if elementsOnPage is null
     * @throws IllegalArgumentException if the total is negative
     */
    public Page {
        elementsOnPage = List.copyOf(Objects.requireNonNull(elementsOnPage));
        if (totalNumberOfElements < 0)
            throw new IllegalArgumentException("Numarul total nu poate fi negativ");
    }

    /** Calculates the number of pages for a given page size.
     * @param pageSize positive size of a page
     * @return number of pages, or zero for an empty collection
     * @throws IllegalArgumentException if pageSize is not positive
     */
    public long totalPages(int pageSize) {
        if (pageSize <= 0)
            throw new IllegalArgumentException("Marimea paginii trebuie sa fie pozitiva");
        return totalNumberOfElements == 0 ? 0 : 1 + (totalNumberOfElements - 1) / pageSize;
    }
}
