// Create: Modular Assembly - cleans address text typed by players (pure Java, unit tested).
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.book;

import java.util.LinkedHashMap;
import java.util.Map;

public final class AddressText {
    private AddressText() {
    }

    /**
     * Removes the characters Create reads as address wildcards ({@code * ? [ ] { } , \}) and control characters, so a
     * name always means exactly itself, and cuts the text to {@code max} characters.
     */
    public static String clean(String text, int max) {
        StringBuilder out = new StringBuilder();
        for (char c : text.strip().toCharArray()) {
            if (c >= 32 && "*?[]{},\\".indexOf(c) < 0) {
                out.append(c);
            }
        }
        String result = out.toString().strip();
        return result.length() > max ? result.substring(0, max) : result;
    }

    /** Renames with clean targets; empty targets and empty keys are dropped. */
    public static Map<String, String> cleanRenames(Map<String, String> renames, int max) {
        return cleanRenames(renames, max, Integer.MAX_VALUE);
    }

    /** As {@link #cleanRenames(Map, int)}, keeping at most {@code maxEntries} of them. */
    public static Map<String, String> cleanRenames(Map<String, String> renames, int max, int maxEntries) {
        Map<String, String> clean = new LinkedHashMap<>();
        renames.forEach((from, to) -> {
            String target = clean(to, max);
            if (!from.isBlank() && !target.isEmpty() && clean.size() < maxEntries) {
                clean.put(from.strip(), target);
            }
        });
        return clean;
    }

    /** An output or scrap pattern: cleaned like an address, but {@code {item}} stays, standing for the item. */
    public static String cleanPattern(String text, int max) {
        String marker = "\uE000"; // a private-use character, which clean() keeps
        String cleaned = clean(text.replace(ITEM, marker), Integer.MAX_VALUE).replace(marker, ITEM);
        return cleaned.length() > max ? cleaned.substring(0, max) : cleaned;
    }

    /** What stands for the item in an output or scrap pattern. */
    public static final String ITEM = "{item}";
}
