package ro.ubb.map.app;

import java.io.IOException;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import ro.ubb.map.exception.RepositoryException;
import ro.ubb.map.gui.controller.MainController;
import ro.ubb.map.gui.utils.MessageAlert;
import ro.ubb.map.repository.RepositoryFactory;
import ro.ubb.map.service.SocialNetworkService;

/** Entry point for the Lab 8 JavaFX application. */
public final class StartApplication extends Application {
    /** Loads FXML, creates services through the factory and injects them into controllers.
     * @param stage JavaFX primary stage
     */
    @Override public void start(Stage stage) {
        try {
            RepositoryFactory factory = new RepositoryFactory();
            ServiceBootstrap.Services services = ServiceBootstrap.createServices(factory);
            SocialNetworkService service = services.network();
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/main-view.fxml"));
            Parent root = loader.load();
            MainController controller = loader.getController();
            controller.setService(service, factory.getPageSize());
            controller.setRaportService(services.reports());
            Scene scene = new Scene(root, 1190, 750);
            scene.getStylesheets().add(getClass().getResource("/css/app.css").toExternalForm());
            stage.setTitle("ToySocialNetwork | MAP Laborator 8");
            stage.setMinWidth(980);
            stage.setMinHeight(650);
            stage.setScene(scene);
            stage.setOnHidden(event -> controller.dispose());
            stage.show();
        } catch (IOException | RepositoryException | IllegalArgumentException ex) {
            MessageAlert.showError("Pornire esuata",
                    ex.getMessage() + "\n\nVerifica PostgreSQL, config.properties si scriptul sql/lab7_friend_requests.sql.");
            Platform.exit();
        }
    }

    /** @param args unused JavaFX launcher arguments */
    public static void main(String[] args) { launch(args); }
}
