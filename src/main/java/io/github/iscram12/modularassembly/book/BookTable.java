// Create: Modular Assembly - the contents of one Address Book.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.book;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jetbrains.annotations.Nullable;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What an Address Book says. Every address it makes gets its prefix and suffix (the simple mode).
 *
 * @param name    the book's name, shown in tooltips and on goggles
 * @param prefix  put in front of every address
 * @param suffix  put after every address
 * @param renames single step addresses renamed, keyed by the automatic address ({@code deploy/cogwheel -> gears});
 *                these win over everything else
 * @param words   step words renamed for every step of that type ({@code deploy -> dep} makes {@code dep/cogwheel})
 * @param output  the finished items' address, {@code {item}} standing for the item ({@code storage/{item}}); empty
 *                for the server's pattern
 * @param scrap   the same for scrap
 * @param unknown where items go that are not part of any assembly the station knows; empty to leave them and block
 *                the station
 * @param lines   assembly lines: each takes the packages of several steps (all sent to the line's name) to one entry
 *                packager, which puts them on a belt; they win over renames
 * @param recipeRenames addresses for single steps of single recipes, keyed by {@code recipe#step}
 *                ({@link io.github.iscram12.modularassembly.address.RecipeKeys}); they win over lines and renames
 */
public record BookTable(String name, String prefix, String suffix, Map<String, String> renames,
                        Map<String, String> words, String output, String scrap, String unknown, List<Line> lines,
                        Map<String, String> recipeRenames) {
    public static final int MAX_NAME = 32;
    public static final int MAX_AFFIX = 24;
    /** Create's address fields hold 25 characters. */
    public static final int MAX_ADDRESS = 25;
    /** Output and scrap patterns; the addresses they make are collected with wildcards, so they may be longer. */
    public static final int MAX_PATTERN = 40;
    public static final int MAX_WORD = 16;
    public static final int MAX_RENAMES = 512;
    public static final int MAX_WORDS = 64;
    public static final String DEFAULT_NAME = "Address Book";
    public static final int MAX_LINES = 16;
    public static final int MAX_LINE_STEPS = 64;

    /**
     * One assembly line.
     *
     * @param id    stays the same when the line is renamed; packagers paired to the line keep it
     * @param name  the address all of the line's steps are sent to, and the entry's Frogport address
     * @param steps the automatic addresses of the steps the line does
     */
    public record Line(int id, String name, List<String> steps) {
        public static final Codec<Line> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(Line::id),
            Codec.STRING.fieldOf("name").forGetter(Line::name),
            Codec.STRING.listOf().optionalFieldOf("steps", List.of()).forGetter(Line::steps)
        ).apply(instance, Line::new));

        public Line {
            steps = List.copyOf(steps);
        }

        public Line withName(String newName) {
            return new Line(id, newName, steps);
        }

        public Line withSteps(List<String> newSteps) {
            return new Line(id, name, newSteps);
        }
    }

    public static final Codec<BookTable> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.STRING.optionalFieldOf("name", DEFAULT_NAME).forGetter(BookTable::name),
        Codec.STRING.optionalFieldOf("prefix", "").forGetter(BookTable::prefix),
        Codec.STRING.optionalFieldOf("suffix", "").forGetter(BookTable::suffix),
        Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("renames", Map.of()).forGetter(BookTable::renames),
        Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("words", Map.of()).forGetter(BookTable::words),
        Codec.STRING.optionalFieldOf("output", "").forGetter(BookTable::output),
        Codec.STRING.optionalFieldOf("scrap", "").forGetter(BookTable::scrap),
        Codec.STRING.optionalFieldOf("unknown", "").forGetter(BookTable::unknown),
        Line.CODEC.listOf().optionalFieldOf("lines", List.of()).forGetter(BookTable::lines),
        Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("recipe_renames", Map.of())
            .forGetter(BookTable::recipeRenames)
    ).apply(instance, BookTable::new));

    /** Sent as NBT, which also caps the size of what a client can send. */
    public static final StreamCodec<ByteBuf, BookTable> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public BookTable {
        renames = Map.copyOf(renames);
        words = Map.copyOf(words);
        lines = List.copyOf(lines);
        recipeRenames = Map.copyOf(recipeRenames);
    }

    public static BookTable named(String name) {
        return new BookTable(name, "", "", Map.of(), Map.of(), "", "", "", List.of(), Map.of());
    }

    /** The line with this id, or null. */
    @Nullable
    public Line line(int id) {
        for (Line line : lines) {
            if (line.id() == id) {
                return line;
            }
        }
        return null;
    }

    /** The line with this name, or null. */
    @Nullable
    public Line lineNamed(String lineName) {
        for (Line line : lines) {
            if (line.name().equals(lineName)) {
                return line;
            }
        }
        return null;
    }

    /** The line that does this step, given its automatic address, or null. */
    @Nullable
    public Line lineFor(String automaticStepAddress) {
        for (Line line : lines) {
            if (line.steps().contains(automaticStepAddress)) {
                return line;
            }
        }
        return null;
    }

    /** A free id for a new line. */
    public int nextLineId() {
        int id = 1;
        for (Line line : lines) {
            id = Math.max(id, line.id() + 1);
        }
        return id;
    }

    public BookTable withRecipeRenames(Map<String, String> newRecipeRenames) {
        return new BookTable(name, prefix, suffix, renames, words, output, scrap, unknown, lines, newRecipeRenames);
    }

    /** Per-recipe addresses with a valid key and a non-empty address, at most {@value #MAX_RENAMES}. */
    private static Map<String, String> cleanRecipeRenames(Map<String, String> recipeRenames) {
        Map<String, String> cleaned = new java.util.TreeMap<>();
        for (Map.Entry<String, String> entry : recipeRenames.entrySet()) {
            String address = clean(entry.getValue(), MAX_ADDRESS);
            if (io.github.iscram12.modularassembly.address.RecipeKeys.parse(entry.getKey()).isPresent()
                && !address.isEmpty() && cleaned.size() < MAX_RENAMES) {
                cleaned.put(entry.getKey(), address);
            }
        }
        return cleaned;
    }

    public BookTable withLines(List<Line> newLines) {
        return new BookTable(name, prefix, suffix, renames, words, output, scrap, unknown, newLines, recipeRenames);
    }

    /** The same table with this line replaced (by id), or added. */
    public BookTable withLine(Line line) {
        List<Line> updated = new ArrayList<>();
        boolean found = false;
        for (Line existing : lines) {
            if (existing.id() == line.id()) {
                updated.add(line);
                found = true;
            } else {
                updated.add(existing);
            }
        }
        if (!found) {
            updated.add(line);
        }
        return withLines(updated);
    }

    public BookTable withName(String newName) {
        return new BookTable(newName, prefix, suffix, renames, words, output, scrap, unknown, lines, recipeRenames);
    }

    public BookTable withPrefix(String newPrefix) {
        return new BookTable(name, newPrefix, suffix, renames, words, output, scrap, unknown, lines, recipeRenames);
    }

    public BookTable withSuffix(String newSuffix) {
        return new BookTable(name, prefix, newSuffix, renames, words, output, scrap, unknown, lines, recipeRenames);
    }

    public BookTable withRenames(Map<String, String> newRenames) {
        return new BookTable(name, prefix, suffix, newRenames, words, output, scrap, unknown, lines, recipeRenames);
    }

    public BookTable withWords(Map<String, String> newWords) {
        return new BookTable(name, prefix, suffix, renames, newWords, output, scrap, unknown, lines, recipeRenames);
    }

    public BookTable withOutput(String newOutput) {
        return new BookTable(name, prefix, suffix, renames, words, newOutput, scrap, unknown, lines, recipeRenames);
    }

    public BookTable withScrap(String newScrap) {
        return new BookTable(name, prefix, suffix, renames, words, output, newScrap, unknown, lines, recipeRenames);
    }

    public BookTable withUnknown(String newUnknown) {
        return new BookTable(name, prefix, suffix, renames, words, output, scrap, newUnknown, lines, recipeRenames);
    }

    /** The same table with player text cleaned: trimmed, no wildcard characters, within Create's limits. */
    public BookTable cleaned() {
        String cleanName = clean(name, MAX_NAME);
        return new BookTable(cleanName.isEmpty() ? DEFAULT_NAME : cleanName, clean(prefix, MAX_AFFIX),
            clean(suffix, MAX_AFFIX), AddressText.cleanRenames(renames, MAX_ADDRESS, MAX_RENAMES),
            AddressText.cleanRenames(words, MAX_WORD, MAX_WORDS), AddressText.cleanPattern(output, MAX_PATTERN),
            AddressText.cleanPattern(scrap, MAX_PATTERN), clean(unknown, MAX_ADDRESS), cleanLines(lines),
            cleanRecipeRenames(recipeRenames));
    }

    /**
     * Lines with a name, at most {@value #MAX_LINES}, with unique ids and names; a step belongs to the first line that
     * lists it.
     */
    private static List<Line> cleanLines(List<Line> lines) {
        List<Line> cleaned = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        Set<String> names = new HashSet<>();
        Set<String> taken = new HashSet<>();
        for (Line line : lines) {
            String lineName = clean(line.name(), MAX_ADDRESS);
            if (lineName.isEmpty() || line.id() <= 0 || !ids.add(line.id()) || !names.add(lineName)) {
                continue;
            }
            Set<String> steps = new LinkedHashSet<>();
            for (String step : line.steps()) {
                String cleanStep = clean(step, 64);
                if (!cleanStep.isEmpty() && steps.size() < MAX_LINE_STEPS && taken.add(cleanStep)) {
                    steps.add(cleanStep);
                }
            }
            cleaned.add(new Line(line.id(), lineName, List.copyOf(steps)));
            if (cleaned.size() >= MAX_LINES) {
                break;
            }
        }
        return cleaned;
    }

    /** See {@link AddressText#clean(String, int)}. */
    public static String clean(String text, int max) {
        return AddressText.clean(text, max);
    }
}
