package dnd.ui;

import dnd.library.CommonEnemies;
import dnd.model.Card;
import dnd.model.Combatant.Side;
import dnd.model.Encounter;
import dnd.rules.EncounterBuilder;
import dnd.rules.EncounterBuilder.Creature;
import dnd.rules.EncounterBuilder.Line;
import dnd.rules.EncounterMath;
import dnd.rules.EncounterMath.Difficulty;
import dnd.storage.ProjectStore;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * A tab for planning a fight: the creatures (from your cards), how many of each, and how hard that is for your
 * party. The party (size and level) is remembered with the project. Load the encounter from the battle setup.
 */
public class EncounterEditor extends BorderPane implements ItemView {
    private final Encounter enc;
    private final ProjectStore store;
    private final Consumer<String> openItem;

    private final VBox rows = new VBox(6);
    private final VBox summary = new VBox(6);

    public EncounterEditor(Encounter enc, ProjectStore store, Consumer<String> onRename, Consumer<String> openItem) {
        this.enc = enc;
        this.store = store;
        this.openItem = openItem;

        TextField name = new TextField(enc.name);
        name.setFont(Font.font("System", FontWeight.BOLD, UiScale.px(20)));
        name.textProperty().addListener((o, a, n) -> {
            if (n.isBlank()) return;
            enc.name = n.trim();
            store.markEncounterDirty(enc);
            onRename.accept(enc.name);
        });

        // common enemies: pick straight from a dropdown, no card needed in the project
        ComboBox<Card> common = new ComboBox<>();
        common.setPromptText("Add a common enemy...");
        common.setPrefWidth(220);
        common.setVisibleRowCount(14);
        common.setTooltip(IconButtons.tip("Goblins, orcs, wolves and your own homebrew creatures. They work in any project without making a card first."));
        common.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Card c) { return c == null ? "" : c.name; }

            @Override public Card fromString(String s) { return null; }
        });
        common.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(Card c, boolean empty) {
                super.updateItem(c, empty);
                setText(empty || c == null ? null : c.name + "   (CR " + (c.challenge == null || c.challenge.isBlank() ? "?" : c.challenge) + ")");
            }
        });
        common.setOnShowing(e -> common.getItems().setAll(CommonEnemies.shared().list())); // picks up edits and new homebrew
        common.getItems().setAll(CommonEnemies.shared().list());
        common.valueProperty().addListener((o, a, c) -> {
            if (c == null) return;
            addCommon(c);
            javafx.application.Platform.runLater(() -> common.setValue(null));
        });
        Button manage = new Button("Edit common enemies...");
        manage.setTooltip(IconButtons.tip("Change their stats, remove ones you never use, or add your own homebrew creatures"));
        manage.setOnAction(e -> CommonEnemiesDialog.show(getScene() == null ? null : getScene().getWindow(), store, null));

        Button add = new Button("+ From my cards...");
        add.setTooltip(IconButtons.tip("Pick a card from this project (player characters, NPCs, custom monsters)"));
        add.setOnAction(e -> addCreature());
        Button build = new Button("Build for me...");
        build.setTooltip(IconButtons.tip("Pick a difficulty and a theme and get a balanced fight for your party to start from"));
        build.setOnAction(e -> buildForMe());
        HBox addBar = new HBox(8, build, common, add, manage);
        addBar.setAlignment(Pos.CENTER_LEFT);

        TextArea notes = new TextArea(enc.notes == null ? "" : enc.notes);
        notes.setPromptText("Notes: where it happens, tactics, what the enemies want, how it ends...");
        notes.setWrapText(true);
        notes.setPrefRowCount(5);
        notes.textProperty().addListener((o, a, n) -> {
            enc.notes = n;
            store.markEncounterDirty(enc);
        });

        Label hint = new Label("To run this fight: open a battlemap, press Battle, then Load encounter.");
        hint.setStyle("-fx-text-fill: -t-text3;");
        hint.setWrapText(true);

        // ---- treasure for this fight
        ComboBox<dnd.loot.LootGenerator.Kind> lootKind = new ComboBox<>(javafx.collections.FXCollections.observableArrayList(dnd.loot.LootGenerator.Kind.values()));
        lootKind.setValue(dnd.loot.LootGenerator.Kind.INDIVIDUAL);
        lootKind.setTooltip(IconButtons.tip("A creature's pockets: every enemy carries some coin at its own level. A hoard: one stash at the level of the strongest enemy."));
        Button rollLoot = new Button("Roll treasure");
        rollLoot.setTooltip(IconButtons.tip("Rolls treasure from the enemies' challenge ratings. Roll again for something different; you can edit the text."));
        Button copyLoot = new Button("Copy");
        Button toSession = new Button("Add to a session...");
        toSession.setTooltip(IconButtons.tip("Adds this treasure to the notes of one of your sessions"));
        TextArea lootText = new TextArea(enc.loot == null ? "" : enc.loot);
        lootText.setPromptText("Treasure the enemies carry or guard. Press Roll treasure, or write your own.");
        lootText.setWrapText(true);
        lootText.setPrefRowCount(6);
        lootText.textProperty().addListener((o, a, n) -> {
            enc.loot = n == null || n.isBlank() ? null : n;
            store.markEncounterDirty(enc);
        });
        rollLoot.setOnAction(e -> {
            List<dnd.loot.EncounterLoot.Creature> fight = new ArrayList<>();
            for (Encounter.Entry en : enc.entries) {
                Card c = cardOf(en);
                if (c != null && en.side == Side.ENEMY) fight.add(new dnd.loot.EncounterLoot.Creature(c.name, c.challenge, en.count));
            }
            lootText.setText(dnd.loot.EncounterLoot.roll(fight, lootKind.getValue(), new java.util.Random()).text());
        });
        copyLoot.setOnAction(e -> {
            javafx.scene.input.ClipboardContent cc = new javafx.scene.input.ClipboardContent();
            cc.putString(lootText.getText());
            javafx.scene.input.Clipboard.getSystemClipboard().setContent(cc);
        });
        toSession.setOnAction(e -> addLootToSession(lootText.getText()));
        HBox lootBar = new HBox(8, lootKind, rollLoot, copyLoot, toSession);
        lootBar.setAlignment(Pos.CENTER_LEFT);

        CheckBox allFields = Advanced.toggle("encounter", "each creature's side and group, editing common enemies and treasure");
        Label treasureLabel = sectionLabel("Treasure");
        Node[] treasure = {treasureLabel, lootBar, lootText};
        Runnable fold = () -> {
            boolean all = Advanced.property("encounter").get();
            Advanced.show(manage, all);
            for (Node n : treasure) Advanced.show(n, all || enc.loot != null);
        };
        fold.run();
        Advanced.property("encounter").addListener((o, a, n) -> {
            fold.run();
            rebuild();
        });
        VBox left = new VBox(10, name, allFields, hint, sectionLabel("Creatures"), rows, addBar, sectionLabel("Notes"), notes,
                treasureLabel, lootBar, lootText);
        left.setPadding(new Insets(14));
        ScrollPane leftScroll = new ScrollPane(left);
        leftScroll.setFitToWidth(true);

        summary.setPadding(new Insets(14));
        summary.setStyle("-fx-background-color: -t-slate;");
        ScrollPane rightScroll = new ScrollPane(summary);
        rightScroll.setFitToWidth(true);
        rightScroll.setStyle("-fx-background: -t-slate;");

        SplitPane split = new SplitPane(leftScroll, rightScroll);
        Panels.remember(split, "editor.encounter", 0.62);
        setCenter(split);
        rebuild();
    }

    private record SessionPick(dnd.model.Session session) {
        @Override
        public String toString() {
            return session.label();
        }
    }

    /** Appends the treasure to the notes of a session the user picks. */
    private void addLootToSession(String loot) {
        if (loot == null || loot.isBlank()) return;
        List<dnd.model.Session> sessions = store.allSessions();
        if (sessions.isEmpty()) {
            new Alert(Alert.AlertType.INFORMATION, "There are no sessions yet. Make a session first, then add the treasure to it.").show();
            return;
        }
        List<SessionPick> picks = new ArrayList<>();
        for (dnd.model.Session s : sessions) picks.add(new SessionPick(s));
        ChoiceDialog<SessionPick> d = new ChoiceDialog<>(picks.get(picks.size() - 1), picks);
        d.setTitle("Add treasure to a session");
        d.setHeaderText("Which session found this treasure?");
        if (getScene() != null) d.initOwner(getScene().getWindow());
        d.showAndWait().ifPresent(pick -> {
            dnd.model.Session s = pick.session();
            String block = "Treasure from " + enc.name + ":\n" + loot.trim();
            s.summary = s.summary == null || s.summary.isBlank() ? block : s.summary.stripTrailing() + "\n\n" + block;
            store.markSessionDirty(s);
            new Alert(Alert.AlertType.INFORMATION, "Added to " + s.label() + ". If that session is open in a tab, close and reopen it to see the change.").show();
        });
    }

    private static Label sectionLabel(String text) {
        Label l = new Label(text.toUpperCase());
        l.setStyle("-fx-font-size: 0.917em; -fx-font-weight: bold; -fx-text-fill: -t-heading; -fx-padding: 6 0 0 0;");
        return l;
    }

    // ================================================================ rows

    private void changed() {
        store.markEncounterDirty(enc);
        rebuildSummary();
    }

    private void rebuild() {
        rows.getChildren().clear();
        if (enc.entries.isEmpty()) {
            Label none = new Label("No creatures yet. Pick a common enemy from the dropdown below, or add one of your own cards.");
            none.setStyle("-fx-text-fill: -t-text3;");
            none.setWrapText(true);
            rows.getChildren().add(none);
        }
        for (Encounter.Entry en : new ArrayList<>(enc.entries)) rows.getChildren().add(row(en));
        rebuildSummary();
    }

    private HBox row(Encounter.Entry en) {
        Card card = cardOf(en);
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(6));
        row.setStyle("-fx-background-color: -t-surface; -fx-border-color: -t-border; -fx-background-radius: 5; -fx-border-radius: 5;");

        Label name = new Label(card == null ? "(deleted creature)" : card.name + (en.libraryId != null ? "   (common enemy)" : ""));
        name.setStyle("-fx-font-weight: bold;" + (card == null ? " -fx-text-fill: -t-danger;" : ""));
        Label info = new Label(card == null ? "This creature was deleted, so it is left out of the totals."
                : "CR " + (card.challenge == null || card.challenge.isBlank() ? "?" : card.challenge)
                + " | " + EncounterMath.xpOf(card.xp, card.challenge) + " XP each | AC " + card.ac + " | HP " + card.hpMax);
        info.setStyle("-fx-text-fill: -t-text3; -fx-font-size: 0.917em;");
        VBox who = new VBox(1, name, info);
        HBox.setHgrow(who, Priority.ALWAYS);

        Spinner<Integer> count = new Spinner<>(1, 50, Math.max(1, en.count));
        count.setEditable(true);
        count.setPrefWidth(72);
        count.valueProperty().addListener((o, a, n) -> {
            if (n == null) return;
            en.count = n;
            changed();
        });

        ComboBox<Side> side = new ComboBox<>(FXCollections.observableArrayList(Side.values()));
        side.setValue(en.side);
        side.setTooltip(IconButtons.tip("Enemies count towards the difficulty. Allies and players do not."));
        side.valueProperty().addListener((o, a, n) -> {
            if (n == null) return;
            en.side = n;
            changed();
        });

        CheckBox group = new CheckBox("Group");
        group.setSelected(en.group);
        group.setTooltip(IconButtons.tip("They share one initiative and take their turn together"));
        group.selectedProperty().addListener((o, a, n) -> {
            en.group = n;
            store.markEncounterDirty(enc);
        });

        Hyperlink open = new Hyperlink(en.libraryId != null ? "Edit stats" : "Card");
        open.setDisable(card == null);
        open.setOnAction(e -> {
            if (en.libraryId != null) CommonEnemiesDialog.show(getScene() == null ? null : getScene().getWindow(), store, en.libraryId);
            else openItem.accept(en.cardId);
        });

        Button remove = new Button("x");
        remove.setTooltip(IconButtons.tip("Remove from this encounter"));
        remove.setOnAction(e -> {
            enc.entries.remove(en);
            store.markEncounterDirty(enc);
            rebuild();
        });
        CheckBox keep = new CheckBox("Keep");
        keep.setSelected(en.locked);
        keep.setTooltip(IconButtons.tip("Keep this creature as it is when you build again or make the fight easier or harder"));
        keep.selectedProperty().addListener((o, a, n) -> {
            en.locked = n;
            store.markEncounterDirty(enc);
        });
        Button swap = new Button("Swap");
        swap.setTooltip(IconButtons.tip("Replace this creature with a similar one (same sort of strength), keeping the number"));
        swap.setDisable(card == null || en.side != Side.ENEMY);
        swap.setOnAction(e -> showSwapMenu(swap, en));
        boolean all = Advanced.property("encounter").get();
        Advanced.show(side, all || en.side != Side.ENEMY); // allies and players always show their side
        Advanced.show(group, all);
        row.getChildren().addAll(who, count, swap, keep, side, group, open, remove);
        return row;
    }

    // ================================================================ adding

    /** The creature behind an entry: a project card, or a common enemy from the shared library. */
    private Card cardOf(Encounter.Entry en) {
        if (en.libraryId != null) return CommonEnemies.shared().get(en.libraryId);
        return en.cardId == null ? null : store.card(en.cardId);
    }

    private void addCommon(Card c) {
        for (Encounter.Entry en : enc.entries) {
            if (c.id.equals(en.libraryId)) {
                en.count++;
                store.markEncounterDirty(enc);
                rebuild();
                return;
            }
        }
        Side side = c.kind == Card.Kind.PLAYER ? Side.PLAYER : c.kind == Card.Kind.NPC ? Side.ALLY : Side.ENEMY;
        enc.entries.add(Encounter.Entry.common(c.id, 1, side, c.kind == Card.Kind.MONSTER));
        store.markEncounterDirty(enc);
        rebuild();
    }

    private void addCreature() {
        List<Card> picked = pickCards();
        for (Card c : picked) addCreature(c);
    }

    private void addCreature(Card c) {
        for (Encounter.Entry en : enc.entries) {
            if (c.id.equals(en.cardId)) { // already in the fight: one more of them
                en.count++;
                store.markEncounterDirty(enc);
                rebuild();
                return;
            }
        }
        Side side = c.kind == Card.Kind.PLAYER ? Side.PLAYER : c.kind == Card.Kind.NPC ? Side.ALLY : Side.ENEMY;
        enc.entries.add(new Encounter.Entry(c.id, 1, side, c.kind == Card.Kind.MONSTER));
        store.markEncounterDirty(enc);
        rebuild();
    }

    private List<Card> pickCards() {
        List<Card> cards = new ArrayList<>();
        for (String id : store.allCardIds()) {
            Card c = store.card(id);
            if (c != null) cards.add(c);
        }
        cards.sort(Comparator.comparing((Card c) -> c.kind).thenComparing(c -> c.name.toLowerCase()));
        FilteredList<Card> shown = new FilteredList<>(FXCollections.observableArrayList(cards), c -> true);

        Dialog<List<Card>> d = new Dialog<>();
        d.setTitle("Add creatures");
        d.setHeaderText("Pick the cards to add to " + enc.name + " (Ctrl-click or Shift-click to pick several)");
        if (getScene() != null) d.initOwner(getScene().getWindow());
        TextField filter = new TextField();
        filter.setPromptText("Search by name...");
        ListView<Card> list = new ListView<>(shown);
        list.setPrefSize(420, 340);
        list.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        list.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(Card c, boolean empty) {
                super.updateItem(c, empty);
                setText(empty || c == null ? null : c.name + "   (" + c.kind.name().toLowerCase() + ", CR "
                        + (c.challenge == null || c.challenge.isBlank() ? "?" : c.challenge) + ")");
            }
        });
        filter.textProperty().addListener((o, a, n) -> {
            String q = n.trim().toLowerCase();
            shown.setPredicate(c -> q.isEmpty() || c.name.toLowerCase().contains(q));
        });
        list.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && list.getSelectionModel().getSelectedItem() != null) {
                d.setResult(new ArrayList<>(list.getSelectionModel().getSelectedItems()));
                d.close();
            }
        });
        Label empty = new Label("There are no cards yet. Create some with + Card first.");
        d.getDialogPane().setContent(cards.isEmpty() ? new VBox(8, empty) : new VBox(8, filter, list));
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        d.getDialogPane().lookupButton(ButtonType.OK).disableProperty()
                .bind(javafx.beans.binding.Bindings.isEmpty(list.getSelectionModel().getSelectedItems()));
        d.setResultConverter(b -> b == ButtonType.OK ? new ArrayList<>(list.getSelectionModel().getSelectedItems()) : null);
        return d.showAndWait().orElse(List.of());
    }

    // ================================================================ difficulty

    private void rebuildSummary() {
        summary.getChildren().clear();

        // ---- the party
        Label partyTitle = sectionLabel("Your party");
        Spinner<Integer> size = new Spinner<>(1, 12, store.project.partySize);
        size.setEditable(true);
        size.setPrefWidth(72);
        Spinner<Integer> level = new Spinner<>(1, 20, store.project.partyLevel);
        level.setEditable(true);
        level.setPrefWidth(72);
        size.valueProperty().addListener((o, a, n) -> {
            if (n == null) return;
            store.project.partySize = n;
            store.markProjectDirty();
            javafx.application.Platform.runLater(this::rebuildSummary);
        });
        level.valueProperty().addListener((o, a, n) -> {
            if (n == null) return;
            store.project.partyLevel = n;
            store.markProjectDirty();
            javafx.application.Platform.runLater(this::rebuildSummary);
        });
        HBox party = new HBox(8, new Label("Characters"), size, new Label("Level"), level);
        party.setAlignment(Pos.CENTER_LEFT);

        // ---- the maths: only enemies count
        int monsters = 0, totalXp = 0;
        for (Encounter.Entry en : enc.entries) {
            Card c = cardOf(en);
            if (c == null || en.side != Side.ENEMY) continue;
            monsters += Math.max(0, en.count);
            totalXp += Math.max(0, en.count) * EncounterMath.xpOf(c.xp, c.challenge);
        }
        int partySize = store.project.partySize, partyLevel = store.project.partyLevel;
        double mult = EncounterMath.multiplier(monsters, partySize);
        int adjusted = EncounterMath.adjustedXp(totalXp, monsters, partySize);
        Difficulty diff = EncounterMath.difficulty(adjusted, partyLevel, partySize);
        int[] t = EncounterMath.thresholds(partyLevel, partySize);

        Label verdict = new Label(monsters == 0 ? "No enemies yet" : diff.label);
        verdict.setFont(Font.font("System", FontWeight.BOLD, UiScale.px(28)));
        verdict.setStyle("-fx-text-fill: " + (monsters == 0 ? "-t-text3" : colour(diff)) + ";");
        Label forParty = new Label("for " + partySize + " characters of level " + partyLevel);
        forParty.setStyle("-fx-text-fill: -t-text2;");

        Label xp = new Label(monsters + " enemies, " + totalXp + " XP, x" + trim(mult) + " for the number of enemies = "
                + adjusted + " adjusted XP");
        xp.setWrapText(true);
        Label share = new Label(monsters == 0 || partySize == 0 ? "" : "About " + (totalXp / Math.max(1, partySize))
                + " XP for each character when it is over.");
        share.setStyle("-fx-text-fill: -t-text2;");

        // a bar against the deadly budget with the thresholds marked
        double max = Math.max(t[3] * 1.25, adjusted * 1.05);
        StackPane bar = new StackPane();
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPrefHeight(18);
        bar.setMaxHeight(18);
        bar.setStyle("-fx-background-color: -t-surface2; -fx-background-radius: 9;");
        Region fill = new Region();
        fill.setStyle("-fx-background-color: " + (monsters == 0 ? "-t-border" : colour(diff)) + "; -fx-background-radius: 9;");
        fill.setMaxHeight(18);
        bar.widthProperty().addListener((o, a, w) -> fill.setPrefWidth(w.doubleValue() * Math.min(1, adjusted / max)));
        fill.setMaxWidth(Region.USE_PREF_SIZE);
        fill.setPrefWidth(0);
        bar.getChildren().add(fill);

        GridPane budget = new GridPane();
        budget.setHgap(14);
        budget.setVgap(2);
        String[] names = {"Easy", "Medium", "Hard", "Deadly"};
        for (int i = 0; i < 4; i++) {
            Label n = new Label(names[i]);
            n.setStyle("-fx-text-fill: -t-text2;");
            Label v = new Label(t[i] + " XP");
            v.setStyle("-fx-font-weight: bold;");
            budget.add(n, 0, i);
            budget.add(v, 1, i);
        }
        Label note = new Label("Rated with the 5e Dungeon Master's Guide method. Only enemies count; allies and players "
                + "do not. It is a guide: terrain, tactics and resources change how a fight really goes.");
        note.setWrapText(true);
        note.setStyle("-fx-text-fill: -t-text3; -fx-font-size: 0.917em;");

        List<Line> lines = enemyLines();
        Label hintLabel = new Label(EncounterBuilder.hint(lines, partySize, partyLevel));
        hintLabel.setWrapText(true);
        hintLabel.setStyle("-fx-text-fill: -t-text2;");
        Button easier = new Button("Easier");
        easier.setTooltip(IconButtons.tip("Take creatures away, as few as possible, until the fight is one step easier"));
        easier.setOnAction(e -> applyLines(EncounterBuilder.easier(enemyLines(), store.project.partySize, store.project.partyLevel)));
        Button harder = new Button("Harder");
        harder.setTooltip(IconButtons.tip("Add creatures, as few as possible, until the fight is one step harder"));
        harder.setOnAction(e -> applyLines(EncounterBuilder.harder(enemyLines(), store.project.partySize, store.project.partyLevel)));
        ComboBox<Difficulty> makeIt = new ComboBox<>(FXCollections.observableArrayList(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD, Difficulty.DEADLY));
        makeIt.setPromptText("Make it...");
        makeIt.setTooltip(IconButtons.tip("Add or take away creatures until the fight is exactly this hard (creatures marked Keep are not touched)"));
        makeIt.setOnAction(e -> {
            Difficulty d = makeIt.getValue();
            if (d != null) applyLines(EncounterBuilder.adjustTo(enemyLines(), store.project.partySize, store.project.partyLevel, d));
        });
        Button reroll = new Button("Reroll");
        reroll.setTooltip(IconButtons.tip("Build the same kind of fight again with different creatures"));
        reroll.setVisible(lastBuild != null);
        reroll.setManaged(lastBuild != null);
        reroll.setOnAction(e -> runBuild(lastBuild, true));
        HBox tune = new HBox(8, easier, harder, makeIt, reroll);
        tune.setAlignment(Pos.CENTER_LEFT);
        easier.setDisable(monsters == 0);
        harder.setDisable(monsters == 0);

        summary.getChildren().addAll(partyTitle, party, sectionLabel("Difficulty"), verdict, forParty, bar, xp, share, tune, hintLabel,
                sectionLabel("Your party's budget"), budget, note);
    }

    // ================================================================ building and adjusting

    private record BuildParams(Difficulty difficulty, String theme, EncounterBuilder.Style style, boolean mine, boolean common) { }

    private BuildParams lastBuild;
    private long buildSeed = System.nanoTime();

    private static String keyOf(Encounter.Entry en) {
        return en.libraryId != null ? "lib:" + en.libraryId : "card:" + en.cardId;
    }

    private static Creature creatureOf(String key, Card c) {
        return new Creature(key, c.name, c.challenge, EncounterMath.xpOf(c.xp, c.challenge), c.creatureType);
    }

    /** Everything an encounter could be built from: this project's creature and NPC cards and the common enemies. */
    private List<Creature> pool(boolean mine, boolean common) {
        List<Creature> out = new ArrayList<>();
        if (mine) {
            for (String id : store.allCardIds()) {
                Card c = store.card(id);
                if (c != null && c.kind != Card.Kind.PLAYER) out.add(creatureOf("card:" + id, c));
            }
        }
        if (common) for (Card c : CommonEnemies.shared().list()) out.add(creatureOf("lib:" + c.id, c));
        return out;
    }

    /** The enemies of this encounter as builder lines (allies, players and deleted creatures are not included). */
    private List<Line> enemyLines() {
        List<Line> out = new ArrayList<>();
        for (Encounter.Entry en : enc.entries) {
            Card c = cardOf(en);
            if (c == null || en.side != Side.ENEMY) continue;
            out.add(new Line(creatureOf(keyOf(en), c), Math.max(0, en.count), en.locked));
        }
        return out;
    }

    /** Makes the enemies of this encounter the given lines (keeping each creature's own settings such as Group). */
    private void applyLines(List<Line> lines) {
        java.util.Map<String, Line> wanted = new java.util.LinkedHashMap<>();
        for (Line l : lines) wanted.put(l.creature().key(), l);
        List<Encounter.Entry> out = new ArrayList<>();
        for (Encounter.Entry en : enc.entries) {
            Card c = cardOf(en);
            if (c == null || en.side != Side.ENEMY) {
                out.add(en);
                continue;
            }
            Line l = wanted.remove(keyOf(en));
            if (l == null) continue;
            en.count = l.count();
            en.locked = l.locked();
            out.add(en);
        }
        for (Line l : wanted.values()) {
            String key = l.creature().key();
            boolean lib = key.startsWith("lib:");
            String id = key.substring(key.indexOf(':') + 1);
            Card c = lib ? CommonEnemies.shared().get(id) : store.card(id);
            boolean group = c == null || c.kind == Card.Kind.MONSTER;
            Encounter.Entry en = lib ? Encounter.Entry.common(id, l.count(), Side.ENEMY, group) : new Encounter.Entry(id, l.count(), Side.ENEMY, group);
            en.locked = l.locked();
            out.add(en);
        }
        enc.entries.clear();
        enc.entries.addAll(out);
        store.markEncounterDirty(enc);
        rebuild();
    }

    /** The "Build for me" window. */
    private void buildForMe() {
        Dialog<BuildParams> d = new Dialog<>();
        d.setTitle("Build an encounter");
        d.setHeaderText("A balanced fight for " + store.project.partySize + " characters of level " + store.project.partyLevel
                + " (change the party on the right). Creatures marked Keep stay.");
        if (getScene() != null) d.initOwner(getScene().getWindow());
        ComboBox<Difficulty> diff = new ComboBox<>(FXCollections.observableArrayList(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD, Difficulty.DEADLY));
        diff.setValue(lastBuild == null ? Difficulty.MEDIUM : lastBuild.difficulty());
        ComboBox<String> theme = new ComboBox<>(FXCollections.observableArrayList("Anything", "undead", "beast", "humanoid", "giant", "dragon",
                "fiend", "monstrosity", "goblin", "orc", "wolf", "skeleton"));
        theme.setEditable(true);
        theme.setValue(lastBuild == null || lastBuild.theme().isBlank() ? "Anything" : lastBuild.theme());
        theme.setTooltip(IconButtons.tip("A kind of creature (undead, beast...) or part of a name (goblin). Type your own."));
        ComboBox<EncounterBuilder.Style> style = new ComboBox<>(FXCollections.observableArrayList(EncounterBuilder.Style.values()));
        style.setValue(lastBuild == null ? EncounterBuilder.Style.MIXED : lastBuild.style());
        style.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(EncounterBuilder.Style s) { return s == null ? "" : s.label; }

            @Override public EncounterBuilder.Style fromString(String s) { return null; }
        });
        CheckBox mine = new CheckBox("My cards (monsters and NPCs in this project)");
        mine.setSelected(lastBuild == null || lastBuild.mine());
        CheckBox common = new CheckBox("Common enemies");
        common.setSelected(lastBuild == null || lastBuild.common());
        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(8);
        g.setPadding(new Insets(10));
        g.addRow(0, new Label("How hard"), diff);
        g.addRow(1, new Label("Theme"), theme);
        g.addRow(2, new Label("Shape"), style);
        g.add(mine, 1, 3);
        g.add(common, 1, 4);
        d.getDialogPane().setContent(g);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        ((Button) d.getDialogPane().lookupButton(ButtonType.OK)).setText("Build");
        d.getDialogPane().lookupButton(ButtonType.OK).disableProperty().bind(mine.selectedProperty().not().and(common.selectedProperty().not()));
        d.setResultConverter(b -> {
            if (b != ButtonType.OK) return null;
            String t = theme.getEditor().getText() == null ? "" : theme.getEditor().getText().trim();
            if (t.equalsIgnoreCase("Anything")) t = "";
            return new BuildParams(diff.getValue(), t, style.getValue(), mine.isSelected(), common.isSelected());
        });
        d.showAndWait().ifPresent(p -> runBuild(p, false));
    }

    private void runBuild(BuildParams p, boolean reroll) {
        lastBuild = p;
        if (reroll) buildSeed++; else buildSeed = System.nanoTime();
        List<Line> locked = new ArrayList<>();
        for (Line l : enemyLines()) if (l.locked()) locked.add(l);
        List<Creature> pool = pool(p.mine(), p.common());
        List<Line> built = EncounterBuilder.build(pool, store.project.partySize, store.project.partyLevel, p.difficulty(), p.theme(), p.style(), locked, buildSeed);
        if (built.size() == locked.size()) {
            new Alert(Alert.AlertType.INFORMATION, "No creatures fit that theme. Try 'Anything', a different word, or add the common enemies.").show();
            return;
        }
        // keep the allies and players; the enemies are replaced by what was built
        applyLines(built);
    }

    private void showSwapMenu(Node anchor, Encounter.Entry en) {
        Card c = cardOf(en);
        if (c == null) return;
        List<Line> lines = enemyLines();
        Line line = null;
        for (Line l : lines) if (l.creature().key().equals(keyOf(en))) line = l;
        if (line == null) return;
        String theme = lastBuild == null ? "" : lastBuild.theme();
        List<Creature> options = EncounterBuilder.swapCandidates(pool(true, true), lines, line, theme);
        ContextMenu menu = new ContextMenu();
        if (options.isEmpty()) {
            MenuItem none = new MenuItem("Nothing similar to swap in");
            none.setDisable(true);
            menu.getItems().add(none);
        }
        for (int i = 0; i < Math.min(14, options.size()); i++) {
            Creature o = options.get(i);
            MenuItem item = new MenuItem(o.name() + "   (CR " + o.challenge() + ")");
            final Line from = line;
            item.setOnAction(e -> {
                List<Line> now = new ArrayList<>();
                for (Line l : enemyLines()) now.add(l.creature().key().equals(from.creature().key()) ? new Line(o, l.count(), l.locked()) : l);
                applyLines(now);
            });
            menu.getItems().add(item);
        }
        menu.show(anchor, javafx.geometry.Side.BOTTOM, 0, 0);
    }

    private static String trim(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }

    private static String colour(Difficulty d) {
        return switch (d) {
            case TRIVIAL -> "#64748b";
            case EASY -> "#16a34a";
            case MEDIUM -> "#ca8a04";
            case HARD -> "#ea580c";
            case DEADLY -> "#b91c1c";
        };
    }

    // ================================================================ ItemView

    @Override public String itemId() { return enc.id; }

    @Override public void undo() { }

    @Override public void redo() { }

    @Override public void activated() {
        // a creature's card may have been edited (its Challenge rating, XP, name...) since this tab was last shown
        rebuild();
    }

    @Override public boolean selectTool(int index) { return false; }
}
