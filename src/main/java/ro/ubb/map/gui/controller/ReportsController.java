package ro.ubb.map.gui.controller;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import ro.ubb.map.domain.User;
import ro.ubb.map.exception.NotFoundException;
import ro.ubb.map.exception.RepositoryException;
import ro.ubb.map.gui.utils.MessageAlert;
import ro.ubb.map.service.RaportService;
import ro.ubb.map.service.RaportService.*;

/** JavaFX controller for the four on-demand reports; no SQL or report aggregation here. */
public final class ReportsController {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private RaportService service;
    private long userId;

    @FXML private Label reportUserLabel;
    @FXML private DatePicker fromDate, toDate;
    @FXML private Spinner<Integer> topN;
    @FXML private TableView<HistoryEntry> historyTable;
    @FXML private TableColumn<HistoryEntry, String> historyDate, historyType, historyUser, historyStatus;
    @FXML private TableView<UserStat> topTable;
    @FXML private TableColumn<UserStat, Number> topId, topCount;
    @FXML private TableColumn<UserStat, String> topName;
    @FXML private TableView<Suggestion> suggestionsTable;
    @FXML private TableColumn<Suggestion, Number> suggestionId, mutualCount;
    @FXML private TableColumn<Suggestion, String> suggestionName;
    @FXML private PieChart statusChart;
    @FXML private BarChart<String, Number> monthChart;
    @FXML private Label statusSummary;

    /** Initializes input controls and maps report record fields to table columns. */
    @FXML private void initialize() {
        fromDate.setValue(LocalDate.now().minusMonths(1));
        toDate.setValue(LocalDate.now());
        topN.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 1000000, 5));
        textColumn(historyDate, h -> DATE.format(h.date()));
        textColumn(historyType, h -> switch (h.type()) {
            case FRIENDSHIP -> "Prietenie creata";
            case SENT -> "Cerere trimisa";
            case RECEIVED -> "Cerere primita";
        });
        textColumn(historyUser, h -> fullName(h.otherUser()) + " (#" + h.otherUser().getId() + ")");
        textColumn(historyStatus, h -> h.status() == null ? "—" : h.status().name());
        numberColumn(topId, u -> u.user().getId());
        textColumn(topName, u -> fullName(u.user()));
        numberColumn(topCount, UserStat::nrPrieteni);
        numberColumn(suggestionId, s -> s.user().getId());
        textColumn(suggestionName, s -> fullName(s.user()));
        numberColumn(mutualCount, Suggestion::nrPrieteniComuni);
    }

    /** Injects the reporting service and captures the currently selected user.
     * @param service report service
     * @param user selected user of the main window
     */
    public void setService(RaportService service, User user) {
        this.service = service;
        this.userId = user.getId();
        reportUserLabel.setText("Utilizator curent: " + fullName(user) + " (#" + userId + ")");
    }

    /** Formats a user for display. */
    private static String fullName(User u) { return u.getFirstName() + " " + u.getLastName(); }

    /** Maps a text-valued record field into an observable table cell. */
    private static <T> void textColumn(TableColumn<T, String> column, Function<T, String> value) {
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
    }

    /** Maps a numeric record field into an observable table cell. */
    private static <T> void numberColumn(TableColumn<T, Number> column, Function<T, Number> value) {
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
    }

    /** Displays the report and informs the user when it is empty. */
    private static <T> void display(TableView<T> table, List<T> data) {
        table.setItems(FXCollections.observableArrayList(data));
        if (data.isEmpty()) MessageAlert.showInfo("Raport gol", "Nu exista date pentru acest raport.");
    }

    /** Converts expected calculation and persistence failures into UI alerts. */
    private void safely(Runnable calculation) {
        try { calculation.run(); }
        catch (RepositoryException | NotFoundException | IllegalArgumentException ex) {
            MessageAlert.showError("Raport indisponibil", ex.getMessage());
        }
    }

    /** Clears both date inputs and the previous history. */
    @FXML private void onClearPeriod() {
        fromDate.setValue(null);
        toDate.setValue(null);
        historyTable.getItems().clear();
    }

    /** Validates the period and calculates the selected user history. */
    @FXML private void onHistory() {
        LocalDate from = fromDate.getValue(), to = toDate.getValue();
        if (from == null || to == null || from.isAfter(to)) {
            historyTable.getItems().clear();
            MessageAlert.showError("Perioada invalida", "Alege ambele date. Data de inceput nu poate depasi data de final.");
            return;
        }
        safely(() -> display(historyTable, service.history(userId, from, to)));
    }

    /** Calculates the global top N ranking. */
    @FXML private void onTop() {
        safely(() -> display(topTable, service.topUsers(topN.getValue())));
    }

    /** Calculates friends-of-friends suggestions. */
    @FXML private void onSuggestions() {
        safely(() -> display(suggestionsTable, service.suggestions(userId)));
    }

    /** Calculates and displays both statistics series. */
    @FXML private void onStatistics() {
        safely(() -> {
            Statistics stats = service.statistics(userId);
            statusChart.setData(FXCollections.observableArrayList(stats.statuses().stream()
                    .filter(s -> s.count() > 0)
                    .map(s -> new PieChart.Data(s.status().name() + " (" + s.count() + ")", s.count()))
                    .toList()));
            statusSummary.setText(stats.statuses().stream()
                    .map(s -> s.status().name() + ": " + s.count())
                    .collect(java.util.stream.Collectors.joining("    |    ")));
            XYChart.Series<String, Number> series = new XYChart.Series<>();
            series.setName("Prietenii noi");
            series.setData(FXCollections.observableArrayList(stats.months().stream()
                    .map(m -> new XYChart.Data<String, Number>(m.month().toString(), m.count()))
                    .toList()));
            monthChart.getData().setAll(List.of(series));
            if (stats.months().isEmpty() && stats.statuses().stream().allMatch(s -> s.count() == 0))
                MessageAlert.showInfo("Raport gol", "Utilizatorul nu are cereri sau prietenii.");
        });
    }
}
