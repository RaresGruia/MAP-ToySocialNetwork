package ro.ubb.map.domain;

import java.util.Objects;

/** Immutable pair; supports stable equality and hashing for composed IDs.
 * @param <A> first component type
 * @param <B> second component type
 */
public class Tuple<A, B> {
    private final A first;
    private final B second;

    /** Creates a pair.
     * @param first first component
     * @param second second component
     */
    public Tuple(A first, B second) {
        this.first = first;
        this.second = second;
    }
    /** Returns the first value.
     * @return first component
     */
    public A first() { return first; }
    /** Returns the second value.
     * @return second component
     */
    public B second() { return second; }

    /** {@inheritDoc} */
    @Override public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        Tuple<?, ?> other = (Tuple<?, ?>) obj;
        return Objects.equals(first, other.first) && Objects.equals(second, other.second);
    }
    /** {@inheritDoc} */
    @Override public int hashCode() { return Objects.hash(getClass(), first, second); }
}
