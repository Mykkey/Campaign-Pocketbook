package dnd.ui;

import dnd.rules.CardTemplates;
import dnd.rules.MonsterBuilder;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.Optional;

/**
 * Asks for a card's name and what to start it from: a blank player or creature, an example monster, or a "quick monster"
 * made from nothing but a challenge rating and a role.
 */
public final class NewCardDialog {
    private NewCardDialog() { }

    public record Result(String name, String templateId) { }

    private static final String[] TYPES = {"humanoid", "beast", "undead", "giant", "dragon", "fiend", "celestial", "fey", "monstrosity", "ooze", "construct", "elemental", "plant", "aberration"};

    public static Optional<Result> show(Window owner) {
        Dialog<Result> d = new Dialog<>();
        d.setTitle("New card");
        d.setHeaderText("Create a character or creature card");
        if (owner != null) d.initOwner(owner);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField name = new TextField();
        name.setPromptText("Name (leave empty to use the template's name)");

        // ---- start from a template, with a search box
        TextField search = new TextField();
        search.setPromptText("Search the templates...");
        FilteredList<CardTemplates.Template> shown = new FilteredList<>(FXCollections.observableArrayList(CardTemplates.list()), t -> true);
        ListView<CardTemplates.Template> templates = new ListView<>(shown);
        templates.getSelectionModel().select(1); // blank creature
        templates.setPrefSize(420, 220);
        VBox.setVgrow(templates, Priority.ALWAYS);
        search.textProperty().addListener((o, a, n) -> {
            String q = n.trim().toLowerCase();
            shown.setPredicate(t -> q.isEmpty() || t.toString().toLowerCase().contains(q));
            if (!shown.isEmpty()) templates.getSelectionModel().select(0);
        });

        // ---- or a quick monster
        CheckBox quick = new CheckBox("Quick monster: just pick how tough and how it fights");
        ComboBox<String> cr = new ComboBox<>();
        for (int i = 0; i < 34; i++) cr.getItems().add(crLabel(i));
        cr.setValue("1");
        ComboBox<MonsterBuilder.Role> role = new ComboBox<>(FXCollections.observableArrayList(MonsterBuilder.Role.values()));
        role.setValue(MonsterBuilder.Role.BRUTE);
        ComboBox<String> type = new ComboBox<>(FXCollections.observableArrayList(TYPES));
        type.setEditable(true);
        type.setValue("humanoid");
        HBox quickRow = new HBox(8, new Label("Challenge"), cr, role, type);
        quickRow.setAlignment(Pos.CENTER_LEFT);
        Label quickHint = new Label("Fills in armor class, hit points, an attack and its damage for that challenge rating, from the Dungeon Master's Guide table. Change anything afterwards.");
        quickHint.setWrapText(true);
        quickHint.setStyle("-fx-text-fill: -t-text3; -fx-font-size: 0.917em;");
        VBox quickBox = new VBox(6, quick, quickRow, quickHint);
        quickRow.disableProperty().bind(quick.selectedProperty().not());
        templates.disableProperty().bind(quick.selectedProperty());
        search.disableProperty().bind(quick.selectedProperty());

        VBox box = new VBox(8, new Label("Name"), name, new Label("Start from"), search, templates, new Separator(), quickBox);
        box.setPadding(new Insets(10));
        d.getDialogPane().setContent(box);

        Node ok = d.getDialogPane().lookupButton(ButtonType.OK);
        ok.disableProperty().bind(quick.selectedProperty().not().and(templates.getSelectionModel().selectedItemProperty().isNull()));
        templates.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && templates.getSelectionModel().getSelectedItem() != null) ((Button) ok).fire();
        });
        d.setResultConverter(bt -> {
            if (bt != ButtonType.OK) return null;
            if (quick.isSelected()) {
                String t = type.getEditor().getText() == null ? "" : type.getEditor().getText().trim();
                return new Result(name.getText().trim(), CardTemplates.quick(cr.getValue(), role.getValue(), t));
            }
            CardTemplates.Template t = templates.getSelectionModel().getSelectedItem();
            return t == null ? null : new Result(name.getText().trim(), t.id);
        });
        javafx.application.Platform.runLater(name::requestFocus);
        return d.showAndWait();
    }

    private static String crLabel(int index) {
        return switch (index) {
            case 0 -> "0";
            case 1 -> "1/8";
            case 2 -> "1/4";
            case 3 -> "1/2";
            default -> String.valueOf(index - 3);
        };
    }
}
