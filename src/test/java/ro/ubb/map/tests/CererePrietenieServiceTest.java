package ro.ubb.map.tests;

import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import ro.ubb.map.domain.*;
import ro.ubb.map.exception.AlreadyExistsException;
import ro.ubb.map.exception.NotFoundException;
import ro.ubb.map.exception.ValidationException;
import ro.ubb.map.repository.FriendRequestRepository;
import ro.ubb.map.repository.Repository;
import ro.ubb.map.service.CererePrietenieService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Tests invitation business rules without a real database or JavaFX. */
class CererePrietenieServiceTest {
    @Mock private Repository<Long, User> users;
    @Mock private Repository<FriendshipId, Friendship> friendships;
    @Mock private FriendRequestRepository requests;
    private AutoCloseable mocks;
    private CererePrietenieService service;
    private final LocalDateTime date = LocalDateTime.of(2026, 12, 1, 10, 0);

    @BeforeEach void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        service = new CererePrietenieService(users, friendships, requests);
    }

    @AfterEach void tearDown() throws Exception { mocks.close(); }

    private void existingUsers() {
        when(users.findOne(1L)).thenReturn(new User(1L, "Ana", "Pop"));
        when(users.findOne(2L)).thenReturn(new User(2L, "Ion", "Stan"));
    }

    private CererePrietenie invitation(FriendRequestStatus status) {
        return new CererePrietenie(10L, 1, 2, status, date);
    }

    @Test void cannotSendToSelf() {
        assertThrows(ValidationException.class, () -> service.sendFriendRequest(1, 1));
        verify(requests, never()).save(any());
        verifyNoInteractions(users, friendships);
    }

    @Test void rejectsDuplicatePendingInEitherDirection() {
        existingUsers();
        when(requests.hasPendingBetween(1, 2)).thenReturn(true);
        when(requests.hasPendingBetween(2, 1)).thenReturn(true);
        assertThrows(AlreadyExistsException.class, () -> service.sendFriendRequest(1, 2));
        assertThrows(AlreadyExistsException.class, () -> service.sendFriendRequest(2, 1));
        verify(requests).hasPendingBetween(1, 2);
        verify(requests).hasPendingBetween(2, 1);
        verify(requests, never()).save(any());
    }

    @Test void acceptanceReturnsApprovedAndPersistsFriendshipAtomically() {
        existingUsers();
        when(requests.findOne(10L)).thenReturn(invitation(FriendRequestStatus.PENDING));
        CererePrietenie result = service.respondToFriendRequest(10, 2, true);
        assertEquals(FriendRequestStatus.APPROVED, result.getStatus());
        assertEquals(10L, result.getId().longValue());
        assertEquals(date, result.getDate());
        // Lab 7 repository contract saves the friendship AND APPROVED in one transaction.
        verify(requests).approveAndCreateFriendship(10, 2);
        verify(requests, never()).rejectPending(anyLong(), anyLong());
        verify(friendships, never()).save(any()); // no second, non-atomic write
    }

    @Test void rejectionReturnsRejectedWithoutSavingFriendship() {
        when(requests.findOne(10L)).thenReturn(invitation(FriendRequestStatus.PENDING));
        when(requests.rejectPending(10, 2)).thenReturn(true);
        CererePrietenie result = service.respondToFriendRequest(10, 2, false);
        assertEquals(FriendRequestStatus.REJECTED, result.getStatus());
        verify(requests).rejectPending(10, 2);
        verify(requests, never()).approveAndCreateFriendship(anyLong(), anyLong());
        verify(friendships, never()).save(any());
    }

    @Test void newRequestIsPendingAndDoesNotCreateFriendship() {
        existingUsers();
        when(requests.save(any(CererePrietenie.class))).thenAnswer(call -> {
            CererePrietenie r = call.getArgument(0);
            r.setId(11L);
            return null;
        });
        CererePrietenie result = service.sendFriendRequest(1, 2);
        assertEquals(FriendRequestStatus.PENDING, result.getStatus());
        assertEquals(11L, result.getId().longValue());
        verify(requests).save(result);
        verify(requests, never()).approveAndCreateFriendship(anyLong(), anyLong());
        verify(friendships, never()).save(any());
    }

    @Test void existingFriendsCannotInvite() {
        existingUsers();
        when(friendships.findOne(FriendshipId.of(1, 2))).thenReturn(new Friendship(1, 2, date));
        assertThrows(AlreadyExistsException.class, () -> service.sendFriendRequest(1, 2));
        verify(requests, never()).save(any());
    }

    @Test void unknownRecipientCannotReceiveInvitation() {
        when(users.findOne(1L)).thenReturn(new User(1L, "Ana", "Pop"));
        assertThrows(NotFoundException.class, () -> service.sendFriendRequest(1, 2));
        verify(requests, never()).save(any());
    }

    @Test void onlyRecipientCanRespond() {
        when(requests.findOne(10L)).thenReturn(invitation(FriendRequestStatus.PENDING));
        assertThrows(ValidationException.class, () -> service.respondToFriendRequest(10, 1, true));
        verify(requests, never()).approveAndCreateFriendship(anyLong(), anyLong());
    }

    @Test void answeredRequestCannotBeAnsweredAgain() {
        when(requests.findOne(10L)).thenReturn(invitation(FriendRequestStatus.APPROVED));
        assertThrows(ValidationException.class, () -> service.respondToFriendRequest(10, 2, false));
        verify(requests, never()).rejectPending(anyLong(), anyLong());
    }

    @Test void concurrentRejectionDoesNotReportSuccess() {
        when(requests.findOne(10L)).thenReturn(invitation(FriendRequestStatus.PENDING));
        when(requests.rejectPending(10, 2)).thenReturn(false);
        assertThrows(ValidationException.class, () -> service.respondToFriendRequest(10, 2, false));
        verify(requests, never()).approveAndCreateFriendship(anyLong(), anyLong());
    }
}
