package ro.ubb.map.repository;

import ro.ubb.map.domain.Friendship;
import ro.ubb.map.domain.FriendshipId;
import ro.ubb.map.domain.User;
import ro.ubb.map.util.paging.Page;
import ro.ubb.map.util.paging.Pageable;

/** Extra SQL query for pages of one user's friends (not all friendships).
 */
public interface PagingFriendshipRepository extends Repository<FriendshipId, Friendship> {
    /** Loads friends as User records through SQL JOIN and LIMIT/OFFSET.
     * @param userId existing user's ID
     * @param pageable zero-based page request
     * @return friends on the page and the full number of friends
     * @throws IllegalArgumentException if userId is null
     * @throws ro.ubb.map.exception.RepositoryException if the database query fails
     */
    Page<User> findFriendsOnPage(Long userId, Pageable pageable);
}
