package ro.ubb.map.domain;

/** Persisted lifecycle of a friendship invitation. */
public enum FriendRequestStatus {
    /** Waiting for the recipient to respond. */ PENDING,
    /** Accepted by the recipient. */ APPROVED,
    /** Rejected by the recipient. */ REJECTED
}
