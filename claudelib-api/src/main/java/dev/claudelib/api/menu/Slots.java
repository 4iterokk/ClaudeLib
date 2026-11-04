package dev.claudelib.api.menu;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Slot list parsing: {@code "10-16,19-25"}, {@code "4"}, or mixed lists.
 *
 * <pre>{@code List<Integer> slots = Slots.parse("10-16,19-25,28-34"); }</pre>
 */
public final class Slots {

    private Slots() {
    }

    /**
     * Parses a comma separated slot spec with ranges.
     *
     * <pre>{@code Slots.parse("0-8, 17"); // [0..8, 17] }</pre>
     *
     * @param spec spec such as {@code "0-8,17"}
     * @return slots in declaration order, without duplicates
     * @throws IllegalArgumentException on malformed input or negative slots
     */
    public static List<Integer> parse(String spec) {
        Set<Integer> out = new LinkedHashSet<>();
        for (String part : spec.split(",")) {
            String p = part.trim();
            if (p.isEmpty()) {
                continue;
            }
            int dash = p.indexOf('-', 1);
            try {
                if (dash > 0) {
                    int from = Integer.parseInt(p.substring(0, dash).trim());
                    int to = Integer.parseInt(p.substring(dash + 1).trim());
                    if (from < 0 || to < from) {
                        throw new IllegalArgumentException("Invalid slot range '" + p + "'");
                    }
                    for (int i = from; i <= to; i++) {
                        out.add(i);
                    }
                } else {
                    int slot = Integer.parseInt(p);
                    if (slot < 0) {
                        throw new IllegalArgumentException("Negative slot '" + p + "'");
                    }
                    out.add(slot);
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid slot '" + p + "', expected a number or a range like 10-16");
            }
        }
        if (out.isEmpty()) {
            throw new IllegalArgumentException("Empty slot list");
        }
        return List.copyOf(out);
    }

    /**
     * Parses several specs (each may itself be a range list) and concatenates them.
     *
     * <pre>{@code Slots.parseAll(List.of("0-9", "17")); }</pre>
     *
     * @param specs specs
     * @return merged slots without duplicates
     */
    public static List<Integer> parseAll(Collection<String> specs) {
        Set<Integer> out = new LinkedHashSet<>();
        for (String spec : specs) {
            out.addAll(parse(spec));
        }
        return List.copyOf(out);
    }
}
