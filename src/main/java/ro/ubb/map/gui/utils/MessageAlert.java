package ro.ubb.map.gui.utils;

import java.util.Optional;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;

/** Consistent, user-readable JavaFX alerts without stack traces. */
public final class MessageAlert {
    private MessageAlert() { }

    /** @param title alert heading
     * @param message explanation to show to the user
     */
    public static void showError(String title, String message) {
        show(Alert.AlertType.ERROR, title, message);
    }

    /** @param title alert heading
     * @param message informational text
     */
    public static void showInfo(String title, String message) {
        show(Alert.AlertType.INFORMATION, title, message);
    }

    private static void show(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /** @param title confirmation heading
     * @param message confirmation question
     * @return true only when the user explicitly confirms OK
     */
    public static boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message);
        Optional<ButtonType> answer = alert.showAndWait();
        return answer.isPresent() && answer.get() == ButtonType.OK;
    }
}
