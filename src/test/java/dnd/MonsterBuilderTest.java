package dnd;

import dnd.model.Card;
import dnd.rules.ChallengeRating;
import dnd.rules.EncounterMath;
import dnd.rules.MonsterBuilder;
import dnd.rules.MonsterBuilder.Role;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MonsterBuilderTest {
    private static final String[] CRS = {"0", "1/8", "1/4", "1/2", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "12", "14", "16", "18", "20"};

    @Test
    void theRatingComesBackAsAskedForEveryRole() {
        StringBuilder bad = new StringBuilder();
        for (String cr : CRS) {
            for (Role r : Role.values()) {
                Card c = MonsterBuilder.create("Test", cr, r, "beast");
                int want = ChallengeRating.indexOf(cr), got = ChallengeRating.indexOf(ChallengeRating.of(c).suggested());
                if (Math.abs(want - got) > 1) bad.append(cr).append('/').append(r).append("=").append(ChallengeRating.of(c).suggested()).append(' ');
                assertEquals(cr, c.challenge);
                assertEquals(EncounterMath.xpForChallenge(cr), c.xp);
            }
        }
        assertEquals("", bad.toString(), "more than one step away from the rating asked for");
    }

    @Test
    void closeToExactForTheMiddleRatings() {
        int exact = 0, total = 0;
        for (String cr : CRS) for (Role r : Role.values()) {
            Card c = MonsterBuilder.create("T", cr, r, "beast");
            total++;
            if (ChallengeRating.of(c).suggested().equals(cr)) exact++;
        }
        assertTrue(exact * 10 >= total * 7, exact + " of " + total + " exact");
    }

    @Test
    void thereIsAnAttackAndSensibleBasics() {
        Card c = MonsterBuilder.create("  Marsh Brute ", "3", Role.BRUTE, "");
        assertEquals("Marsh Brute", c.name);
        assertEquals(Card.Kind.MONSTER, c.kind);
        assertEquals("humanoid", c.creatureType);
        assertEquals(1, c.attacks.size());
        assertTrue(c.attacks.get(0).averageDamage() > 0);
        assertTrue(c.hpMax > 0 && c.ac >= 10);
        Card skirm = MonsterBuilder.create("Fast", "2", Role.SKIRMISHER, "fey");
        assertEquals("Multiattack", skirm.actions.get(0).name);
        assertEquals("1", MonsterBuilder.create("x", "nonsense", Role.LEADER, "").challenge);
    }

    @Test
    void typicalFiguresComeFromTheTable() {
        int[] t = ChallengeRating.typical("1/4");
        assertEquals(2, t[0]);
        assertEquals(13, t[1]);
        assertEquals(36, t[2]);
        assertEquals(49, t[3]);
        assertNull(ChallengeRating.typical("99"));
    }

    @Test
    void aQuickTemplateIdMakesTheCard() {
        Card c = dnd.rules.CardTemplates.create(dnd.rules.CardTemplates.quick("2", Role.SKIRMISHER, "fey"), "Pixie");
        assertEquals("Pixie", c.name);
        assertEquals("2", c.challenge);
        assertEquals("fey", c.creatureType);
        assertFalse(c.actions.isEmpty());
        Card bad = dnd.rules.CardTemplates.create("quick:5|NONSENSE|", "X");
        assertEquals("5", bad.challenge, "an unknown role falls back");
    }
}
