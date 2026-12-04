/** Modular MAP Lab 7 with JavaFX FXML and PostgreSQL JDBC. */
module ro.ubb.map {
    requires java.sql;
    requires javafx.controls;
    requires javafx.fxml;
    requires org.postgresql.jdbc;

    exports ro.ubb.map.app to javafx.graphics;
    opens ro.ubb.map.gui.controller to javafx.fxml;
}
