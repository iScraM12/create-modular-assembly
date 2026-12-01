// Create: Modular Assembly - blocks.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.registry;

import static io.github.iscram12.modularassembly.ModularAssembly.REGISTRATE;

import com.simibubi.create.foundation.data.SharedProperties;
import com.tterrag.registrate.util.entry.BlockEntry;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlock;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * Blocks. Models, blockstates, loot tables and tags are hand-written resources, not datagen; Registrate only registers.
 */
public final class MABlocks {
    /** Built like Create's Packager (same properties, models and renderer). */
    public static final BlockEntry<AssemblyPackagerBlock> ASSEMBLY_PACKAGER = REGISTRATE
        .block("assembly_packager", AssemblyPackagerBlock::new)
        .initialProperties(SharedProperties::softMetal)
        .properties(p -> p.noOcclusion()
            .isRedstoneConductor(($1, $2, $3) -> false)
            .mapColor(MapColor.TERRACOTTA_BLUE)
            .sound(SoundType.NETHERITE_BLOCK))
        .addLayer(() -> RenderType::cutoutMipped)
        .item()
        .build()
        .register();

    private MABlocks() {
    }

    /** Loads the class, so the entries are queued before the registry events fire. */
    public static void init() {
    }
}
