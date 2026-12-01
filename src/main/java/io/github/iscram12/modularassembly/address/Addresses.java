// Create: Modular Assembly - the automatic address scheme and the Address Book resolver.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.address;

import io.github.iscram12.modularassembly.book.BookTable;
import io.github.iscram12.modularassembly.config.MAConfig;
import io.github.iscram12.modularassembly.naming.StepKey;
import io.github.iscram12.modularassembly.naming.Tokens;
import org.jetbrains.annotations.Nullable;

public final class Addresses {
    /**
     * {@code <step>/<ingredient>}, {@code output/<item>} and {@code scrap/<item>}, each after the configured prefix
     * (empty by default). Step addresses are shortened to fit Create's 25-character address fields, because a
     * station's Frogport has to hold them exactly. Output and scrap addresses stay whole and readable: packages carry
     * any length, and the Frogports that collect them use wildcards such as {@code output/*}.
     */
    public static final AddressResolver AUTOMATIC = new AddressResolver() {
        @Override
        public String stepAddress(StepKey key) {
            return Tokens.fit(Tokens.join(prefix(), key.step(), key.ingredient()));
        }

        @Override
        public String outputAddress(String itemWord) {
            return Tokens.join(prefix(), MAConfig.OUTPUT_PATTERN.get().replace("{item}", itemWord));
        }

        @Override
        public String scrapAddress(String itemWord) {
            return Tokens.join(prefix(), MAConfig.SCRAP_PATTERN.get().replace("{item}", itemWord));
        }
    };

    private Addresses() {
    }

    /** The automatic addresses, for code that has no packager (the commands). */
    public static AddressResolver current() {
        return AUTOMATIC;
    }

    /** The addresses a packager linked to this book uses; the automatic ones without a book. */
    public static AddressResolver forBook(@Nullable BookTable table) {
        return table == null ? AUTOMATIC : new BookResolver(table);
    }

    /**
     * An Address Book's version of the automatic scheme: a renamed step keeps its new name, every other address gets
     * the book's prefix and suffix. Step addresses are fitted into 25 characters again afterwards.
     */
    private record BookResolver(BookTable table) implements AddressResolver {
        @Override
        public String stepAddress(StepKey key) {
            return fromAutomatic(AUTOMATIC.stepAddress(key));
        }

        @Override
        public String fromAutomatic(String automaticStepAddress) {
            String renamed = table.renames().get(automaticStepAddress);
            if (renamed != null && !renamed.isBlank()) {
                return Tokens.fit(renamed);
            }
            return Tokens.fit(table.prefix() + automaticStepAddress + table.suffix());
        }

        @Override
        public String outputAddress(String itemWord) {
            return table.prefix() + AUTOMATIC.outputAddress(itemWord) + table.suffix();
        }

        @Override
        public String scrapAddress(String itemWord) {
            return table.prefix() + AUTOMATIC.scrapAddress(itemWord) + table.suffix();
        }
    }

    private static String prefix() {
        String raw = MAConfig.ADDRESS_PREFIX.get().strip();
        StringBuilder out = new StringBuilder();
        for (String part : raw.split("/")) {
            if (!part.isBlank()) {
                if (!out.isEmpty()) {
                    out.append('/');
                }
                out.append(Tokens.sanitize(part));
            }
        }
        return out.toString();
    }
}
