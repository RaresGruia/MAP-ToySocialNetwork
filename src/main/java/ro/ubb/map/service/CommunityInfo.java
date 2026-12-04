package ro.ubb.map.service;

import java.util.List;

/** Immutable community information and its longest simple path.
 * @param members user IDs belonging to the community
 * @param longestPath an ordered simple path through the community
 */
public record CommunityInfo(List<Long> members, List<Long> longestPath) {
    /** Copies supplied lists to immutable values.
     * @param members members of the community
     * @param longestPath ordered longest path through this community
     */
    public CommunityInfo {
        members = List.copyOf(members);
        longestPath = List.copyOf(longestPath);
    }
    /** Counts the edges in the longest path.
     * @return path length in edges
     */
    public int pathLength() { return Math.max(0, longestPath.size() - 1); }
}
