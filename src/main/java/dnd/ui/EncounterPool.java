package dnd.ui;

import dnd.library.CommonEnemies;
import dnd.model.Card;
import dnd.model.Combatant.Side;
import dnd.model.Encounter;
import dnd.rules.EncounterBuilder.Creature;
import dnd.rules.EncounterBuilder.Line;
import dnd.rules.EncounterMath;
import dnd.storage.ProjectStore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Connects the encounter builder (plain records) with a project: what creatures it can pick from, and how an encounter's
 * enemies are read as builder lines and written back.
 */
final class EncounterPool {
    private EncounterPool() { }

    static String keyOf(Encounter.Entry en) {
        return en.libraryId != null ? "lib:" + en.libraryId : "card:" + en.cardId;
    }

    /** The creature behind an entry: a project card, or a common enemy from the shared library. */
    static Card cardOf(ProjectStore store, Encounter.Entry en) {
        if (en.libraryId != null) return CommonEnemies.shared().get(en.libraryId);
        return en.cardId == null ? null : store.card(en.cardId);
    }

    static Creature creatureOf(String key, Card c) {
        return new Creature(key, c.name, c.challenge, EncounterMath.xpOf(c.xp, c.challenge), c.creatureType);
    }

    /** Everything an encounter could be built from: this project's creature and NPC cards and the common enemies. */
    static List<Creature> pool(ProjectStore store, boolean mine, boolean common) {
        List<Creature> out = new ArrayList<>();
        if (mine) {
            for (String id : store.allCardIds()) {
                Card c = store.card(id);
                if (c != null && c.kind != Card.Kind.PLAYER && c.kind != Card.Kind.DEITY) out.add(creatureOf("card:" + id, c));
            }
        }
        if (common) for (Card c : CommonEnemies.shared().list()) out.add(creatureOf("lib:" + c.id, c));
        return out;
    }

    /** The enemies of an encounter as builder lines (allies, players and deleted creatures are not included). */
    static List<Line> enemyLines(ProjectStore store, Encounter enc) {
        List<Line> out = new ArrayList<>();
        for (Encounter.Entry en : enc.entries) {
            Card c = cardOf(store, en);
            if (c == null || en.side != Side.ENEMY) continue;
            out.add(new Line(creatureOf(keyOf(en), c), Math.max(0, en.count), en.locked));
        }
        return out;
    }

    /** Makes the enemies of the encounter the given lines (keeping each creature's own settings such as Group). */
    static void applyLines(ProjectStore store, Encounter enc, List<Line> lines) {
        Map<String, Line> wanted = new LinkedHashMap<>();
        for (Line l : lines) wanted.put(l.creature().key(), l);
        List<Encounter.Entry> out = new ArrayList<>();
        for (Encounter.Entry en : enc.entries) {
            Card c = cardOf(store, en);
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
    }
}
