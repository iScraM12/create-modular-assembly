// Create: Modular Assembly - block entity types.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.registry;

import static io.github.iscram12.modularassembly.ModularAssembly.REGISTRATE;

import com.simibubi.create.content.logistics.packager.PackagerRenderer;
import com.simibubi.create.content.logistics.packager.PackagerVisual;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlockEntity;

public final class MABlockEntityTypes {
    /** Rendered with Create's own Packager renderer and Flywheel visual. */
    public static final BlockEntityEntry<AssemblyPackagerBlockEntity> ASSEMBLY_PACKAGER = REGISTRATE
        .blockEntity("assembly_packager", AssemblyPackagerBlockEntity::new)
        .visual(() -> PackagerVisual::new, true)
        .validBlocks(MABlocks.ASSEMBLY_PACKAGER)
        .renderer(() -> PackagerRenderer::new)
        .register();

    private MABlockEntityTypes() {
    }

    /** Loads the class, so the entries are queued before the registry events fire. */
    public static void init() {
    }
}
