// Create: Modular Assembly - extra models drawn by the Assembly Packager's renderer and visual.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.client;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import io.github.iscram12.modularassembly.ModularAssembly;
import net.minecraft.resources.ResourceLocation;

/** Partial models; Flywheel loads them with the other models, so they must exist before the first resource load. */
public final class MAPartialModels {
    /** The rose-quartz lens in the hatch's iris, dark. */
    public static final PartialModel LENS = block("lens");
    /** The lens while the station is running. */
    public static final PartialModel LENS_LIT = block("lens_lit");

    private MAPartialModels() {
    }

    private static PartialModel block(String path) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath(ModularAssembly.MOD_ID,
            "block/assembly_packager/" + path));
    }

    /** Loads the class, so the partial models are known before models load. */
    public static void init() {
    }
}
