package ro.ubb.map.domain;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/** An undirected friendship with its creation date and canonical identifier. */
public final class Friendship extends Entity<FriendshipId> {
    private final LocalDateTime date;

    /** Creates a friendship dated at the current local time.
     * @param firstId first user's identifier
     * @param secondId second user's identifier
     */
    public Friendship(long firstId, long secondId) {
        this(firstId, secondId, LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES));
    }

    /** Creates a friendship with a date read from a file.
     * @param firstId first user's identifier
     * @param secondId second user's identifier
     * @param date creation date, in local time
     * @throws NullPointerException if date is null
     */
    public Friendship(long firstId, long secondId, LocalDateTime date) {
        super(FriendshipId.of(firstId, secondId));
        this.date = Objects.requireNonNull(date, "Data prieteniei lipseste");
    }

    /** Returns the smaller endpoint.
     * @return lower user ID
     */
    public long getFirstUserId() { return getId().first(); }
    /** Returns the larger endpoint.
     * @return higher user ID
     */
    public long getSecondUserId() { return getId().second(); }
    /** Returns the creation timestamp.
     * @return local date and time
     */
    public LocalDateTime getDate() { return date; }

    /** Formats the endpoints and timestamp.
     * @return printable friendship details
     */
    @Override public String toString() { return getId() + " | " + date; }
}
