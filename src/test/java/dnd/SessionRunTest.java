package dnd;

import dnd.model.Session;
import dnd.storage.Json;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SessionRunTest {
    @Test
    void clocksTickWithinTheirLimits() {
        Session.Clock c = new Session.Clock("Ritual", 6);
        c.tick(2);
        assertEquals(2, c.filled);
        c.tick(-5);
        assertEquals(0, c.filled);
        c.tick(99);
        assertEquals(6, c.filled);
        assertTrue(c.full());
        assertEquals(2, new Session.Clock("tiny", 1).segments, "at least two segments");
        assertEquals(12, new Session.Clock("big", 40).segments, "at most twelve");
    }

    @Test
    void prepClocksAndNotesSurviveSavingAndCopying() throws Exception {
        Session s = new Session();
        s.name = "Session 4";
        s.prep = Session.defaultPrep();
        s.prep.get(1).done = true;
        s.clocks.add(new Session.Clock("Siege", 8));
        s.clocks.get(0).filled = 3;
        s.tableNotes = "They freed the prisoner.";
        String json = Json.write(s);
        Session back = Json.read(json, Session.class);
        assertEquals(8, back.prep.size());
        assertTrue(back.prep.get(1).done);
        assertFalse(back.prep.get(0).done);
        assertEquals("Siege", back.clocks.get(0).name);
        assertEquals(3, back.clocks.get(0).filled);
        assertEquals("They freed the prisoner.", back.tableNotes);
        Session copy = s.copy();
        copy.clocks.get(0).filled = 7;
        copy.prep.get(0).done = true;
        assertEquals(3, s.clocks.get(0).filled, "a copy does not share its clocks");
        assertFalse(s.prep.get(0).done);
    }

    @Test
    void sessionsSavedBeforeStillLoad() throws Exception {
        Session old = Json.read("{\"id\":\"x\",\"name\":\"Old\",\"number\":2,\"summary\":\"hi\"}", Session.class);
        assertEquals("Old", old.name);
        assertTrue(old.prep.isEmpty());
        assertTrue(old.clocks.isEmpty());
        assertEquals("", old.tableNotes);
    }
}
