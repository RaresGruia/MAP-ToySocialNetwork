package ro.ubb.map.domain;

import ro.ubb.map.exception.ValidationException;

/** Canonical pair of user IDs for an undirected friendship. */
public final class FriendshipId extends Tuple<Long, Long> {
    /** Creates an already sorted pair.
     * @param first strictly positive smaller ID
     * @param second strictly positive larger ID
     * @throws ValidationException if IDs are invalid or unordered
     */
    public FriendshipId(long first, long second) {
        super(first, second);
        if (first <= 0 || second <= 0 || first >= second)
            throw new ValidationException("ID-urile trebuie sa fie pozitive, diferite si in ordine crescatoare");
    }

    /** Converts either user order to the same canonical ID.
     * @param a user A ID
     * @param b user B ID
     * @return canonical friendship identifier
     * @throws ValidationException for negative IDs or self-friendship
     */
    public static FriendshipId of(long a, long b) {
        if (a == b) throw new ValidationException("Nu poti fi prieten cu tine insuti");
        if (a <= 0 || b <= 0) throw new ValidationException("ID-urile trebuie sa fie pozitive");
        return new FriendshipId(Math.min(a, b), Math.max(a, b));
    }

    /** {@inheritDoc} */
    @Override public String toString() { return first() + " <-> " + second(); }
}
