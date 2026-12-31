package dnd;

import dnd.rules.EncounterBuilder;
import dnd.rules.EncounterBuilder.Creature;
import dnd.rules.EncounterBuilder.Line;
import dnd.rules.EncounterBuilder.Style;
import dnd.rules.EncounterMath;
import dnd.rules.EncounterMath.Difficulty;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EncounterBuilderTest {
    private static Creature c(String name, String cr, String type) {
        return new Creature(name, name, cr, EncounterMath.xpForChallenge(cr), type);
    }

    private static final List<Creature> POOL = List.of(
            c("Kobold", "1/8", "humanoid"), c("Goblin", "1/4", "humanoid"), c("Wolf", "1/4", "beast"), c("Orc", "1/2", "humanoid"),
            c("Skeleton", "1/4", "undead"), c("Zombie", "1/4", "undead"), c("Ghoul", "1", "undead"), c("Bugbear", "1", "humanoid"),
            c("Ogre", "2", "giant"), c("Wight", "3", "undead"), c("Troll", "5", "giant"), c("Young Dragon", "7", "dragon"));

    @Test
    void buildsLandInTheRequestedBand() {
        for (int size : new int[]{3, 4, 5, 6}) {
            for (int level : new int[]{1, 3, 5, 8}) {
                for (Difficulty d : new Difficulty[]{Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD, Difficulty.DEADLY}) {
                    for (Style s : new Style[]{Style.MIXED, Style.PACK, Style.BOSS_MINIONS}) {
                        List<Line> lines = EncounterBuilder.build(POOL, size, level, d, "", s, List.of(), 7);
                        assertFalse(lines.isEmpty(), size + "/" + level + " " + d + " " + s);
                        assertEquals(d, EncounterBuilder.difficulty(lines, size, level), size + " chars lvl " + level + " " + d + " " + s + " " + lines);
                    }
                }
            }
        }
    }

    @Test
    void sameSeedSameAnswerDifferentSeedUsuallyDifferent() {
        List<Line> a = EncounterBuilder.build(POOL, 4, 3, Difficulty.HARD, "", Style.MIXED, List.of(), 5);
        List<Line> b = EncounterBuilder.build(POOL, 4, 3, Difficulty.HARD, "", Style.MIXED, List.of(), 5);
        assertEquals(a, b);
        boolean different = false;
        for (long seed = 6; seed < 30 && !different; seed++) {
            different = !a.equals(EncounterBuilder.build(POOL, 4, 3, Difficulty.HARD, "", Style.MIXED, List.of(), seed));
        }
        assertTrue(different, "rerolling gives something else");
    }

    @Test
    void themeKeepsToMatchingCreatures() {
        List<Line> lines = EncounterBuilder.build(POOL, 4, 3, Difficulty.MEDIUM, "undead", Style.MIXED, List.of(), 3);
        for (Line l : lines) assertEquals("undead", l.creature().type());
        List<Line> byName = EncounterBuilder.build(POOL, 4, 3, Difficulty.EASY, "gob", Style.PACK, List.of(), 3);
        for (Line l : byName) assertEquals("Goblin", l.creature().name());
        assertTrue(EncounterBuilder.build(POOL, 4, 3, Difficulty.EASY, "nothing like this", Style.PACK, List.of(), 3).isEmpty());
    }

    @Test
    void lockedLinesAreKeptAndCounted() {
        Line ogre = new Line(c("Ogre", "2", "giant"), 1, true);
        List<Line> lines = EncounterBuilder.build(POOL, 4, 3, Difficulty.HARD, "", Style.PACK, List.of(ogre), 11);
        assertEquals(ogre, lines.get(0));
        assertTrue(lines.size() > 1 || EncounterBuilder.difficulty(lines, 4, 3) == Difficulty.HARD);
        for (int i = 1; i < lines.size(); i++) assertNotEquals("Ogre", lines.get(i).creature().name(), "not added twice");
    }

    @Test
    void easierAndHarderMoveOneStep() {
        List<Line> lines = List.of(new Line(c("Goblin", "1/4", "humanoid"), 6, false), new Line(c("Ogre", "2", "giant"), 1, false));
        Difficulty now = EncounterBuilder.difficulty(lines, 4, 3);
        assertEquals(Difficulty.DEADLY, now);
        List<Line> easier = EncounterBuilder.easier(lines, 4, 3);
        assertEquals(Difficulty.HARD, EncounterBuilder.difficulty(easier, 4, 3));
        List<Line> harderAgain = EncounterBuilder.harder(easier, 4, 3);
        assertEquals(Difficulty.DEADLY, EncounterBuilder.difficulty(harderAgain, 4, 3));
        assertEquals(harderAgain, EncounterBuilder.harder(harderAgain, 4, 3), "nothing harder than deadly");
        List<Line> medium = EncounterBuilder.adjustTo(lines, 4, 3, Difficulty.MEDIUM);
        assertEquals(Difficulty.MEDIUM, EncounterBuilder.difficulty(medium, 4, 3));
        List<Line> up = EncounterBuilder.adjustTo(List.of(new Line(c("Goblin", "1/4", "humanoid"), 1, false)), 4, 3, Difficulty.HARD);
        assertEquals(Difficulty.HARD, EncounterBuilder.difficulty(up, 4, 3));
    }

    @Test
    void lockedLinesAreNotChangedByAdjusting() {
        List<Line> lines = List.of(new Line(c("Ogre", "2", "giant"), 3, true), new Line(c("Goblin", "1/4", "humanoid"), 2, false));
        List<Line> easier = EncounterBuilder.adjustTo(lines, 4, 3, Difficulty.EASY);
        assertEquals(3, easier.get(0).count());
        List<Line> onlyLocked = List.of(new Line(c("Ogre", "2", "giant"), 3, true));
        assertEquals(onlyLocked, EncounterBuilder.easier(onlyLocked, 4, 3));
    }

    @Test
    void neverRemovesTheLastCreature() {
        List<Line> one = List.of(new Line(c("Young Dragon", "7", "dragon"), 1, false));
        assertEquals(1, EncounterBuilder.monsters(EncounterBuilder.adjustTo(one, 4, 3, Difficulty.EASY)));
    }

    @Test
    void hintsSayWhatOneCreatureChanges() {
        List<Line> lines = new ArrayList<>(List.of(new Line(c("Ogre", "2", "giant"), 2, false)));
        String hint = EncounterBuilder.hint(lines, 4, 3);
        assertTrue(hint.contains("One fewer Ogre") || hint.contains("One more Ogre"), hint);
        assertEquals("", EncounterBuilder.hint(List.of(), 4, 3));
    }

    @Test
    void swapCandidatesAreSimilarAndNotAlreadyUsed() {
        Line gob = new Line(c("Goblin", "1/4", "humanoid"), 3, false);
        List<Creature> swaps = EncounterBuilder.swapCandidates(POOL, List.of(gob), gob, "");
        assertFalse(swaps.isEmpty());
        for (Creature s : swaps) {
            assertNotEquals("Goblin", s.name());
            assertTrue(s.xp() >= 25 && s.xp() <= 100, s.name());
        }
        assertEquals("humanoid", swaps.get(0).type(), "same kind of creature first");
    }

    @Test
    void bandsLineUpWithTheMaths() {
        int[] t = EncounterMath.thresholds(3, 4);
        int[] hard = EncounterBuilder.band(Difficulty.HARD, 4, 3);
        assertEquals(t[2], hard[0]);
        assertEquals(t[3], hard[1]);
    }

    @Test
    void everyTemplateBuildsSomethingForTheDefaultParty() {
        for (dnd.rules.EncounterTemplates t : dnd.rules.EncounterTemplates.values()) {
            if (t == dnd.rules.EncounterTemplates.BLANK) {
                assertNull(t.style);
                continue;
            }
            List<Line> lines = EncounterBuilder.build(POOL, 4, 3, t.difficulty, t.theme, t.style, List.of(), 1);
            assertFalse(lines.isEmpty(), t.label);
        }
    }
}
