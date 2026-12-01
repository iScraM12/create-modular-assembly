// Create: Modular Assembly - the contents of one Address Book.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.book;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Map;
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
 */
public record BookTable(String name, String prefix, String suffix, Map<String, String> renames,
                        Map<String, String> words, String output, String scrap, String unknown) {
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

    public static final Codec<BookTable> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.STRING.optionalFieldOf("name", DEFAULT_NAME).forGetter(BookTable::name),
        Codec.STRING.optionalFieldOf("prefix", "").forGetter(BookTable::prefix),
        Codec.STRING.optionalFieldOf("suffix", "").forGetter(BookTable::suffix),
        Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("renames", Map.of()).forGetter(BookTable::renames),
        Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("words", Map.of()).forGetter(BookTable::words),
        Codec.STRING.optionalFieldOf("output", "").forGetter(BookTable::output),
        Codec.STRING.optionalFieldOf("scrap", "").forGetter(BookTable::scrap),
        Codec.STRING.optionalFieldOf("unknown", "").forGetter(BookTable::unknown)
    ).apply(instance, BookTable::new));

    /** Sent as NBT, which also caps the size of what a client can send. */
    public static final StreamCodec<ByteBuf, BookTable> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public BookTable {
        renames = Map.copyOf(renames);
        words = Map.copyOf(words);
    }

    public static BookTable named(String name) {
        return new BookTable(name, "", "", Map.of(), Map.of(), "", "", "");
    }

    public BookTable withName(String newName) {
        return new BookTable(newName, prefix, suffix, renames, words, output, scrap, unknown);
    }

    public BookTable withPrefix(String newPrefix) {
        return new BookTable(name, newPrefix, suffix, renames, words, output, scrap, unknown);
    }

    public BookTable withSuffix(String newSuffix) {
        return new BookTable(name, prefix, newSuffix, renames, words, output, scrap, unknown);
    }

    public BookTable withRenames(Map<String, String> newRenames) {
        return new BookTable(name, prefix, suffix, newRenames, words, output, scrap, unknown);
    }

    public BookTable withWords(Map<String, String> newWords) {
        return new BookTable(name, prefix, suffix, renames, newWords, output, scrap, unknown);
    }

    public BookTable withOutput(String newOutput) {
        return new BookTable(name, prefix, suffix, renames, words, newOutput, scrap, unknown);
    }

    public BookTable withScrap(String newScrap) {
        return new BookTable(name, prefix, suffix, renames, words, output, newScrap, unknown);
    }

    public BookTable withUnknown(String newUnknown) {
        return new BookTable(name, prefix, suffix, renames, words, output, scrap, newUnknown);
    }

    /** The same table with player text cleaned: trimmed, no wildcard characters, within Create's limits. */
    public BookTable cleaned() {
        String cleanName = clean(name, MAX_NAME);
        return new BookTable(cleanName.isEmpty() ? DEFAULT_NAME : cleanName, clean(prefix, MAX_AFFIX),
            clean(suffix, MAX_AFFIX), AddressText.cleanRenames(renames, MAX_ADDRESS, MAX_RENAMES),
            AddressText.cleanRenames(words, MAX_WORD, MAX_WORDS), AddressText.cleanPattern(output, MAX_PATTERN),
            AddressText.cleanPattern(scrap, MAX_PATTERN), clean(unknown, MAX_ADDRESS));
    }

    /** See {@link AddressText#clean(String, int)}. */
    public static String clean(String text, int max) {
        return AddressText.clean(text, max);
    }
}
