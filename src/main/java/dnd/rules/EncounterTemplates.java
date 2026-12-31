package dnd.rules;

import dnd.rules.EncounterBuilder.Style;
import dnd.rules.EncounterMath.Difficulty;

/** Ready-made shapes for a new encounter: pick one and the app builds it for your party. */
public enum EncounterTemplates {
    BLANK("Blank", "Start empty and add the creatures yourself", null, "", Difficulty.MEDIUM),
    AMBUSH("Ambush", "A mixed band of people lying in wait", Style.MIXED, "humanoid", Difficulty.HARD),
    BOSS("Boss and minions", "A leader and the followers around it", Style.BOSS_MINIONS, "", Difficulty.HARD),
    BEASTS("Pack of beasts", "Wolves, rats or other animals hunting together", Style.PACK, "beast", Difficulty.MEDIUM),
    GUARDS("Guards at a gate", "A watch to talk past, sneak by or fight", Style.PACK, "humanoid", Difficulty.EASY),
    UNDEAD("Undead horde", "The dead rising in numbers", Style.PACK, "undead", Difficulty.MEDIUM),
    MONSTER("Single monster", "One big creature", Style.SINGLE, "", Difficulty.HARD),
    MIXED("Mixed group", "Anything that fits the difficulty", Style.MIXED, "", Difficulty.MEDIUM);

    public final String label, summary, theme;
    /** Null for the blank template. */
    public final Style style;
    public final Difficulty difficulty;

    EncounterTemplates(String label, String summary, Style style, String theme, Difficulty difficulty) {
        this.label = label;
        this.summary = summary;
        this.style = style;
        this.theme = theme;
        this.difficulty = difficulty;
    }

    @Override
    public String toString() {
        return label + "  -  " + summary;
    }
}
