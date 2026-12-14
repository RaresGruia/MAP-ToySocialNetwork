package ro.ubb.map.gui.controller;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Modality;
import javafx.stage.Stage;
import ro.ubb.map.domain.CererePrietenie;
import ro.ubb.map.domain.FriendRequestStatus;
import ro.ubb.map.domain.User;
import ro.ubb.map.exception.AlreadyExistsException;
import ro.ubb.map.exception.NotFoundException;
import ro.ubb.map.exception.RepositoryException;
import ro.ubb.map.exception.ValidationException;
import ro.ubb.map.gui.utils.MessageAlert;
import ro.ubb.map.service.SocialNetworkService;
import ro.ubb.map.service.RaportService;
import ro.ubb.map.util.paging.Page;
import ro.ubb.map.util.paging.Pageable;
import ro.ubb.map.utils.observer.Observer;

/** MVC controller: observes service mutations, keeps paginated ObservableLists in sync. */
public final class MainController implements Observer {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private final ObservableList<User> users = FXCollections.observableArrayList();
    private final ObservableList<User> friends = FXCollections.observableArrayList();
    private final ObservableList<CererePrietenie> received = FXCollections.observableArrayList();
    private final ObservableList<CererePrietenie> sent = FXCollections.observableArrayList();

    @FXML private TableView<User> usersTable;
    @FXML private TableColumn<User, Number> userIdColumn;
    @FXML private TableColumn<User, String> firstNameColumn;
    @FXML private TableColumn<User, String> lastNameColumn;
    @FXML private Label usersPageLabel;
    @FXML private Button usersPrevButton;
    @FXML private Button usersNextButton;

    @FXML private Label currentUserLabel;
    @FXML private Label selectionHintLabel;
    @FXML private TextField recipientIdField;
    @FXML private TableView<User> friendsTable;
    @FXML private TableColumn<User, Number> friendIdColumn;
    @FXML private TableColumn<User, String> friendNameColumn;
    @FXML private Label friendsPageLabel;
    @FXML private Button friendsPrevButton;
    @FXML private Button friendsNextButton;

    @FXML private TableView<CererePrietenie> receivedTable;
    @FXML private TableColumn<CererePrietenie, Number> receivedIdColumn;
    @FXML private TableColumn<CererePrietenie, String> receivedFromColumn;
    @FXML private TableColumn<CererePrietenie, String> receivedStatusColumn;
    @FXML private TableColumn<CererePrietenie, String> receivedDateColumn;
    @FXML private Label receivedPageLabel;
    @FXML private Button receivedPrevButton;
    @FXML private Button receivedNextButton;
    @FXML private Button approveButton;
    @FXML private Button rejectButton;

    @FXML private TableView<CererePrietenie> sentTable;
    @FXML private TableColumn<CererePrietenie, Number> sentIdColumn;
    @FXML private TableColumn<CererePrietenie, String> sentToColumn;
    @FXML private TableColumn<CererePrietenie, String> sentStatusColumn;
    @FXML private TableColumn<CererePrietenie, String> sentDateColumn;
    @FXML private Label sentPageLabel;
    @FXML private Button sentPrevButton;
    @FXML private Button sentNextButton;
    @FXML private Label infoLabel;

    private SocialNetworkService service;
    private RaportService raportService;
    private int pageSize;
    private int usersPage, friendsPage, receivedPage, sentPage;
    private Long currentUserId;
    private boolean reloading;

    @FXML private void initialize() {
        userIdColumn.setCellValueFactory(v -> new ReadOnlyObjectWrapper<Number>(v.getValue().getId()));
        firstNameColumn.setCellValueFactory(v -> new ReadOnlyStringWrapper(v.getValue().getFirstName()));
        lastNameColumn.setCellValueFactory(v -> new ReadOnlyStringWrapper(v.getValue().getLastName()));
        friendIdColumn.setCellValueFactory(v -> new ReadOnlyObjectWrapper<Number>(v.getValue().getId()));
        friendNameColumn.setCellValueFactory(v -> new ReadOnlyStringWrapper(fullName(v.getValue())));
        receivedIdColumn.setCellValueFactory(v -> new ReadOnlyObjectWrapper<Number>(v.getValue().getId()));
        receivedFromColumn.setCellValueFactory(v -> new ReadOnlyStringWrapper(
                Long.toString(v.getValue().getFromId())));
        receivedStatusColumn.setCellValueFactory(v -> new ReadOnlyStringWrapper(v.getValue().getStatus().name()));
        receivedDateColumn.setCellValueFactory(v -> new ReadOnlyStringWrapper(
                DATE_FORMAT.format(v.getValue().getDate())));
        sentIdColumn.setCellValueFactory(v -> new ReadOnlyObjectWrapper<Number>(v.getValue().getId()));
        sentToColumn.setCellValueFactory(v -> new ReadOnlyStringWrapper(
                Long.toString(v.getValue().getToId())));
        sentStatusColumn.setCellValueFactory(v -> new ReadOnlyStringWrapper(v.getValue().getStatus().name()));
        sentDateColumn.setCellValueFactory(v -> new ReadOnlyStringWrapper(
                DATE_FORMAT.format(v.getValue().getDate())));

        usersTable.setItems(users);
        friendsTable.setItems(friends);
        receivedTable.setItems(received);
        sentTable.setItems(sent);
        usersTable.getSelectionModel().selectedItemProperty().addListener((obs, previous, selected) -> {
            if (reloading) return;
            if (selected == null) {
                currentUserId = null;
                resetDetailPages();
                refreshCurrentUserLabel();
                safelyRefreshDetails();
                return;
            }
            if (!selected.getId().equals(currentUserId)) {
                currentUserId = selected.getId();
                refreshCurrentUserLabel();
                resetDetailPages();
                safelyRefreshDetails();
            }
        });
        receivedTable.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> {
            boolean pending = selected != null && selected.getStatus() == FriendRequestStatus.PENDING;
            approveButton.setDisable(!pending);
            rejectButton.setDisable(!pending);
        });
        approveButton.setDisable(true);
        rejectButton.setDisable(true);
    }

    /** Connects controller to service and subscribes to mutation notifications.
     * @param service application service
     * @param pageSize positive configured size
     */
    public void setService(SocialNetworkService service, int pageSize) {
        this.service = service;
        if (pageSize <= 0) throw new IllegalArgumentException("Dimensiune pagina invalida");
        this.pageSize = pageSize;
        service.addObserver(this);
        refreshAll();
    }

    /** Injects the read-only reporting service.
     * @param raportService report calculation service
     */
    public void setRaportService(RaportService raportService) {
        this.raportService = raportService;
    }

    /** Unsubscribes on window close. */
    public void dispose() {
        if (service != null) service.removeObserver(this);
    }

    /** {@inheritDoc} */
    @Override public void update() { refreshAll(); }

    private static String fullName(User user) {
        return user.getFirstName() + " " + user.getLastName();
    }

    private void resetDetailPages() { friendsPage = receivedPage = sentPage = 0; }

    private void refreshAll() {
        if (service == null) return;
        try {
            refreshUsers();
            refreshDetails();
            infoLabel.setText("Date sincronizate. Dimensiune pagina: " + pageSize);
        } catch (ValidationException | RepositoryException | IllegalArgumentException
                 | AlreadyExistsException | NotFoundException ex) {
            MessageAlert.showError("Eroare la reincarcare", ex.getMessage());
        }
    }

    private void refreshUsers() {
        Page<User> data = service.getUsersOnPage(new Pageable(usersPage, pageSize));
        int maxPage = maxPageIndex(data);
        if (usersPage > maxPage) {
            usersPage = maxPage;
            data = service.getUsersOnPage(new Pageable(usersPage, pageSize));
        }
        reloading = true;
        try {
            users.setAll(data.elementsOnPage());
            User selected = null;
            if (currentUserId != null) {
                for (User user : users) {
                    if (user.getId().equals(currentUserId)) { selected = user; break; }
                }
            }
            if (selected == null && !users.isEmpty()) selected = users.get(0);
            Long nextId = selected == null ? null : selected.getId();
            if (!java.util.Objects.equals(currentUserId, nextId)) resetDetailPages();
            currentUserId = nextId;
            usersTable.getSelectionModel().select(selected);
        } finally {
            reloading = false;
        }
        updatePageControls(usersPage, data, usersPageLabel, usersPrevButton, usersNextButton);
        refreshCurrentUserLabel();
    }

    /** Keeps the visible user identity synchronized with the selection. */
    private void refreshCurrentUserLabel() {
        currentUserLabel.setText(currentUserId == null
                ? "Niciun utilizator selectat"
                : "Utilizator curent: " + fullName(usersTable.getSelectionModel().getSelectedItem())
                  + " (#" + currentUserId + ")");
        selectionHintLabel.setText(currentUserId == null
                ? "Adauga un utilizator pentru a incepe."
                : "Cererile primite/trimise apartin utilizatorului selectat in tabel.");
    }

    private void refreshDetails() {
        friends.clear(); received.clear(); sent.clear();
        if (currentUserId == null) {
            setEmptyDetailControls();
            return;
        }
        Page<User> friendData = service.getFriendsOnPage(currentUserId, new Pageable(friendsPage, pageSize));
        int maxFriendsPage = maxPageIndex(friendData);
        if (friendsPage > maxFriendsPage) {
            friendsPage = maxFriendsPage;
            friendData = service.getFriendsOnPage(currentUserId, new Pageable(friendsPage, pageSize));
        }
        friends.setAll(friendData.elementsOnPage());
        updatePageControls(friendsPage, friendData, friendsPageLabel, friendsPrevButton, friendsNextButton);
        Page<CererePrietenie> inbox = service.getReceivedRequestsOnPage(
                currentUserId, new Pageable(receivedPage, pageSize));
        int maxInboxPage = maxPageIndex(inbox);
        if (receivedPage > maxInboxPage) {
            receivedPage = maxInboxPage;
            inbox = service.getReceivedRequestsOnPage(currentUserId, new Pageable(receivedPage, pageSize));
        }
        received.setAll(inbox.elementsOnPage());
        updatePageControls(receivedPage, inbox, receivedPageLabel, receivedPrevButton, receivedNextButton);
        Page<CererePrietenie> outbox = service.getSentRequestsOnPage(
                currentUserId, new Pageable(sentPage, pageSize));
        int maxSentPage = maxPageIndex(outbox);
        if (sentPage > maxSentPage) {
            sentPage = maxSentPage;
            outbox = service.getSentRequestsOnPage(currentUserId, new Pageable(sentPage, pageSize));
        }
        sent.setAll(outbox.elementsOnPage());
        updatePageControls(sentPage, outbox, sentPageLabel, sentPrevButton, sentNextButton);
        approveButton.setDisable(true);
        rejectButton.setDisable(true);
    }

    private void setEmptyDetailControls() {
        friendsPageLabel.setText("Pagina 0 din 0 | Total: 0");
        receivedPageLabel.setText("Pagina 0 din 0 | Total: 0");
        sentPageLabel.setText("Pagina 0 din 0 | Total: 0");
        for (Button b : new Button[]{friendsPrevButton, friendsNextButton,
                receivedPrevButton, receivedNextButton, sentPrevButton, sentNextButton,
                approveButton, rejectButton}) b.setDisable(true);
    }

    private int maxPageIndex(Page<?> page) {
        return (int) Math.min(Integer.MAX_VALUE - 1L,
                Math.max(0, page.totalPages(pageSize) - 1L));
    }

    private void updatePageControls(int currentPage, Page<?> data, Label label,
                                    Button prevButton, Button nextButton) {
        long totalPages = data.totalPages(pageSize);
        label.setText("Pagina " + (totalPages == 0 ? 0 : currentPage + 1)
                + " din " + totalPages + " | Total: " + data.totalNumberOfElements());
        prevButton.setDisable(currentPage == 0);
        nextButton.setDisable(currentPage + 1 >= totalPages);
    }

    private void safelyRefreshDetails() {
        try { refreshDetails(); }
        catch (ValidationException | RepositoryException | IllegalArgumentException
               | AlreadyExistsException | NotFoundException ex) {
            MessageAlert.showError("Eroare", ex.getMessage());
        }
    }

    private void editUserDialog(User selected) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/edit-user.fxml"));
            Parent root = loader.load();
            Stage stage = new Stage();
            stage.setTitle(selected == null ? "Adauga utilizator" : "Modifica utilizator");
            stage.initModality(Modality.WINDOW_MODAL);
            stage.initOwner(usersTable.getScene().getWindow());
            stage.setScene(new Scene(root));
            stage.getScene().getStylesheets().add(getClass().getResource("/css/app.css").toExternalForm());
            EditMessageTaskController controller = loader.getController();
            controller.setService(service, selected, stage);
            stage.setResizable(false);
            stage.showAndWait();
        } catch (IOException ex) {
            MessageAlert.showError("Fereastra indisponibila", ex.getMessage());
        }
    }

    /** Opens the reports dialog for the currently selected user. */
    @FXML private void onReports() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null || raportService == null) {
            MessageAlert.showInfo("Rapoarte", "Selecteaza mai intai un utilizator.");
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/reports-view.fxml"));
            Parent root = loader.load();
            ReportsController controller = loader.getController();
            controller.setService(raportService, selected);
            Stage stage = new Stage();
            stage.setTitle("Rapoarte | " + fullName(selected));
            stage.initModality(Modality.WINDOW_MODAL);
            stage.initOwner(usersTable.getScene().getWindow());
            Scene scene = new Scene(root, 900, 650);
            scene.getStylesheets().add(getClass().getResource("/css/app.css").toExternalForm());
            stage.setScene(scene);
            stage.setMinWidth(740);
            stage.setMinHeight(540);
            stage.showAndWait();
        } catch (IOException ex) {
            MessageAlert.showError("Fereastra indisponibila", ex.getMessage());
        }
    }

    @FXML private void onAddUser() { editUserDialog(null); }
    @FXML private void onEditUser() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            MessageAlert.showError("Selectie lipsa", "Selecteaza utilizatorul de modificat"); return;
        }
        editUserDialog(selected);
    }
    @FXML private void onDeleteUser() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            MessageAlert.showError("Selectie lipsa", "Selecteaza utilizatorul de sters"); return;
        }
        if (!MessageAlert.confirm("Stergere utilizator",
                "Stergi definitiv utilizatorul " + fullName(selected)
                + " (#" + selected.getId() + ") si toate prieteniile/cererile sale?")) return;
        try { service.removeUser(selected.getId()); }
        catch (ValidationException | RepositoryException | IllegalArgumentException
               | AlreadyExistsException | NotFoundException ex) {
            MessageAlert.showError("Stergere esuata", ex.getMessage());
        }
    }
    @FXML private void onSendRequest() {
        if (currentUserId == null) {
            MessageAlert.showError("Selectie lipsa", "Selecteaza mai intai utilizatorul expeditor"); return;
        }
        try {
            long recipientId = Long.parseLong(recipientIdField.getText().trim());
            CererePrietenie request = service.sendFriendRequest(currentUserId, recipientId);
            recipientIdField.clear();
            MessageAlert.showInfo("Cerere trimisa", "Cererea #" + request.getId()
                    + " este PENDING. Prietenia se creeaza doar la acceptare.");
        } catch (ValidationException | RepositoryException | IllegalArgumentException
                 | AlreadyExistsException | NotFoundException ex) {
            MessageAlert.showError("Cerere invalida", ex.getMessage());
        }
    }
    @FXML private void onApproveRequest() { respond(true); }
    @FXML private void onRejectRequest() { respond(false); }

    private void respond(boolean approve) {
        CererePrietenie selected = receivedTable.getSelectionModel().getSelectedItem();
        if (selected == null || currentUserId == null) {
            MessageAlert.showError("Selectie lipsa", "Selecteaza cererea primita"); return;
        }
        try {
            service.respondToFriendRequest(selected.getId(), currentUserId, approve);
            MessageAlert.showInfo("Raspuns salvat", "Cererea a devenit "
                    + (approve ? "APPROVED. Prietenia a fost salvata." : "REJECTED."));
        } catch (ValidationException | RepositoryException | IllegalArgumentException
                 | AlreadyExistsException | NotFoundException ex) {
            MessageAlert.showError("Nu se poate raspunde", ex.getMessage());
        }
    }

    @FXML private void onUsersPrev() { if (usersPage > 0) { usersPage--; refreshAll(); } }
    @FXML private void onUsersNext() { usersPage++; resetDetailPages(); refreshAll(); }
    @FXML private void onFriendsPrev() { if (friendsPage > 0) { friendsPage--; safelyRefreshDetails(); } }
    @FXML private void onFriendsNext() { friendsPage++; safelyRefreshDetails(); }
    @FXML private void onReceivedPrev() { if (receivedPage > 0) { receivedPage--; safelyRefreshDetails(); } }
    @FXML private void onReceivedNext() { receivedPage++; safelyRefreshDetails(); }
    @FXML private void onSentPrev() { if (sentPage > 0) { sentPage--; safelyRefreshDetails(); } }
    @FXML private void onSentNext() { sentPage++; safelyRefreshDetails(); }
    @FXML private void onRefresh() { refreshAll(); }
}
