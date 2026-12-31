package dnd.ui;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The Simple / Advanced setting of an editor. Each editor opens with the essentials; ticking "Show all fields" reveals
 * the rest (nothing is ever removed). The choice is remembered for each kind of editor, and the "Simple mode" switch in
 * Settings sets all of them at once.
 */
public final class Advanced {
    private Advanced() { }

    private static final Map<String, BooleanProperty> PROPERTIES = new LinkedHashMap<>();

    private static String settingKey(String editor) {
        return "ui.advanced." + editor;
    }

    /** True if this editor shows all its fields (false = only the essentials, the default). */
    public static synchronized BooleanProperty property(String editor) {
        return PROPERTIES.computeIfAbsent(editor, k -> {
            BooleanProperty p = new SimpleBooleanProperty(AppSettings.getBoolean(settingKey(k), false));
            p.addListener((o, a, n) -> AppSettings.setBoolean(settingKey(k), n));
            return p;
        });
    }

    /** Shows or hides every editor's extra fields at once (the Simple mode switch in Settings). */
    public static synchronized void setAll(boolean advanced) {
        for (String k : new String[]{"card", "encounter", "session", "quest"}) property(k).set(advanced);
    }

    /** True if every editor is in Simple mode. */
    public static synchronized boolean allSimple() {
        for (String k : new String[]{"card", "encounter", "session", "quest"}) if (property(k).get()) return false;
        return true;
    }

    /** The tick box that switches an editor between Simple and Advanced. */
    public static CheckBox toggle(String editor, String what) {
        CheckBox box = new CheckBox("Show all fields");
        box.selectedProperty().bindBidirectional(property(editor));
        box.setTooltip(IconButtons.tip("Simple mode shows only the essentials. Tick this to also show " + what + ". Nothing is removed, and your choice is remembered."));
        return box;
    }

    /** Shows or hides a node without leaving a gap. */
    public static void show(Node n, boolean visible) {
        n.setVisible(visible);
        n.setManaged(visible);
    }
}
