package dnd.ui;

import dnd.model.Session;
import dnd.rules.EncounterBuilder;
import dnd.storage.ProjectStore;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The "run the session" page: everything a DM needs at the table on one screen. Prep checklist and progress clocks on the
 * left, this session's encounters and what came up in the middle, and on the right notes jotted at the table, the
 * quick generators, handouts for the players and dice.
 */
final class SessionRunView extends BorderPane {
    /** What the page can call on: the generators and the rules, owned by the main window. */
    record Tools(Runnable names, Runnable npc, Runnable loot, Runnable rules) { }

    private final Session session;
    private final ProjectStore store;
    private final Consumer<String> openItem;
    private final Supplier<List<String>> picker;
    private final Runnable changed;
    private final VBox prepRows = new VBox(4);
    private final VBox clockRows = new VBox(8);
    private final VBox encounterRows = new VBox(6);
    private final VBox otherRows = new VBox(4);
    private final Random random = new Random();

    SessionRunView(Session session, ProjectStore store, Consumer<String> openItem, Supplier<List<String>> picker, Supplier<Tools> tools,
                   Runnable changed, Runnable appendNotes) {
        this.session = session;
        this.store = store;
        this.openItem = openItem;
        this.picker = picker;
        this.changed = changed;

        setTop(topBar());

        // ---- left: prep and clocks
        TextField newPrep = new TextField();
        newPrep.setPromptText("Add a thing to prepare...");
        Button addPrep = new Button("Add");
        Runnable doAddPrep = () -> {
            if (newPrep.getText().isBlank()) return;
            session.prep.add(new Session.PrepItem(newPrep.getText().trim(), false));
            newPrep.clear();
            rebuildPrep();
            changed.run();
        };
        addPrep.setOnAction(e -> doAddPrep.run());
        newPrep.setOnAction(e -> doAddPrep.run());
        Button standard = new Button("Use the standard steps");
        standard.setTooltip(IconButtons.tip("Add the usual session prep steps: strong start, scenes, secrets and clues, places, people, fights and treasure"));
        standard.setOnAction(e -> {
            session.prep.addAll(Session.defaultPrep());
            rebuildPrep();
            changed.run();
        });
        HBox prepAdd = new HBox(6, newPrep, addPrep);
        HBox.setHgrow(newPrep, Priority.ALWAYS);

        TextField clockName = new TextField();
        clockName.setPromptText("New clock, e.g. The ritual");
        ComboBox<Integer> segs = new ComboBox<>();
        segs.getItems().addAll(4, 6, 8, 10, 12);
        segs.setValue(6);
        segs.setTooltip(IconButtons.tip("How many segments the clock has"));
        Button addClock = new Button("Add clock");
        Runnable doAddClock = () -> {
            if (clockName.getText().isBlank()) return;
            session.clocks.add(new Session.Clock(clockName.getText().trim(), segs.getValue()));
            clockName.clear();
            rebuildClocks();
            changed.run();
        };
        addClock.setOnAction(e -> doAddClock.run());
        clockName.setOnAction(e -> doAddClock.run());
        HBox clockAdd = new HBox(6, clockName, segs, addClock);
        HBox.setHgrow(clockName, Priority.ALWAYS);

        VBox left = column(heading("Prepare"), prepRows, prepAdd, standard, heading("Clocks"), clockRows, clockAdd);

        // ---- middle: encounters and what came up
        Button addEnc = new Button("+ Add an encounter...");
        addEnc.setTooltip(IconButtons.tip("Pick the fights you plan to use this session"));
        addEnc.setOnAction(e -> {
            boolean any = false;
            for (String id : picker.get()) {
                if (!session.related.contains(id)) {
                    session.related.add(id);
                    any = true;
                }
            }
            if (any) {
                rebuildMiddle();
                changed.run();
            }
        });
        Label runHint = new Label("To run a fight: open a battlemap, press Battle, then Load encounter.");
        runHint.setWrapText(true);
        runHint.setStyle("-fx-text-fill: -t-text3; -fx-font-size: 0.917em;");
        VBox middle = column(heading("Encounters"), encounterRows, addEnc, runHint, heading("Also in play"), otherRows);

        // ---- right: notes, tools, handouts
        TextArea notes = new TextArea(session.tableNotes == null ? "" : session.tableNotes);
        notes.setPromptText("Jot things down as they happen: what the players decided, names they made up, loose ends...");
        notes.setWrapText(true);
        notes.setPrefRowCount(10);
        notes.textProperty().addListener((o, a, n) -> {
            session.tableNotes = n;
            changed.run();
        });
        Button toWriteUp = new Button("Add these to \"What happened\"");
        toWriteUp.setTooltip(IconButtons.tip("Copies your table notes onto the end of the write-up and clears them here"));
        toWriteUp.setOnAction(e -> {
            appendNotes.run();
            notes.clear();
        });

        Button names = new Button("Names");
        names.setOnAction(e -> tools.get().names().run());
        Button npc = new Button("Quick NPC");
        npc.setOnAction(e -> tools.get().npc().run());
        Button loot = new Button("Loot");
        loot.setOnAction(e -> tools.get().loot().run());
        Button rules = new Button("Rules");
        rules.setOnAction(e -> tools.get().rules().run());
        FlowPane toolRow = new FlowPane(6, 6, names, npc, loot, rules);

        Button picture = new Button("Show a picture...");
        picture.setTooltip(IconButtons.tip("Opens a window with a picture (a map, a letter, a portrait) to drag to the players' screen"));
        picture.setOnAction(e -> showPicture());
        Button text = new Button("Show some text...");
        text.setTooltip(IconButtons.tip("Opens a window with a few lines of text (a note handed to the party, a riddle) for the players' screen"));
        text.setOnAction(e -> showText());
        FlowPane handoutRow = new FlowPane(6, 6, picture, text);

        VBox right = column(heading("Notes at the table"), notes, toWriteUp, heading("Quick tools"), toolRow, heading("Handouts for the players"), handoutRow);

        GridPane grid = new GridPane();
        grid.setHgap(0);
        double[] widths = {28, 38, 34};
        for (double w : widths) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(w);
            cc.setHgrow(Priority.ALWAYS);
            grid.getColumnConstraints().add(cc);
        }
        RowConstraints rc = new RowConstraints();
        rc.setVgrow(Priority.ALWAYS);
        rc.setFillHeight(true);
        grid.getRowConstraints().add(rc);
        grid.add(scroll(left), 0, 0);
        grid.add(scroll(middle), 1, 0);
        grid.add(scroll(right), 2, 0);
        setCenter(grid);

        rebuildPrep();
        rebuildClocks();
        rebuildMiddle();
    }

    private static ScrollPane scroll(Node n) {
        ScrollPane s = new ScrollPane(n);
        s.setFitToWidth(true);
        return s;
    }

    private static VBox column(Node... nodes) {
        VBox box = new VBox(8, nodes);
        box.setPadding(new Insets(12));
        return box;
    }

    private static Label heading(String text) {
        Label l = new Label(text.toUpperCase());
        l.setStyle("-fx-font-size: 0.917em; -fx-font-weight: bold; -fx-text-fill: -t-heading; -fx-padding: 6 0 0 0;");
        return l;
    }

    // ================================================================ top bar

    private HBox topBar() {
        Label title = new Label(session.label());
        title.setStyle("-fx-font-size: 1.3em; -fx-font-weight: bold;");
        Label party = new Label(store.project.partySize + " characters, level " + store.project.partyLevel);
        party.setStyle("-fx-text-fill: -t-text2;");
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        Label result = new Label("");
        result.setStyle("-fx-font-size: 1.4em; -fx-font-weight: bold; -fx-min-width: 150;");
        HBox dice = new HBox(4);
        dice.setAlignment(Pos.CENTER_LEFT);
        for (int sides : new int[]{4, 6, 8, 10, 12, 20, 100}) {
            Button b = new Button("d" + sides);
            b.setTooltip(IconButtons.tip("Roll a d" + sides));
            b.setOnAction(e -> result.setText("d" + sides + ": " + (1 + random.nextInt(sides))));
            dice.getChildren().add(b);
        }
        TextField formula = new TextField();
        formula.setPromptText("2d6+3");
        formula.setPrefWidth(80);
        formula.setOnAction(e -> dnd.rules.Dice.parse(formula.getText().trim()).ifPresentOrElse(
                d -> result.setText(formula.getText().trim() + ": " + d.roll(random)), () -> result.setText("?")));
        formula.setTooltip(IconButtons.tip("Type dice such as 2d6+3 and press Enter"));
        HBox bar = new HBox(10, title, party, gap, dice, formula, result);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(8, 12, 8, 12));
        bar.setStyle("-fx-background-color: -t-slate; -fx-border-color: transparent transparent -t-border transparent;");
        return bar;
    }

    // ================================================================ prep

    private void rebuildPrep() {
        prepRows.getChildren().clear();
        if (session.prep.isEmpty()) {
            Label none = new Label("Nothing on the list yet. Add your own, or use the standard steps.");
            none.setWrapText(true);
            none.setStyle("-fx-text-fill: -t-text3;");
            prepRows.getChildren().add(none);
        }
        for (Session.PrepItem item : new ArrayList<>(session.prep)) {
            CheckBox done = new CheckBox(item.text);
            done.setSelected(item.done);
            done.setWrapText(true);
            done.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(done, Priority.ALWAYS);
            done.selectedProperty().addListener((o, a, n) -> {
                item.done = n;
                changed.run();
            });
            Button remove = new Button("x");
            remove.setTooltip(IconButtons.tip("Remove from the list"));
            remove.setOnAction(e -> {
                session.prep.remove(item);
                rebuildPrep();
                changed.run();
            });
            HBox row = new HBox(6, done, remove);
            row.setAlignment(Pos.CENTER_LEFT);
            prepRows.getChildren().add(row);
        }
        if (!session.prep.isEmpty()) {
            long ticked = session.prep.stream().filter(p -> p.done).count();
            Label progress = new Label(ticked + " of " + session.prep.size() + " done");
            progress.setStyle("-fx-text-fill: -t-text3; -fx-font-size: 0.917em;");
            prepRows.getChildren().add(progress);
        }
    }

    // ================================================================ clocks

    private void rebuildClocks() {
        clockRows.getChildren().clear();
        if (session.clocks.isEmpty()) {
            Label none = new Label("A clock counts towards something happening: add one for a ritual, a siege or a guard patrol, and fill a segment each time the party takes too long.");
            none.setWrapText(true);
            none.setStyle("-fx-text-fill: -t-text3;");
            clockRows.getChildren().add(none);
        }
        for (Session.Clock clock : new ArrayList<>(session.clocks)) {
            Label name = new Label(clock.name + (clock.full() ? "   - it has struck!" : ""));
            name.setStyle("-fx-font-weight: bold;" + (clock.full() ? " -fx-text-fill: -t-danger;" : ""));
            HBox segments = new HBox(3);
            for (int i = 0; i < clock.segments; i++) {
                final int idx = i;
                boolean on = i < clock.filled;
                Button seg = new Button(on ? "●" : "○");
                seg.setStyle("-fx-padding: 2 5 2 5;");
                seg.setTooltip(IconButtons.tip(on ? "Empty this segment and the ones after it" : "Fill up to this segment"));
                seg.setOnAction(e -> {
                    clock.filled = idx < clock.filled ? idx : idx + 1;
                    rebuildClocks();
                    changed.run();
                });
                segments.getChildren().add(seg);
            }
            Button plus = new Button("+1");
            plus.setTooltip(IconButtons.tip("Fill one more segment"));
            plus.setOnAction(e -> {
                clock.tick(1);
                rebuildClocks();
                changed.run();
            });
            Button remove = new Button("x");
            remove.setTooltip(IconButtons.tip("Remove this clock"));
            remove.setOnAction(e -> {
                session.clocks.remove(clock);
                rebuildClocks();
                changed.run();
            });
            HBox row = new HBox(6, segments, plus, remove);
            row.setAlignment(Pos.CENTER_LEFT);
            clockRows.getChildren().add(new VBox(2, name, row));
        }
    }

    // ================================================================ encounters and what came up

    private void rebuildMiddle() {
        encounterRows.getChildren().clear();
        otherRows.getChildren().clear();
        boolean anyEncounter = false;
        for (String id : new ArrayList<>(session.related)) {
            if (!store.itemExists(id)) continue;
            if (store.isEncounter(id)) {
                anyEncounter = true;
                encounterRows.getChildren().add(encounterRow(id));
            } else {
                Hyperlink link = new Hyperlink(store.itemNameOrNull(id));
                link.setOnAction(e -> openItem.accept(id));
                otherRows.getChildren().add(link);
            }
        }
        if (!anyEncounter) {
            Label none = new Label("No encounters picked for this session yet.");
            none.setStyle("-fx-text-fill: -t-text3;");
            encounterRows.getChildren().add(none);
        }
        if (otherRows.getChildren().isEmpty()) {
            Label none = new Label("Characters, maps, quests and boards added to this session show here.");
            none.setWrapText(true);
            none.setStyle("-fx-text-fill: -t-text3;");
            otherRows.getChildren().add(none);
        }
    }

    private Node encounterRow(String id) {
        dnd.model.Encounter enc = store.encounter(id);
        Label name = new Label(enc == null ? "(missing)" : enc.name);
        name.setStyle("-fx-font-weight: bold;");
        String verdict = "";
        String colour = "-t-text2";
        if (enc != null) {
            var lines = EncounterPool.enemyLines(store, enc);
            if (EncounterBuilder.monsters(lines) > 0) {
                var d = EncounterBuilder.difficulty(lines, store.project.partySize, store.project.partyLevel);
                verdict = d.label + "  (" + EncounterBuilder.monsters(lines) + " enemies)";
            } else {
                verdict = "no enemies yet";
            }
        }
        Label how = new Label(verdict);
        how.setStyle("-fx-text-fill: " + colour + ";");
        VBox who = new VBox(1, name, how);
        HBox.setHgrow(who, Priority.ALWAYS);
        Button open = new Button("Open");
        open.setOnAction(e -> openItem.accept(id));
        Button remove = new Button("x");
        remove.setTooltip(IconButtons.tip("Take it off this session (the encounter itself stays)"));
        remove.setOnAction(e -> {
            session.related.remove(id);
            rebuildMiddle();
            changed.run();
        });
        HBox row = new HBox(6, who, open, remove);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(6));
        row.setStyle("-fx-background-color: -t-surface; -fx-border-color: -t-border; -fx-background-radius: 5; -fx-border-radius: 5;");
        return row;
    }

    // ================================================================ handouts

    private void showPicture() {
        javafx.stage.FileChooser fc = new javafx.stage.FileChooser();
        fc.setTitle("Choose a picture to show the players");
        fc.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("Pictures", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp", "*.webp"));
        java.io.File f = fc.showOpenDialog(getScene() == null ? null : getScene().getWindow());
        if (f == null) return;
        javafx.scene.image.Image img = new javafx.scene.image.Image(f.toURI().toString());
        if (img.isError()) {
            new Alert(Alert.AlertType.WARNING, "That picture could not be opened.").show();
            return;
        }
        HandoutWindow.showImage(getScene() == null ? null : getScene().getWindow(), f.getName(), img);
    }

    private void showText() {
        TextInputDialog d = new TextInputDialog();
        d.setTitle("Show some text");
        d.setHeaderText("What should the players read?");
        d.getEditor().setPromptText("A note, a riddle, an inscription...");
        if (getScene() != null) d.initOwner(getScene().getWindow());
        d.showAndWait().ifPresent(t -> {
            if (!t.isBlank()) HandoutWindow.showText(getScene() == null ? null : getScene().getWindow(), "Handout", t.trim());
        });
    }
}
