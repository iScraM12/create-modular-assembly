// Create: Modular Assembly - the contents of one Address Book.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.book;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What an Address Book says: its name, a prefix and suffix for every address (the simple mode), and renames of single
 * step addresses, keyed by the automatic address ({@code deploy/cogwheel -> gears}).
 */
public record BookTable(String name, String prefix, String suffix, Map<String, String> renames) {
    public static final int MAX_NAME = 32;
    public static final int MAX_AFFIX = 24;
    /** Create's address fields hold 25 characters. */
    public static final int MAX_ADDRESS = 25;
    public static final String DEFAULT_NAME = "Address Book";

    public static final Codec<BookTable> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.STRING.optionalFieldOf("name", DEFAULT_NAME).forGetter(BookTable::name),
        Codec.STRING.optionalFieldOf("prefix", "").forGetter(BookTable::prefix),
        Codec.STRING.optionalFieldOf("suffix", "").forGetter(BookTable::suffix),
        Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("renames", Map.of()).forGetter(BookTable::renames)
    ).apply(instance, BookTable::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, BookTable> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.stringUtf8(MAX_NAME * 4), BookTable::name,
        ByteBufCodecs.stringUtf8(MAX_AFFIX * 4), BookTable::prefix,
        ByteBufCodecs.stringUtf8(MAX_AFFIX * 4), BookTable::suffix,
        ByteBufCodecs.map(HashMap::new, ByteBufCodecs.stringUtf8(256), ByteBufCodecs.stringUtf8(MAX_ADDRESS * 4), 1024),
        BookTable::renames,
        BookTable::new);

    public BookTable {
        renames = Map.copyOf(renames);
    }

    public static BookTable named(String name) {
        return new BookTable(name, "", "", Map.of());
    }

    /** The same table with player text cleaned: trimmed, no wildcard characters, within Create's limits. */
    public BookTable cleaned() {
        String cleanName = clean(name, MAX_NAME);
        return new BookTable(cleanName.isEmpty() ? DEFAULT_NAME : cleanName, clean(prefix, MAX_AFFIX),
            clean(suffix, MAX_AFFIX), AddressText.cleanRenames(renames, MAX_ADDRESS));
    }

    /** See {@link AddressText#clean(String, int)}. */
    public static String clean(String text, int max) {
        return AddressText.clean(text, max);
    }
}
