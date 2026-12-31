package dnd;

import dnd.model.Card;
import dnd.model.Encounter;
import dnd.model.Session;
import dnd.model.TreeNode;
import dnd.storage.ProjectStore;
import dnd.storage.SampleCampaign;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SampleCampaignTest {
    @Test
    void theSampleCampaignSavesAndReopens(@TempDir Path tmp) throws Exception {
        ProjectStore s = ProjectStore.create(tmp, "Sample");
        SampleCampaign.fill(s);
        s.flush();
        ProjectStore again = ProjectStore.open(tmp, "Sample");
        TreeNode folder = null;
        for (TreeNode n : again.project.root.children) if (n.folder && n.name.equals("Start here")) folder = n;
        assertNotNull(folder);
        int cards = 0, encounters = 0, sessions = 0, quests = 0, boards = 0;
        for (TreeNode n : folder.children) {
            if (n.isCard()) cards++;
            else if (n.isEncounter()) encounters++;
            else if (n.isSession()) sessions++;
            else if (n.isQuest()) quests++;
            else if (!n.folder) boards++;
        }
        assertEquals(5, cards);
        assertEquals(1, encounters);
        assertEquals(1, sessions);
        assertEquals(1, quests);
        assertEquals(1, boards);
        for (TreeNode n : folder.children) {
            if (n.isEncounter()) {
                Encounter e = again.encounter(n.id);
                assertEquals(2, e.entries.size());
                for (Encounter.Entry en : e.entries) assertNotNull(again.card(en.cardId), "the encounter points at real cards");
            }
            if (n.isSession()) {
                Session se = again.session(n.id);
                assertEquals(8, se.prep.size());
                assertEquals(1, se.clocks.size());
                assertTrue(again.itemExists(se.related.get(0)));
            }
        }
        Card brute = null;
        for (TreeNode n : folder.children) if (n.isCard() && n.name.equals("Bog Brute")) brute = again.card(n.id);
        assertNotNull(brute);
        assertEquals("2", brute.challenge);
    }
}
