package dnd.ui;

import dnd.search.CommandPalette;
import dnd.search.CommandPalette.Entry;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

import java.util.List;
import java.util.function.Consumer;

/** The Ctrl+P window: type to find an item or an action, arrow keys to choose, Enter to go. */
final class CommandPaletteDialog {
    private CommandPaletteDialog() { }

    static void show(Window owner, List<Entry> all, Consumer<Entry> run) {
        Stage stage = new Stage(StageStyle.UTILITY);
        stage.setTitle("Go to or do...");
        if (owner != null) {
            stage.initOwner(owner);
            stage.initModality(Modality.WINDOW_MODAL);
        }
        TextField query = new TextField();
        query.setPromptText("Type an item's name, or something to do: new card, quick npc, settings...");
        ListView<Entry> list = new ListView<>();
        list.setPrefSize(560, 360);
        list.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(Entry e, boolean empty) {
                super.updateItem(e, empty);
                if (empty || e == null) {
                    setText(null);
                    return;
                }
                String d = e.detail() == null || e.detail().isBlank() ? "" : "     " + e.detail();
                setText((e.command() ? "> " : "") + e.label() + d);
            }
        });
        Runnable refresh = () -> {
            list.setItems(FXCollections.observableArrayList(CommandPalette.filter(all, query.getText(), 40)));
            if (!list.getItems().isEmpty()) list.getSelectionModel().select(0);
        };
        refresh.run();
        query.textProperty().addListener((o, a, n) -> refresh.run());
        Runnable go = () -> {
            Entry e = list.getSelectionModel().getSelectedItem();
            if (e == null) return;
            stage.close();
            run.accept(e);
        };
        query.setOnKeyPressed(ev -> {
            if (ev.getCode() == KeyCode.DOWN) {
                list.getSelectionModel().selectNext();
                ev.consume();
            } else if (ev.getCode() == KeyCode.UP) {
                list.getSelectionModel().selectPrevious();
                ev.consume();
            } else if (ev.getCode() == KeyCode.ENTER) {
                go.run();
                ev.consume();
            } else if (ev.getCode() == KeyCode.ESCAPE) {
                stage.close();
                ev.consume();
            }
        });
        list.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) go.run();
        });
        VBox box = new VBox(8, query, list);
        box.setPadding(new Insets(10));
        javafx.scene.Scene scene = new javafx.scene.Scene(box);
        Theme.apply(scene);
        stage.setScene(scene);
        stage.show();
        javafx.application.Platform.runLater(query::requestFocus);
    }
}
