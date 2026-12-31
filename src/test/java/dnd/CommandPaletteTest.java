package dnd;

import dnd.search.CommandPalette;
import dnd.search.CommandPalette.Entry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CommandPaletteTest {
    private static final List<Entry> ALL = List.of(
            new Entry("new.card", "New card", "character creature", true),
            new Entry("new.encounter", "New encounter", "fight battle", true),
            new Entry("quick.npc", "Quick NPC", "random person", true),
            new Entry("item:1", "Goblin Ambush", "encounter  in Act 1", false),
            new Entry("item:2", "Cardinal Voss", "card", false),
            new Entry("item:3", "The new moon festival", "session", false));

    @Test
    void emptyQueryOffersTheActions() {
        List<Entry> out = CommandPalette.filter(ALL, "  ", 10);
        assertEquals(3, out.size());
        for (Entry e : out) assertTrue(e.command());
        assertEquals(2, CommandPalette.filter(ALL, "", 2).size(), "the limit applies");
    }

    @Test
    void everyWordMustMatchAndLabelStartsComeFirst() {
        List<Entry> out = CommandPalette.filter(ALL, "card", 10);
        assertEquals("Cardinal Voss", out.get(0).label(), "starts with the word");
        assertEquals("New card", out.get(1).label(), "contains it");
        assertEquals(2, out.size());
        List<Entry> parts = CommandPalette.filter(ALL, "gob amb", 10);
        assertEquals(1, parts.size(), "parts of words are enough");
        assertEquals("Goblin Ambush", parts.get(0).label());
        assertTrue(CommandPalette.filter(ALL, "goblin dragon", 10).isEmpty(), "every word has to match");
        List<Entry> hit = CommandPalette.filter(ALL, "goblin ambush", 10);
        assertEquals("Goblin Ambush", hit.get(0).label());
    }

    @Test
    void detailsCountButRankLast() {
        List<Entry> out = CommandPalette.filter(ALL, "fight", 10);
        assertEquals("New encounter", out.get(0).label());
        List<Entry> person = CommandPalette.filter(ALL, "person", 10);
        assertEquals("Quick NPC", person.get(0).label());
    }

    @Test
    void actionsBeatItemsOnATie() {
        List<Entry> out = CommandPalette.filter(ALL, "new", 10);
        assertEquals("New card", out.get(0).label());
        assertEquals("New encounter", out.get(1).label());
        assertEquals("The new moon festival", out.get(2).label(), "only contains it, so after the label starts");
    }
}
