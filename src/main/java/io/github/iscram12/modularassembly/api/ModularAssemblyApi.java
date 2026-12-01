// Create: Modular Assembly - the entry point for other mods.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.api;

import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import io.github.iscram12.modularassembly.address.Addresses;
import io.github.iscram12.modularassembly.naming.StepKey;
import io.github.iscram12.modularassembly.naming.StepNamer;
import io.github.iscram12.modularassembly.naming.StepNamers;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * What other mods can use. A step gets its address from, first match wins: a {@link StepNamer} registered here, a
 * datapack step type ({@code data/<namespace>/modular_assembly/step_types/*.json}), or the automatic name read from
 * Create's {@code IAssemblyRecipe}. An Address Book linked to a packager then renames the result, and
 * {@link AssemblyRouteEvent} has the last word before a package leaves.
 */
public final class ModularAssemblyApi {
    private ModularAssemblyApi() {
    }

    /**
     * Names the steps of one recipe type, for example when the useful detail is a setting rather than an ingredient.
     * Call it during mod construction or common setup. Returning {@code null} from the namer falls back to the
     * datapack definition or the automatic name.
     */
    public static void registerStepNamer(RecipeType<?> type, StepNamer namer) {
        StepNamers.register(type, namer);
    }

    /** The name of a step before any Address Book: its step word and ingredient word. */
    public static StepKey stepKey(SequencedRecipe<?> step) {
        return StepNamers.name(step);
    }

    /** The automatic address of a step, as a packager without an Address Book uses it. */
    public static String automaticAddress(SequencedRecipe<?> step) {
        return Addresses.AUTOMATIC.stepAddress(StepNamers.name(step));
    }
}
