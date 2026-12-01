// Create: Modular Assembly - mod entry point.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly;

import com.mojang.logging.LogUtils;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;

@Mod(ModularAssembly.MOD_ID)
public final class ModularAssembly {
    public static final String MOD_ID = "create_modular_assembly";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ModularAssembly(IEventBus modEventBus, ModContainer modContainer) {
        NeoForge.EVENT_BUS.addListener(ModularAssembly::onServerStarted);
        LOGGER.info("Create: Modular Assembly loaded");
    }

    // M0 smoke check: proves the mod can see Create's recipes. Replaced by the step reader in M1.
    private static void onServerStarted(ServerStartedEvent event) {
        RecipeType<SequencedAssemblyRecipe> type = AllRecipeTypes.SEQUENCED_ASSEMBLY.getType();
        int count = event.getServer().getRecipeManager().getAllRecipesFor(type).size();
        LOGGER.info("Create: Modular Assembly sees {} sequenced assembly recipes", count);
    }
}
