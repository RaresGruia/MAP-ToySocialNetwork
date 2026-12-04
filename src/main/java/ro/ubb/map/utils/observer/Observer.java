package ro.ubb.map.utils.observer;

/** UI callback that refreshes data when the social network changes. */
@FunctionalInterface
public interface Observer {
    /** Handles a change notification from the service. */
    void update();
}
