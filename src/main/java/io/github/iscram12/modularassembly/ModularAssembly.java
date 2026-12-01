// Create: Modular Assembly - mod entry point.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly;

import com.mojang.logging.LogUtils;
import io.github.iscram12.modularassembly.command.ModularAssemblyCommand;
import io.github.iscram12.modularassembly.config.MAConfig;
import io.github.iscram12.modularassembly.step.StepReader;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;

@Mod(ModularAssembly.MOD_ID)
public final class ModularAssembly {
    public static final String MOD_ID = "create_modular_assembly";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ModularAssembly(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, MAConfig.SPEC);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> ModularAssemblyCommand.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(ModularAssembly::onServerStarted);
        LOGGER.info("Create: Modular Assembly loaded");
    }

    private static void onServerStarted(ServerStartedEvent event) {
        int count = StepReader.all(event.getServer().getRecipeManager()).size();
        LOGGER.info("Create: Modular Assembly sees {} sequenced assembly recipes", count);
    }
}
