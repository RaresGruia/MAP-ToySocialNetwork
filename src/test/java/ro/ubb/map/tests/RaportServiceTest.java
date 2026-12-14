package ro.ubb.map.tests;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import ro.ubb.map.domain.*;
import ro.ubb.map.repository.FriendRequestRepository;
import ro.ubb.map.repository.Repository;
import ro.ubb.map.service.RaportService;
import ro.ubb.map.service.RaportService.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Tests the four reports using only mock repositories. */
class RaportServiceTest {
    @Mock private Repository<Long, User> users;
    @Mock private Repository<FriendshipId, Friendship> friendships;
    @Mock private FriendRequestRepository requests;
    private AutoCloseable mocks;
    private RaportService service;

    private static LocalDateTime time(int month, int day, int hour) {
        return LocalDateTime.of(2026, month, day, hour, 0);
    }

    @BeforeEach void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        service = new RaportService(users, friendships, requests);
        User a = new User(1L, "Ana", "Pop");
        User b = new User(2L, "Ion", "Zamfir");
        User c = new User(3L, "Maria", "Avram");
        User d = new User(4L, "Dan", "Stan");
        User e = new User(5L, "Eva", "Balan");
        User isolated = new User(6L, "Paul", "Zero");
        when(users.findAll()).thenReturn(List.of(a,b,c,d,e,isolated));
        when(users.findOne(1L)).thenReturn(a);
        when(users.findOne(6L)).thenReturn(isolated);
        when(friendships.findAll()).thenReturn(List.of(
                new Friendship(1,2,time(11,30,23)), new Friendship(1,3,time(12,1,1)),
                new Friendship(2,4,time(12,2,9)), new Friendship(3,4,time(12,2,10)),
                new Friendship(2,5,time(12,2,11))));
        when(requests.findAll()).thenReturn(List.of(
                new CererePrietenie(11L,1,2,FriendRequestStatus.APPROVED,time(11,30,20)),
                new CererePrietenie(12L,3,1,FriendRequestStatus.APPROVED,time(12,1,0)),
                new CererePrietenie(13L,1,4,FriendRequestStatus.PENDING,time(12,1,22)),
                new CererePrietenie(14L,5,1,FriendRequestStatus.REJECTED,time(12,2,0)),
                new CererePrietenie(15L,2,5,FriendRequestStatus.APPROVED,time(12,1,12))));
    }

    @AfterEach void tearDown() throws Exception { mocks.close(); }

    @Test void historyIncludesWholeDayBothDirectionsAndFriendship() {
        LocalDate day = LocalDate.of(2026,12,1);
        List<HistoryEntry> history = service.history(1, day, day);
        assertEquals(List.of(EventType.RECEIVED,EventType.FRIENDSHIP,EventType.SENT),
                history.stream().map(HistoryEntry::type).toList());
        assertEquals(FriendRequestStatus.APPROVED, history.get(0).status());
        assertNull(history.get(1).status());
        assertEquals(FriendRequestStatus.PENDING, history.get(2).status());
        assertEquals(4L, history.get(2).otherUser().getId().longValue());
    }

    @Test void historyCanBeEmptyAndRejectsInvalidPeriod() {
        LocalDate from = LocalDate.of(2020,1,1), to = LocalDate.of(2020,1,2);
        assertTrue(service.history(1,from,to).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> service.history(1,to,from));
        assertThrows(IllegalArgumentException.class, () -> service.history(1,null,to));
    }

    @Test void topRanksByCountAndNameAndIncludesIsolatedUser() {
        List<UserStat> top = service.topUsers(10);
        assertEquals(List.of(2L,3L,1L,4L,5L,6L), top.stream().map(s -> s.user().getId()).toList());
        assertEquals(List.of(3L,2L,2L,2L,1L,0L), top.stream().map(UserStat::nrPrieteni).toList());
        verify(friendships, times(1)).findAll();
    }

    @Test void topLimitsResultsAndRequiresPositiveN() {
        assertEquals(2, service.topUsers(2).size());
        assertThrows(IllegalArgumentException.class, () -> service.topUsers(0));
    }

    @Test void suggestionsCountDistinctMutualFriends() {
        List<Suggestion> suggestions = service.suggestions(1);
        assertEquals(List.of(4L,5L), suggestions.stream().map(s -> s.user().getId()).toList());
        assertEquals(List.of(2L,1L), suggestions.stream().map(Suggestion::nrPrieteniComuni).toList());
        verify(friendships,times(1)).findAll();
    }

    @Test void statisticsAreScopedToCurrentUserAndSortedByMonth() {
        Statistics s = service.statistics(1);
        assertEquals(List.of(new StatusCount(FriendRequestStatus.PENDING,1),
                new StatusCount(FriendRequestStatus.APPROVED,2),
                new StatusCount(FriendRequestStatus.REJECTED,1)), s.statuses());
        assertEquals(List.of(new MonthCount(YearMonth.of(2026,11),1),
                new MonthCount(YearMonth.of(2026,12),1)),s.months());
    }

    @Test void isolatedUserHasNoSuggestionsAndZeroCounts() {
        assertTrue(service.suggestions(6).isEmpty());
        Statistics stats = service.statistics(6);
        assertTrue(stats.months().isEmpty());
        assertEquals(3,stats.statuses().size());
        assertTrue(stats.statuses().stream().allMatch(s -> s.count() == 0));
    }
}
