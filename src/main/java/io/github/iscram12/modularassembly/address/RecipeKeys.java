// Create: Modular Assembly - keys for one step of one recipe.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.address;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * A per-recipe key names one step of one sequenced assembly recipe: the recipe id, {@code #}, and the step's position in
 * the recipe's sequence counted from 1 ({@code create:sequenced_assembly/precision_mechanism#1}). An Address Book can
 * give such a step its own address, and a station can serve it. Automatic step addresses never contain {@code #}.
 */
public final class RecipeKeys {
    private RecipeKeys() {
    }

    /** The key for a step, given its position in the sequence counted from 0. */
    public static String key(ResourceLocation recipe, int index) {
        return recipe + "#" + (index + 1);
    }

    public static boolean isKey(String text) {
        return text != null && text.indexOf('#') > 0;
    }

    /** A key split into recipe and step position (from 0), if it is one. */
    public static Optional<Parsed> parse(String key) {
        if (!isKey(key)) {
            return Optional.empty();
        }
        int hash = key.lastIndexOf('#');
        ResourceLocation recipe = ResourceLocation.tryParse(key.substring(0, hash));
        try {
            int index = Integer.parseInt(key.substring(hash + 1)) - 1;
            return recipe != null && index >= 0 ? Optional.of(new Parsed(recipe, index)) : Optional.empty();
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    public record Parsed(ResourceLocation recipe, int index) {
    }
}
