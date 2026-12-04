package ro.ubb.map.utils.observer;

/** Minimal Observer contract for service-to-controller notifications. */
public interface Observable {
    /** @param observer subscriber */
    void addObserver(Observer observer);
    /** @param observer subscriber to remove */
    void removeObserver(Observer observer);
}
