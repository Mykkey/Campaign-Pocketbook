package dnd.rules;

import dnd.model.Attack;
import dnd.model.Card;
import dnd.model.Feature;

/**
 * Makes a believable stat block from just a challenge rating and a role, using the Dungeon Master's Guide table of
 * what a creature of each rating typically has. Meant as a quick start (a name, a CR, a role: done) that the DM then
 * adjusts; the rating is checked against {@link ChallengeRating#of}.
 */
public final class MonsterBuilder {
    private MonsterBuilder() { }

    /** How the creature fights. */
    public enum Role {
        BRUTE("Brute", "Tough, hits hard, close up"),
        SKIRMISHER("Skirmisher", "Quick, two attacks, hard to hit"),
        ARTILLERY("Artillery", "Fragile, strikes from a distance"),
        LEADER("Leader", "Balanced, rallies its allies");

        public final String label, summary;

        Role(String label, String summary) {
            this.label = label;
            this.summary = summary;
        }

        @Override
        public String toString() {
            return label + "  -  " + summary;
        }
    }

    private static final int[] DIE_SIDES = {4, 6, 8, 10, 12};

    /** A new creature card of this rating. {@code cr} is written as on a card ("1/4", "5"); an unknown one gives CR 1. */
    public static Card create(String name, String cr, Role role, String creatureType) {
        int[] t = ChallengeRating.typical(cr);
        if (t == null) {
            cr = "1";
            t = ChallengeRating.typical(cr);
        }
        double hpFactor, dprFactor;
        int acShift, attacks;
        String attackName, damageType, reach;
        switch (role) {
            case BRUTE -> { hpFactor = 0.9; dprFactor = 0.8; acShift = -1; attacks = 1; attackName = "Slam"; damageType = "bludgeoning"; reach = "5 ft."; }
            case SKIRMISHER -> { hpFactor = 0.5; dprFactor = 0.85; acShift = 1; attacks = 2; attackName = "Strike"; damageType = "slashing"; reach = "5 ft."; }
            case ARTILLERY -> { hpFactor = 0.3; dprFactor = 0.85; acShift = -1; attacks = 1; attackName = "Ranged attack"; damageType = "piercing"; reach = "80/320 ft."; }
            default -> { hpFactor = 0.6; dprFactor = 0.8; acShift = 0; attacks = 1; attackName = "Weapon attack"; damageType = "slashing"; reach = "5 ft."; }
        }
        if (attacks > 1 && t[5] < 8) attacks = 1; // too little damage to share out between two attacks
        // build it, check the rating the app's own calculator gives, and nudge hit points and damage until it agrees
        int want = ChallengeRating.indexOf(cr);
        double mh = 1, md = 1;
        Card best = null;
        int bestOff = Integer.MAX_VALUE;
        for (int round = 0; round < 30; round++) {
            Card c = assemble(name, cr, role, creatureType, t, hpFactor * mh, dprFactor * md, acShift, attacks, attackName, damageType, reach);
            ChallengeRating.Result r = ChallengeRating.of(c);
            int got = ChallengeRating.indexOf(r.suggested());
            int di = ChallengeRating.indexOf(r.defensive()), oi = ChallengeRating.indexOf(r.offensive());
            if (Math.abs(got - want) < bestOff) {
                bestOff = Math.abs(got - want);
                best = c;
            }
            if (got == want) return c;
            boolean moved = false;
            if (di < want) { mh *= 1.12; moved = true; } else if (di > want) { mh *= 0.9; moved = true; }
            if (oi < want) { md *= 1.12; moved = true; } else if (oi > want) { md *= 0.9; moved = true; }
            if (!moved) break;
        }
        return best;
    }

    private static Card assemble(String name, String cr, Role role, String creatureType, int[] t, double hpFactor, double dprFactor, int acShift,
                                 int attacks, String attackName, String damageType, String reach) {
        int prof = t[0], ac = t[1], hpLow = t[2], hpHigh = t[3], atk = t[4], dpr = t[5];
        Card c = new Card();
        c.kind = Card.Kind.MONSTER;
        c.name = name == null || name.isBlank() ? "New creature" : name.trim();
        c.creatureType = creatureType == null || creatureType.isBlank() ? "humanoid" : creatureType.trim();
        c.alignment = "unaligned";
        int index = ChallengeRating.indexOf(cr);
        c.size = index >= 24 ? "Gargantuan" : index >= 15 ? "Huge" : index >= 7 ? "Large" : index <= 2 ? "Small" : "Medium";
        c.proficiency = prof;
        c.ac = Math.max(8, ac + acShift);
        c.hpMax = Math.max(1, (int) Math.round(hpLow + (hpHigh - hpLow) * hpFactor));
        c.speed = role == Role.SKIRMISHER ? "40 ft." : "30 ft.";

        // the main ability is whichever gives the attack bonus
        int mod = Math.max(0, atk - prof);
        int score = Math.min(30, 10 + 2 * mod);
        boolean dexterous = role == Role.SKIRMISHER || role == Role.ARTILLERY;
        if (dexterous) c.dex = score; else c.str = score;
        c.con = Math.min(30, 10 + Math.max(0, hpHigh / 40) * 2 / 2);

        double perAttack = Math.max(1, dpr * dprFactor / attacks);
        c.attacks.add(new Attack(attackName, atk, dice(perAttack, mod), damageType, reach, ""));
        if (attacks > 1) c.actions.add(new Feature("Multiattack", "The creature makes " + (attacks == 2 ? "two" : String.valueOf(attacks)) + " attacks."));
        if (role == Role.LEADER) c.traits.add(new Feature("Rally", "Allies within 30 feet that can hear this creature have advantage on saving throws against being frightened."));
        if (role == Role.SKIRMISHER) c.traits.add(new Feature("Nimble escape", "As a bonus action, the creature can take the Disengage or Hide action."));
        c.challenge = cr;
        c.xp = EncounterMath.xpForChallenge(cr);
        return c;
    }

    /** Dice and a bonus that average about {@code target}: "2d6+3". */
    static String dice(double target, int bonus) {
        double dicePart = Math.max(1, target - bonus);
        int bestSides = 6, bestCount = 1;
        double bestErr = Double.MAX_VALUE;
        for (int sides : DIE_SIDES) {
            double avg = (sides + 1) / 2.0;
            int count = (int) Math.max(1, Math.round(dicePart / avg));
            if (count > 12) continue;
            double err = Math.abs(count * avg + bonus - target) + (count > 4 ? 0.3 * (count - 4) : 0);
            if (err < bestErr - 1e-9 || (Math.abs(err - bestErr) < 1e-9 && sides > bestSides)) {
                bestErr = err;
                bestSides = sides;
                bestCount = count;
            }
        }
        if (bestErr == Double.MAX_VALUE) {
            bestCount = (int) Math.round(dicePart / 6.5);
            bestSides = 12;
        }
        return bestCount + "d" + bestSides + (bonus > 0 ? "+" + bonus : "");
    }
}
