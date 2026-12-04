package ro.ubb.map.domain;

import java.time.LocalDateTime;
import java.util.Objects;

/** Friendship invitation with generated ID, sender, recipient and persisted status. */
public final class CererePrietenie extends Entity<Long> {
    private final long fromId;
    private final long toId;
    private final FriendRequestStatus status;
    private final LocalDateTime date;

    /** Constructs a new PENDING invitation before database insertion.
     * @param fromId sender identifier
     * @param toId recipient identifier
     */
    public CererePrietenie(long fromId, long toId) {
        this(null, fromId, toId, FriendRequestStatus.PENDING, LocalDateTime.now());
    }

    /** Restores an invitation from JDBC or prepares a replacement status.
     * @param id stored ID; null before insertion
     * @param fromId sender identifier
     * @param toId recipient identifier
     * @param status invitation status
     * @param date creation date
     */
    public CererePrietenie(Long id, long fromId, long toId,
                           FriendRequestStatus status, LocalDateTime date) {
        super(id);
        this.fromId = fromId;
        this.toId = toId;
        this.status = Objects.requireNonNull(status, "Status lipsa");
        this.date = Objects.requireNonNull(date, "Data lipsa");
    }

    /** @return sender's user ID */
    public long getFromId() { return fromId; }
    /** @return recipient's user ID */
    public long getToId() { return toId; }
    /** @return persisted request status */
    public FriendRequestStatus getStatus() { return status; }
    /** @return creation timestamp */
    public LocalDateTime getDate() { return date; }

    /** @return display representation */
    @Override public String toString() {
        return "#" + getId() + " | " + fromId + " -> " + toId + " | " + status;
    }
}
