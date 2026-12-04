package ro.ubb.map.repository;

import ro.ubb.map.domain.CererePrietenie;
import ro.ubb.map.util.paging.Page;
import ro.ubb.map.util.paging.Pageable;

/** Persistence contract for invitations and their atomic response transitions. */
public interface FriendRequestRepository extends Repository<Long, CererePrietenie> {
    /** @param recipientId receiving user ID
     * @param pageable requested page
     * @return invitations received by this user, newest first
     */
    Page<CererePrietenie> findReceivedOnPage(long recipientId, Pageable pageable);

    /** @param senderId sending user ID
     * @param pageable requested page
     * @return invitations sent by this user, newest first
     */
    Page<CererePrietenie> findSentOnPage(long senderId, Pageable pageable);

    /** @param firstId one endpoint
     * @param secondId other endpoint
     * @return whether a pending invitation exists in either direction
     */
    boolean hasPendingBetween(long firstId, long secondId);

    /** Approves the request and inserts friendship in one database transaction.
     * @param requestId request to accept
     * @param recipientId authenticated recipient
     */
    void approveAndCreateFriendship(long requestId, long recipientId);

    /** Changes a pending request to rejected, if still unanswered.
     * @param requestId request to reject
     * @param recipientId authenticated recipient
     * @return true only if updated from PENDING
     */
    boolean rejectPending(long requestId, long recipientId);
}
