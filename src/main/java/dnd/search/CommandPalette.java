package dnd.search;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The matching behind the command palette (Ctrl+P): type a few letters of what you want, whether that is an item of your
 * campaign or something to do ("new encounter", "settings"), and the best matches come first. No UI code.
 */
public final class CommandPalette {
    private CommandPalette() { }

    /** One thing the palette can offer. {@code command} is true for an action and false for an item of the campaign. */
    public record Entry(String id, String label, String detail, boolean command) { }

    /**
     * The entries that match every word of the query (in the label or the detail), best first: a label that starts with the
     * first word, then one that contains it, then a match only in the detail; actions before items on a tie. An empty query
     * gives the actions alone.
     */
    public static List<Entry> filter(List<Entry> all, String query, int limit) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Entry> out = new ArrayList<>();
        if (q.isEmpty()) {
            for (Entry e : all) if (e.command()) out.add(e);
            return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
        }
        String[] words = q.split("\s+");
        record Scored(Entry entry, int score) { }
        List<Scored> scored = new ArrayList<>();
        for (Entry e : all) {
            String label = e.label().toLowerCase(Locale.ROOT);
            String both = label + " " + (e.detail() == null ? "" : e.detail().toLowerCase(Locale.ROOT));
            boolean ok = true;
            for (String w : words) if (!both.contains(w)) ok = false;
            if (!ok) continue;
            int score = label.startsWith(words[0]) ? 0 : label.contains(words[0]) ? 1 : 2;
            scored.add(new Scored(e, score));
        }
        scored.sort(Comparator.<Scored>comparingInt(Scored::score)
                .thenComparing(s -> !s.entry().command())
                .thenComparing(s -> s.entry().label().toLowerCase(Locale.ROOT)));
        for (Scored s : scored) {
            if (out.size() >= limit) break;
            out.add(s.entry());
        }
        return out;
    }
}
