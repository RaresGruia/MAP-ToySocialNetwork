package ro.ubb.map.service;

import java.util.Objects;
import ro.ubb.map.domain.*;
import ro.ubb.map.exception.*;
import ro.ubb.map.repository.FriendRequestRepository;
import ro.ubb.map.repository.Repository;

/** Business rules for friendship requests, independent of JDBC and JavaFX. */
public final class CererePrietenieService {
    private final Repository<Long, User> users;
    private final Repository<FriendshipId, Friendship> friendships;
    private final FriendRequestRepository requests;

    /** Creates the service using injected repositories.
     * @param users user repository
     * @param friendships friendship repository
     * @param requests invitation repository with atomic acceptance
     */
    public CererePrietenieService(Repository<Long, User> users,
                                 Repository<FriendshipId, Friendship> friendships,
                                 FriendRequestRepository requests) {
        this.users = Objects.requireNonNull(users);
        this.friendships = Objects.requireNonNull(friendships);
        this.requests = Objects.requireNonNull(requests);
    }

    /** Validates and stores a new pending invitation.
     * @param senderId sender identifier
     * @param recipientId recipient identifier
     * @return saved invitation
     */
    public CererePrietenie sendFriendRequest(long senderId, long recipientId) {
        if (senderId == recipientId)
            throw new ValidationException("Nu iti poti trimite o cerere tie insuti");
        requireUser(senderId);
        requireUser(recipientId);
        if (friendships.findOne(FriendshipId.of(senderId, recipientId)) != null)
            throw new AlreadyExistsException("Utilizatorii sunt deja prieteni");
        if (requests.hasPendingBetween(senderId, recipientId))
            throw new AlreadyExistsException("Exista deja o cerere PENDING intre acesti utilizatori");
        CererePrietenie request = new CererePrietenie(senderId, recipientId);
        if (requests.save(request) != null)
            throw new AlreadyExistsException("Exista deja o cerere PENDING intre acesti utilizatori");
        return request;
    }

    /** Accepts or rejects a pending request and returns its resulting state.
     * Acceptance delegates both writes to one atomic repository operation.
     * @param requestId invitation identifier
     * @param actingUserId recipient responding to the request
     * @param approve true to accept, false to reject
     * @return invitation with its new status after successful persistence
     */
    public CererePrietenie respondToFriendRequest(long requestId, long actingUserId, boolean approve) {
        CererePrietenie request = requests.findOne(requestId);
        if (request == null) throw new NotFoundException("Cererea " + requestId + " nu exista");
        if (request.getToId() != actingUserId)
            throw new ValidationException("Doar destinatarul poate raspunde invitatiei");
        if (request.getStatus() != FriendRequestStatus.PENDING)
            throw new ValidationException("Cererea are deja status " + request.getStatus());
        if (approve) {
            requireUser(request.getFromId());
            requireUser(request.getToId());
            requests.approveAndCreateFriendship(requestId, actingUserId);
        } else if (!requests.rejectPending(requestId, actingUserId)) {
            throw new ValidationException("Cererea a primit deja un raspuns");
        }
        return new CererePrietenie(request.getId(), request.getFromId(), request.getToId(),
                approve ? FriendRequestStatus.APPROVED : FriendRequestStatus.REJECTED, request.getDate());
    }

    /** Rejects an unknown user identifier. */
    private void requireUser(long id) {
        if (users.findOne(id) == null)
            throw new NotFoundException("Utilizatorul " + id + " nu exista");
    }
}
