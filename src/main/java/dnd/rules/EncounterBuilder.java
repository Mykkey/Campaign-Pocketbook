package dnd.rules;

import dnd.rules.EncounterMath.Difficulty;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Builds and adjusts encounters so the DM starts from something balanced instead of adding creatures one at a time and
 * checking the difficulty. Pure logic on plain records (no cards, no UI) so it can be tested; the same 5e Dungeon
 * Master's Guide maths as {@link EncounterMath} decides what "Hard" means. A given seed always gives the same answer,
 * so "Reroll" is simply a new seed.
 */
public final class EncounterBuilder {
    private EncounterBuilder() { }

    /** A creature that can be put in an encounter. {@code key} says where it comes from (a card id or a library id). */
    public record Creature(String key, String name, String challenge, int xp, String type) { }

    /** One line of an encounter: this many of that creature. A locked line is never changed by building or adjusting. */
    public record Line(Creature creature, int count, boolean locked) {
        public Line withCount(int n) {
            return new Line(creature, n, locked);
        }

        public Line withLocked(boolean l) {
            return new Line(creature, count, l);
        }
    }

    /** The shape of the fight. */
    public enum Style {
        MIXED("A mix of creatures"), BOSS_MINIONS("A leader and minions"), PACK("A pack of the same"), SINGLE("One big creature");

        public final String label;

        Style(String label) {
            this.label = label;
        }
    }

    /** No line may have more than this many creatures. */
    public static final int MAX_COUNT = 20;

    // ================================================================ maths

    /** Number of creatures in the encounter. */
    public static int monsters(List<Line> lines) {
        int n = 0;
        for (Line l : lines) n += Math.max(0, l.count());
        return n;
    }

    /** The XP the DMG compares with the party's thresholds: total XP times the multiplier for how many there are. */
    public static int adjusted(List<Line> lines, int partySize) {
        int total = 0;
        for (Line l : lines) total += Math.max(0, l.count()) * l.creature().xp();
        return EncounterMath.adjustedXp(total, monsters(lines), partySize);
    }

    public static Difficulty difficulty(List<Line> lines, int partySize, int partyLevel) {
        if (monsters(lines) == 0) return Difficulty.TRIVIAL;
        return EncounterMath.difficulty(adjusted(lines, partySize), partyLevel, partySize);
    }

    /** The adjusted XP range [low, high) that counts as the given difficulty for this party. */
    public static int[] band(Difficulty d, int partySize, int partyLevel) {
        int[] t = EncounterMath.thresholds(partyLevel, partySize);
        return switch (d) {
            case TRIVIAL -> new int[]{1, t[0]};
            case EASY -> new int[]{t[0], t[1]};
            case MEDIUM -> new int[]{t[1], t[2]};
            case HARD -> new int[]{t[2], t[3]};
            case DEADLY -> new int[]{t[3], (int) Math.round(t[3] * 1.5)};
        };
    }

    // ================================================================ building

    /** True if the creature fits the theme: the theme is empty, or part of its name or type ("undead", "goblin"). */
    public static boolean matchesTheme(Creature c, String theme) {
        if (theme == null || theme.isBlank()) return true;
        String t = theme.trim().toLowerCase(Locale.ROOT);
        return c.name().toLowerCase(Locale.ROOT).contains(t) || (c.type() != null && c.type().toLowerCase(Locale.ROOT).contains(t));
    }

    /**
     * An encounter for this party at (about) the target difficulty. Locked lines are kept as they are and count towards
     * the total. If nothing fits exactly (a very small pool) the closest attempt is returned; check
     * {@link #difficulty} on the result.
     */
    public static List<Line> build(List<Creature> pool, int partySize, int partyLevel, Difficulty target, String theme, Style style,
                                   List<Line> locked, long seed) {
        Random rnd = new Random(seed);
        int[] band = band(target, partySize, partyLevel);
        int lo = band[0], hi = band[1];
        List<Line> keep = new ArrayList<>(locked);
        List<Creature> cands = new ArrayList<>();
        for (Creature c : pool) {
            if (c.xp() > 0 && c.xp() < hi && matchesTheme(c, theme) && !used(keep, c)) cands.add(c);
        }
        if (cands.isEmpty()) return keep;
        cands.sort(Comparator.comparingInt(Creature::xp).thenComparing(Creature::name));

        List<Line> best = keep;
        long bestDist = Long.MAX_VALUE;
        for (int attempt = 0; attempt < 800; attempt++) {
            List<Line> lines = new ArrayList<>(keep);
            int firstNew = lines.size();
            // which new lines may grow
            List<Integer> grow = new ArrayList<>();
            switch (style) {
                case SINGLE -> {
                    lines.add(new Line(cands.get(rnd.nextInt(cands.size())), 1, false));
                }
                case PACK -> {
                    lines.add(new Line(cands.get(rnd.nextInt(cands.size())), 1, false));
                    grow.add(firstNew);
                }
                case BOSS_MINIONS -> {
                    Creature boss = cands.get(rnd.nextInt(cands.size()));
                    List<Creature> small = new ArrayList<>();
                    for (Creature c : cands) if (c.xp() * 2 <= boss.xp() && !c.key().equals(boss.key())) small.add(c);
                    if (small.isEmpty()) continue;
                    lines.add(new Line(boss, 1, false));
                    lines.add(new Line(small.get(rnd.nextInt(small.size())), 1, false));
                    grow.add(firstNew + 1);
                }
                default -> {
                    int kinds = 2 + rnd.nextInt(2);
                    List<Creature> chosen = new ArrayList<>();
                    for (int i = 0; i < kinds * 3 && chosen.size() < kinds; i++) {
                        Creature c = cands.get(rnd.nextInt(cands.size()));
                        if (!chosen.contains(c)) chosen.add(c);
                    }
                    for (Creature c : chosen) {
                        grow.add(lines.size());
                        lines.add(new Line(c, 1, false));
                    }
                }
            }
            for (int step = 0; step < 60; step++) {
                int adj = adjusted(lines, partySize);
                if (adj >= lo && adj < hi) return lines;
                long dist = adj < lo ? lo - adj : (long) adj - hi + 1;
                if (dist < bestDist) {
                    bestDist = dist;
                    best = new ArrayList<>(lines);
                }
                if (adj >= hi || grow.isEmpty()) break;
                int i = grow.get(rnd.nextInt(grow.size()));
                Line l = lines.get(i);
                if (l.count() >= MAX_COUNT) break;
                lines.set(i, l.withCount(l.count() + 1));
            }
        }
        return best;
    }

    private static boolean used(List<Line> lines, Creature c) {
        for (Line l : lines) if (l.creature().key().equals(c.key())) return true;
        return false;
    }

    // ================================================================ adjusting

    /**
     * Changes the counts, in the smallest steps, until the encounter is at the target difficulty (or as near as the
     * unlocked lines allow). Works up or down. Lines with a count of zero are removed.
     */
    public static List<Line> adjustTo(List<Line> lines, int partySize, int partyLevel, Difficulty target) {
        List<Line> cur = new ArrayList<>(lines);
        for (int guard = 0; guard < 400; guard++) {
            Difficulty d = difficulty(cur, partySize, partyLevel);
            if (d == target) break;
            boolean up = d.ordinal() < target.ordinal();
            int here = adjusted(cur, partySize);
            int bestIdx = -1;
            long bestStep = Long.MAX_VALUE;
            for (int i = 0; i < cur.size(); i++) {
                Line l = cur.get(i);
                if (l.locked()) continue;
                if (up && l.count() >= MAX_COUNT) continue;
                if (!up && l.count() <= 0) continue;
                if (!up && monsters(cur) <= 1) continue; // never take away the last creature
                List<Line> trial = new ArrayList<>(cur);
                trial.set(i, l.withCount(l.count() + (up ? 1 : -1)));
                long step = Math.abs((long) adjusted(trial, partySize) - here);
                if (step < bestStep) {
                    bestStep = step;
                    bestIdx = i;
                }
            }
            if (bestIdx < 0) break;
            Line l = cur.get(bestIdx);
            cur.set(bestIdx, l.withCount(l.count() + (up ? 1 : -1)));
            if (cur.get(bestIdx).count() == 0) cur.remove(bestIdx);
        }
        return cur;
    }

    /** One step easier (Hard becomes Medium); unchanged if it is already as easy as it gets. */
    public static List<Line> easier(List<Line> lines, int partySize, int partyLevel) {
        Difficulty d = difficulty(lines, partySize, partyLevel);
        if (d.ordinal() == 0) return lines;
        return adjustTo(lines, partySize, partyLevel, Difficulty.values()[d.ordinal() - 1]);
    }

    /** One step harder (Medium becomes Hard); unchanged if it is already Deadly or empty. */
    public static List<Line> harder(List<Line> lines, int partySize, int partyLevel) {
        Difficulty d = difficulty(lines, partySize, partyLevel);
        if (d == Difficulty.DEADLY || monsters(lines) == 0) return lines;
        return adjustTo(lines, partySize, partyLevel, Difficulty.values()[d.ordinal() + 1]);
    }

    /**
     * A plain sentence about what small changes do ("One fewer Ogre makes it Medium. One more Goblin makes it Deadly."),
     * or an empty string when there is nothing useful to say.
     */
    public static String hint(List<Line> lines, int partySize, int partyLevel) {
        if (monsters(lines) == 0) return "";
        Difficulty now = difficulty(lines, partySize, partyLevel);
        String fewer = "", more = "";
        for (int i = 0; i < lines.size() && fewer.isEmpty(); i++) {
            Line l = lines.get(i);
            if (l.count() <= 0 || monsters(lines) <= 1) continue;
            List<Line> t = new ArrayList<>(lines);
            t.set(i, l.withCount(l.count() - 1));
            Difficulty d = difficulty(t, partySize, partyLevel);
            if (d != now) fewer = "One fewer " + l.creature().name() + " makes it " + d.label + ".";
        }
        for (int i = 0; i < lines.size() && more.isEmpty(); i++) {
            Line l = lines.get(i);
            if (l.count() >= MAX_COUNT) continue;
            List<Line> t = new ArrayList<>(lines);
            t.set(i, l.withCount(l.count() + 1));
            Difficulty d = difficulty(t, partySize, partyLevel);
            if (d != now) more = "One more " + l.creature().name() + " makes it " + d.label + ".";
        }
        return (fewer + " " + more).trim();
    }

    // ================================================================ swapping

    /** Creatures that could replace this line's creature: similar XP, not already in the encounter, same theme first. */
    public static List<Creature> swapCandidates(List<Creature> pool, List<Line> lines, Line line, String theme) {
        int xp = Math.max(1, line.creature().xp());
        List<Creature> out = new ArrayList<>();
        for (Creature c : pool) {
            if (c.xp() <= 0 || used(lines, c)) continue;
            if (c.xp() * 2 < xp || c.xp() > xp * 2) continue;
            out.add(c);
        }
        String type = line.creature().type();
        out.sort(Comparator
                .comparing((Creature c) -> !matchesTheme(c, theme) ? 2 : (type != null && type.equalsIgnoreCase(c.type()) ? 0 : 1))
                .thenComparingInt(c -> Math.abs(c.xp() - xp))
                .thenComparing(Creature::name));
        return out;
    }
}
