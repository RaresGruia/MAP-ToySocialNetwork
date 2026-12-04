package ro.ubb.map.repository;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import ro.ubb.map.domain.CererePrietenie;
import ro.ubb.map.domain.FriendRequestStatus;
import ro.ubb.map.exception.AlreadyExistsException;
import ro.ubb.map.exception.NotFoundException;
import ro.ubb.map.exception.RepositoryException;
import ro.ubb.map.exception.ValidationException;
import ro.ubb.map.util.paging.Page;
import ro.ubb.map.util.paging.Pageable;

/** PostgreSQL JDBC repository for invitations; SQL never reaches controllers. */
public final class CererePrietenieDbRepository implements FriendRequestRepository {
    private final String url;
    private final String user;
    private final String password;

    /** @param url JDBC URL
     * @param user PostgreSQL user
     * @param password PostgreSQL password
     */
    public CererePrietenieDbRepository(String url, String user, String password) {
        this.url = Objects.requireNonNull(url);
        this.user = Objects.requireNonNull(user);
        this.password = Objects.requireNonNull(password);
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    private CererePrietenie read(ResultSet rs) throws SQLException {
        return new CererePrietenie(rs.getLong("id"), rs.getLong("from_id"),
                rs.getLong("to_id"), FriendRequestStatus.valueOf(rs.getString("status")),
                rs.getTimestamp("date").toLocalDateTime());
    }

    /** {@inheritDoc} */
    @Override public boolean generatesIds() { return true; }

    /** {@inheritDoc} */
    @Override public CererePrietenie findOne(Long id) {
        Objects.requireNonNull(id, "ID cerere lipsa");
        try (Connection c = connect();
             PreparedStatement ps = c.prepareStatement(
                     "select id, from_id, to_id, status, date from friend_requests where id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? read(rs) : null;
            }
        } catch (SQLException ex) {
            throw new RepositoryException("Nu se poate citi cererea: " + ex.getMessage(), ex);
        }
    }

    /** {@inheritDoc} */
    @Override public Iterable<CererePrietenie> findAll() {
        List<CererePrietenie> all = new ArrayList<>();
        try (Connection c = connect();
             PreparedStatement ps = c.prepareStatement(
                     "select id, from_id, to_id, status, date from friend_requests order by id desc");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) all.add(read(rs));
            return all;
        } catch (SQLException ex) {
            throw new RepositoryException("Nu se pot citi cererile: " + ex.getMessage(), ex);
        }
    }

    /** {@inheritDoc} */
    @Override public CererePrietenie save(CererePrietenie request) {
        Objects.requireNonNull(request, "Cererea lipseste");
        if (request.getId() != null || request.getStatus() != FriendRequestStatus.PENDING
                || request.getFromId() == request.getToId())
            throw new ValidationException("O cerere noua trebuie sa fie PENDING, fara ID si catre alt utilizator");
        String sql = "insert into friend_requests (from_id, to_id, status, date) "
                + "values (?, ?, 'PENDING', ?) on conflict do nothing returning id";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, request.getFromId());
            ps.setLong(2, request.getToId());
            ps.setTimestamp(3, Timestamp.valueOf(request.getDate()));
            try (ResultSet keys = ps.executeQuery()) {
                if (keys.next()) {
                    request.setId(keys.getLong(1));
                    return null;
                }
            }
        } catch (SQLException ex) {
            throw new RepositoryException("Nu se poate trimite cererea: " + ex.getMessage(), ex);
        }
        // Partial unique index blocks parallel duplicate pending invitations.
        CererePrietenie existing = findPendingBetween(request.getFromId(), request.getToId());
        if (existing != null) return existing;
        throw new RepositoryException("Cererea nu a fost inserata; verificati constrangerile bazei de date");
    }

    /** {@inheritDoc}
     * Enforces the same transaction-safe lifecycle even when Repository.update is called.
     */
    @Override public CererePrietenie update(CererePrietenie request) {
        Objects.requireNonNull(request, "Cererea lipseste");
        if (request.getId() == null) throw new IllegalArgumentException("ID cerere lipsa");
        if (request.getStatus() == FriendRequestStatus.APPROVED) {
            approveAndCreateFriendship(request.getId(), request.getToId());
            return null;
        }
        if (request.getStatus() == FriendRequestStatus.REJECTED)
            return rejectPending(request.getId(), request.getToId()) ? null : request;
        throw new ValidationException("O cerere PENDING poate deveni doar APPROVED sau REJECTED");
    }

    /** {@inheritDoc} */
    @Override public CererePrietenie delete(Long id) {
        Objects.requireNonNull(id, "ID cerere lipsa");
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(
                "delete from friend_requests where id = ? returning id, from_id, to_id, status, date")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? read(rs) : null;
            }
        } catch (SQLException ex) {
            throw new RepositoryException("Nu se poate sterge cererea: " + ex.getMessage(), ex);
        }
    }

    private Page<CererePrietenie> pageFor(String column, long id, Pageable page) {
        Objects.requireNonNull(page, "Pageable lipsa");
        // The column comes only from the fixed call sites below, never user input.
        String countSql = "select count(*) from friend_requests where " + column + " = ?";
        String pageSql = "select id, from_id, to_id, status, date from friend_requests where "
                + column + " = ? order by date desc, id desc limit ? offset ?";
        try (Connection c = connect();
             PreparedStatement count = c.prepareStatement(countSql);
             PreparedStatement select = c.prepareStatement(pageSql)) {
            count.setLong(1, id);
            long total;
            try (ResultSet rs = count.executeQuery()) { rs.next(); total = rs.getLong(1); }
            select.setLong(1, id);
            select.setInt(2, page.pageSize());
            select.setLong(3, page.offset());
            List<CererePrietenie> result = new ArrayList<>();
            try (ResultSet rs = select.executeQuery()) {
                while (rs.next()) result.add(read(rs));
            }
            return new Page<>(result, total);
        } catch (SQLException ex) {
            throw new RepositoryException("Nu se pot pagina cererile: " + ex.getMessage(), ex);
        }
    }

    /** {@inheritDoc} */
    @Override public Page<CererePrietenie> findReceivedOnPage(long recipientId, Pageable page) {
        return pageFor("to_id", recipientId, page);
    }

    /** {@inheritDoc} */
    @Override public Page<CererePrietenie> findSentOnPage(long senderId, Pageable page) {
        return pageFor("from_id", senderId, page);
    }

    private CererePrietenie findPendingBetween(long a, long b) {
        String sql = "select id, from_id, to_id, status, date from friend_requests "
                + "where status = 'PENDING' and ((from_id = ? and to_id = ?) "
                + "or (from_id = ? and to_id = ?)) limit 1";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, a); ps.setLong(2, b); ps.setLong(3, b); ps.setLong(4, a);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? read(rs) : null; }
        } catch (SQLException ex) {
            throw new RepositoryException("Nu se poate verifica invitatia: " + ex.getMessage(), ex);
        }
    }

    /** {@inheritDoc} */
    @Override public boolean hasPendingBetween(long a, long b) {
        return findPendingBetween(a, b) != null;
    }

    /** {@inheritDoc}
     * Locks the request and uses a single transaction for friendship + APPROVED.
     */
    @Override public void approveAndCreateFriendship(long requestId, long recipientId) {
        try (Connection c = connect()) {
            c.setAutoCommit(false);
            try {
                long sender;
                long recipient;
                String status;
                try (PreparedStatement lock = c.prepareStatement(
                        "select from_id, to_id, status from friend_requests where id = ? for update")) {
                    lock.setLong(1, requestId);
                    try (ResultSet rs = lock.executeQuery()) {
                        if (!rs.next()) throw new NotFoundException("Cererea nu mai exista");
                        sender = rs.getLong("from_id");
                        recipient = rs.getLong("to_id");
                        status = rs.getString("status");
                    }
                }
                if (recipient != recipientId)
                    throw new ValidationException("Doar destinatarul poate accepta cererea");
                if (!"PENDING".equals(status))
                    throw new ValidationException("Cererea a primit deja un raspuns");
                long id1 = Math.min(sender, recipient);
                long id2 = Math.max(sender, recipient);
                // A failed INSERT rolls back the status as well; no partially approved requests.
                try (PreparedStatement insert = c.prepareStatement(
                        "insert into friendships(id1, id2, friends_from) "
                        + "values (?, ?, current_timestamp) on conflict (id1, id2) do nothing")) {
                    insert.setLong(1, id1); insert.setLong(2, id2);
                    if (insert.executeUpdate() != 1)
                        throw new AlreadyExistsException("Utilizatorii sunt deja prieteni");
                }
                try (PreparedStatement update = c.prepareStatement(
                        "update friend_requests set status = 'APPROVED' where id = ?")) {
                    update.setLong(1, requestId);
                    if (update.executeUpdate() != 1)
                        throw new RepositoryException("Nu s-a putut salva acceptarea");
                }
                c.commit();
            } catch (SQLException | RuntimeException ex) {
                try { c.rollback(); } catch (SQLException rollbackError) { ex.addSuppressed(rollbackError); }
                throw ex;
            }
        } catch (SQLException ex) {
            throw new RepositoryException("Nu se poate aproba cererea: " + ex.getMessage(), ex);
        }
    }

    /** {@inheritDoc} */
    @Override public boolean rejectPending(long requestId, long recipientId) {
        String sql = "update friend_requests set status = 'REJECTED' "
                + "where id = ? and to_id = ? and status = 'PENDING'";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, requestId);
            ps.setLong(2, recipientId);
            return ps.executeUpdate() == 1;
        } catch (SQLException ex) {
            throw new RepositoryException("Nu se poate refuza cererea: " + ex.getMessage(), ex);
        }
    }
}
