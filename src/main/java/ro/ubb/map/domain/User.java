package ro.ubb.map.domain;

/** Social network user. */
public final class User extends Entity<Long> {
    private final String firstName;
    private final String lastName;

    /** Creates a user.
     * @param id unique user ID
     * @param firstName first name
     * @param lastName last name
     */
    public User(Long id, String firstName, String lastName) {
        super(id);
        this.firstName = firstName;
        this.lastName = lastName;
    }

    /** Creates a user whose ID will be assigned by the database.
     * @param firstName first name
     * @param lastName last name
     */
    public User(String firstName, String lastName) {
        this(null, firstName, lastName);
    }

    /** Returns the first name.
     * @return first name
     */
    public String getFirstName() { return firstName; }
    /** Returns the last name.
     * @return last name
     */
    public String getLastName() { return lastName; }

    /** {@inheritDoc} */
    @Override
    public String toString() {
        return getId() + " | " + firstName + " " + lastName;
    }
}
