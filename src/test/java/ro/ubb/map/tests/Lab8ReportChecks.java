package ro.ubb.map.tests;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import ro.ubb.map.domain.*;
import ro.ubb.map.repository.FriendRequestRepository;
import ro.ubb.map.repository.InMemoryRepository;
import ro.ubb.map.service.RaportService;
import ro.ubb.map.service.RaportService.*;
import ro.ubb.map.util.paging.Page;
import ro.ubb.map.util.paging.Pageable;

/** Optional dependency-free report regression checks, in addition to the JUnit tests. */
public final class Lab8ReportChecks {
    private Lab8ReportChecks() { }
    private static int checks;

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        checks++;
    }

    private static LocalDateTime date(int month, int day, int hour) {
        return LocalDateTime.of(2026, month, day, hour, 0);
    }

    // Only the read operations are needed for report calculations.
    private static final class ReadRequests extends InMemoryRepository<Long, CererePrietenie>
            implements FriendRequestRepository {
        @Override public Page<CererePrietenie> findReceivedOnPage(long id, Pageable page) { throw new UnsupportedOperationException(); }
        @Override public Page<CererePrietenie> findSentOnPage(long id, Pageable page) { throw new UnsupportedOperationException(); }
        @Override public boolean hasPendingBetween(long a, long b) { throw new UnsupportedOperationException(); }
        @Override public void approveAndCreateFriendship(long requestId, long recipientId) { throw new UnsupportedOperationException(); }
        @Override public boolean rejectPending(long requestId, long recipientId) { throw new UnsupportedOperationException(); }
    }

    /** Runs report checks with deterministic in-memory data.
     * @param args unused command-line arguments
     */
    public static void main(String[] args) {
        var users = new InMemoryRepository<Long, User>();
        var friends = new InMemoryRepository<FriendshipId, Friendship>();
        var requests = new ReadRequests();
        List.of(new User(1L,"Ana","Pop"),new User(2L,"Ion","Zamfir"),new User(3L,"Maria","Avram"),
                new User(4L,"Dan","Stan"),new User(5L,"Eva","Balan"),new User(6L,"Paul","Zero"))
                .forEach(users::save);
        List.of(new Friendship(1,2,date(11,30,23)),new Friendship(1,3,date(12,1,1)),
                new Friendship(2,4,date(12,2,9)),new Friendship(3,4,date(12,2,10)),
                new Friendship(2,5,date(12,2,11))).forEach(friends::save);
        List.of(new CererePrietenie(11L,1,2,FriendRequestStatus.APPROVED,date(11,30,20)),
                new CererePrietenie(12L,3,1,FriendRequestStatus.APPROVED,date(12,1,0)),
                new CererePrietenie(13L,1,4,FriendRequestStatus.PENDING,date(12,1,22)),
                new CererePrietenie(14L,5,1,FriendRequestStatus.REJECTED,date(12,2,0)),
                new CererePrietenie(15L,2,5,FriendRequestStatus.APPROVED,date(12,1,12))).forEach(requests::save);
        var service = new RaportService(users,friends,requests);
        LocalDate day = LocalDate.of(2026,12,1);
        var history = service.history(1,day,day);
        check(history.size()==3,"R1 includes whole day");
        check(history.stream().map(HistoryEntry::type).toList().equals(List.of(EventType.RECEIVED,EventType.FRIENDSHIP,EventType.SENT)),"R1 chronological, both directions");
        check(history.get(0).status()==FriendRequestStatus.APPROVED,"R1 received status");
        check(history.get(1).status()==null,"R1 friendship has no request status");
        check(history.get(2).status()==FriendRequestStatus.PENDING,"R1 sent status");
        check(service.history(1,day.minusYears(1),day.minusYears(1)).isEmpty(),"R1 empty period");
        try { service.history(1,day,day.minusDays(1)); throw new AssertionError("R1 invalid period"); }
        catch (IllegalArgumentException ex) { checks++; }
        var top = service.topUsers(20);
        check(top.stream().map(s->s.user().getId()).toList().equals(List.of(2L,3L,1L,4L,5L,6L)),"R2 rank and tie order");
        check(top.stream().map(UserStat::nrPrieteni).toList().equals(List.of(3L,2L,2L,2L,1L,0L)),"R2 counts include isolated");
        check(service.topUsers(2).size()==2,"R2 limit");
        var suggestions = service.suggestions(1);
        check(suggestions.stream().map(s->s.user().getId()).toList().equals(List.of(4L,5L)),"R3 excludes self and existing friends");
        check(suggestions.stream().map(Suggestion::nrPrieteniComuni).toList().equals(List.of(2L,1L)),"R3 mutual count and order");
        check(service.suggestions(6).isEmpty(),"R3 isolated user");
        var stats = service.statistics(1);
        check(stats.statuses().equals(List.of(new StatusCount(FriendRequestStatus.PENDING,1),new StatusCount(FriendRequestStatus.APPROVED,2),new StatusCount(FriendRequestStatus.REJECTED,1))),"R4 counts only current user's requests");
        check(stats.months().equals(List.of(new MonthCount(YearMonth.of(2026,11),1),new MonthCount(YearMonth.of(2026,12),1))),"R4 grouped and sorted months");
        var empty = service.statistics(6);
        check(empty.months().isEmpty(),"R4 no friendships");
        check(empty.statuses().size()==3 && empty.statuses().stream().allMatch(s->s.count()==0),"R4 zero request counts");
        System.out.println("Lab8ReportChecks: " + checks + " checks OK (without PostgreSQL/JavaFX/JUnit)");
    }
}
