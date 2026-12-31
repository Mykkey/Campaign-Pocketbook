package dnd.ui;

import dnd.rules.EncounterMath.Difficulty;
import dnd.rules.EncounterTemplates;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;

import java.util.Optional;

/** Asks for a new encounter's name, what shape to start from and how hard it should be for the party. */
final class NewEncounterDialog {
    private NewEncounterDialog() { }

    record Result(String name, EncounterTemplates template, Difficulty difficulty) { }

    static Optional<Result> show(Window owner, int partySize, int partyLevel) {
        Dialog<Result> d = new Dialog<>();
        d.setTitle("New encounter");
        d.setHeaderText("Plan a fight for " + partySize + " characters of level " + partyLevel);
        if (owner != null) d.initOwner(owner);
        TextField name = new TextField("New Encounter");
        ComboBox<EncounterTemplates> template = new ComboBox<>(FXCollections.observableArrayList(EncounterTemplates.values()));
        template.setValue(EncounterTemplates.BLANK);
        template.setPrefWidth(420);
        ComboBox<Difficulty> diff = new ComboBox<>(FXCollections.observableArrayList(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD, Difficulty.DEADLY));
        diff.setValue(Difficulty.MEDIUM);
        diff.disableProperty().bind(template.valueProperty().isEqualTo(EncounterTemplates.BLANK));
        template.valueProperty().addListener((o, a, t) -> {
            if (t != null && t != EncounterTemplates.BLANK) diff.setValue(t.difficulty);
        });
        Label note = new Label("The creatures are picked from your cards and the common enemies. You can swap, add or remove any of them afterwards, "
                + "and the party can be changed in the encounter.");
        note.setWrapText(true);
        note.setMaxWidth(420);
        note.setStyle("-fx-text-fill: -t-text3; -fx-font-size: 0.917em;");
        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(8);
        g.setPadding(new Insets(10));
        g.addRow(0, new Label("Name"), name);
        g.addRow(1, new Label("Start from"), template);
        g.addRow(2, new Label("How hard"), diff);
        g.add(note, 0, 3, 2, 1);
        d.getDialogPane().setContent(g);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        d.setResultConverter(b -> b == ButtonType.OK
                ? new Result(name.getText().isBlank() ? "New Encounter" : name.getText().trim(), template.getValue(), diff.getValue()) : null);
        javafx.application.Platform.runLater(() -> {
            name.requestFocus();
            name.selectAll();
        });
        return d.showAndWait();
    }
}
