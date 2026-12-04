package ro.ubb.map.gui.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import ro.ubb.map.domain.User;
import ro.ubb.map.exception.AlreadyExistsException;
import ro.ubb.map.exception.NotFoundException;
import ro.ubb.map.exception.RepositoryException;
import ro.ubb.map.exception.ValidationException;
import ro.ubb.map.gui.utils.MessageAlert;
import ro.ubb.map.service.SocialNetworkService;

/** Lab 7 seminar-style add/edit dialog controller (user is null for Add). */
public final class EditMessageTaskController {
    @FXML private Label dialogTitle;
    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    private SocialNetworkService service;
    private User editingUser;
    private Stage stage;

    /** Receives dependencies without requiring any SQL code in the controller.
     * @param service business service
     * @param selectedUser existing user for edit; null for add
     * @param stage owning dialog
     */
    public void setService(SocialNetworkService service, User selectedUser, Stage stage) {
        this.service = service;
        this.editingUser = selectedUser;
        this.stage = stage;
        if (selectedUser == null) {
            dialogTitle.setText("Adauga utilizator");
        } else {
            dialogTitle.setText("Modifica utilizator #" + selectedUser.getId());
            firstNameField.setText(selectedUser.getFirstName());
            lastNameField.setText(selectedUser.getLastName());
        }
    }

    @FXML private void onSave() {
        try {
            String first = firstNameField.getText().trim();
            String last = lastNameField.getText().trim();
            if (editingUser == null) service.addUser(first, last);
            else service.updateUser(editingUser.getId(), first, last);
            stage.close();
        } catch (ValidationException | RepositoryException | IllegalArgumentException
                 | AlreadyExistsException | NotFoundException ex) {
            MessageAlert.showError("Date invalide", ex.getMessage());
        }
    }

    @FXML private void onCancel() { stage.close(); }
}
