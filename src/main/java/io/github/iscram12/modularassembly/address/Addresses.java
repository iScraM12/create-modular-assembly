// Create: Modular Assembly - the automatic address scheme and the Address Book resolver.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.address;

import io.github.iscram12.modularassembly.book.AddressText;
import io.github.iscram12.modularassembly.book.BookTable;
import io.github.iscram12.modularassembly.config.MAConfig;
import io.github.iscram12.modularassembly.naming.StepKey;
import io.github.iscram12.modularassembly.naming.Tokens;
import java.util.Map;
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
     * An Address Book's version of the automatic scheme. A step that belongs to one of the book's lines goes to the
     * line's name, for recipes that use at least two of the line's steps. A step renamed on its own keeps its new name; otherwise a
     * renamed step word ({@code deploy -> dep}) changes every step of that type, and the book's prefix and suffix go
     * around it. Step addresses are fitted into 25 characters again afterwards. Output and scrap follow the book's
     * patterns (or the server's) and also get the prefix and suffix; so does the book's default address.
     */
    private record BookResolver(BookTable table) implements AddressResolver {
        @Override
        public String stepAddress(StepKey key) {
            return fromAutomatic(AUTOMATIC.stepAddress(key));
        }

        @Override
        public String stepAddress(StepKey key, @org.jetbrains.annotations.Nullable net.minecraft.resources.ResourceLocation recipe,
                                  int index) {
            if (recipe != null) {
                String own = table.recipeRenames().get(RecipeKeys.key(recipe, index));
                if (own != null && !own.isBlank()) {
                    return Tokens.fit(own);
                }
            }
            String automatic = AUTOMATIC.stepAddress(key);
            BookTable.Line line = table.lineFor(automatic);
            if (line != null && recipe != null && usesTwoSteps(line, recipe)) {
                return Tokens.fit(line.name());
            }
            return fromAutomatic(automatic);
        }

        /**
         * Whether the recipe uses at least two of the line's steps: only then does the line take its steps for that
         * recipe. A recipe that needs just one of them (a press step, say) goes to that step's own station.
         */
        private static boolean usesTwoSteps(BookTable.Line line, net.minecraft.resources.ResourceLocation recipe) {
            int used = 0;
            for (java.util.List<String> choices : io.github.iscram12.modularassembly.naming.StepNameTable
                .automaticSteps(recipe)) {
                if (choices.stream().anyMatch(line.steps()::contains) && ++used >= 2) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public String fromAutomatic(String automaticStepAddress) {
            if (RecipeKeys.isKey(automaticStepAddress)) {
                // A station serving one recipe's step: the book's address for it, else the key as it is.
                String own = table.recipeRenames().get(automaticStepAddress);
                return own != null && !own.isBlank() ? Tokens.fit(own) : automaticStepAddress;
            }
            // Lines are not applied here: whether a line takes a step depends on the recipe (stepAddress with a recipe).
            String renamed = table.renames().get(automaticStepAddress);
            if (renamed != null && !renamed.isBlank()) {
                return Tokens.fit(renamed);
            }
            return Tokens.fit(table.prefix() + renameWord(automaticStepAddress) + table.suffix());
        }

        /** Swaps the step word at the start of an automatic address (after the server's prefix) for the book's. */
        private String renameWord(String automatic) {
            String serverPrefix = prefix();
            String head = !serverPrefix.isEmpty() && automatic.startsWith(serverPrefix + "/") ? serverPrefix + "/" : "";
            String rest = automatic.substring(head.length());
            for (Map.Entry<String, String> word : table.words().entrySet()) {
                if (rest.equals(word.getKey()) || rest.startsWith(word.getKey() + "/")) {
                    return head + word.getValue() + rest.substring(word.getKey().length());
                }
            }
            return automatic;
        }

        @Override
        public String outputAddress(String itemWord) {
            String own = table.output().isEmpty() ? AUTOMATIC.outputAddress(itemWord)
                : table.output().replace(AddressText.ITEM, itemWord);
            return table.prefix() + own + table.suffix();
        }

        @Override
        public String scrapAddress(String itemWord) {
            String own = table.scrap().isEmpty() ? AUTOMATIC.scrapAddress(itemWord)
                : table.scrap().replace(AddressText.ITEM, itemWord);
            return table.prefix() + own + table.suffix();
        }

        @Override
        public String unknownAddress() {
            return table.unknown().isEmpty() ? "" : table.prefix() + table.unknown() + table.suffix();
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
