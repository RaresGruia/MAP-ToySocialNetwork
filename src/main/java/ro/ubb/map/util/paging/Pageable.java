package ro.ubb.map.util.paging;

/** Zero-based page request; the page size is fixed for each request.
 * @param pageNumber zero-based page index
 * @param pageSize maximum number of items on a page
 */
public record Pageable(int pageNumber, int pageSize) {
    /** Validates a page request.
     * @param pageNumber zero-based page index
     * @param pageSize maximum elements per page
     * @throws IllegalArgumentException if pageNumber is negative or pageSize is not positive
     */
    public Pageable {
        if (pageNumber < 0)
            throw new IllegalArgumentException("Numarul paginii nu poate fi negativ");
        if (pageSize <= 0)
            throw new IllegalArgumentException("Marimea paginii trebuie sa fie pozitiva");
    }

    /** Computes the SQL offset without overflowing an int.
     * @return number of records to skip
     */
    public long offset() {
        return (long) pageNumber * pageSize;
    }
}
