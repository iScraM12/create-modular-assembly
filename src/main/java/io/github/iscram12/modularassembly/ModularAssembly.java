// Create: Modular Assembly - mod entry point.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly;

import com.mojang.logging.LogUtils;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.foundation.data.CreateRegistrate;
import io.github.iscram12.modularassembly.command.ModularAssemblyCommand;
import io.github.iscram12.modularassembly.config.MAConfig;
import io.github.iscram12.modularassembly.naming.StepTypes;
import io.github.iscram12.modularassembly.network.BookPayloads;
import io.github.iscram12.modularassembly.registry.MADataComponents;
import io.github.iscram12.modularassembly.registry.MAItems;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import io.github.iscram12.modularassembly.registry.MABlockEntityTypes;
import io.github.iscram12.modularassembly.registry.MABlocks;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlockEntity;
import io.github.iscram12.modularassembly.step.StepReader;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;

@Mod(ModularAssembly.MOD_ID)
public final class ModularAssembly {
    public static final String MOD_ID = "create_modular_assembly";
    public static final Logger LOGGER = LogUtils.getLogger();

    /** Items go into Create's own creative tab, next to the Packager. */
    public static final CreateRegistrate REGISTRATE = CreateRegistrate.create(MOD_ID)
        .defaultCreativeTab(ResourceKey.create(Registries.CREATIVE_MODE_TAB, ResourceLocation.fromNamespaceAndPath("create", "base")));

    public ModularAssembly(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, MAConfig.SPEC);

        // The event bus must be known before any entry is built. Registrate parks client listeners (Flywheel
        // visuals, renderers, render layers) that arrive without a bus, and only hands parked listeners to the
        // first mod in the game that sets its bus; Create always comes first, so ours would be lost (0.4.0: no
        // hatch and no tray on the Assembly Packager).
        REGISTRATE.registerEventListeners(modEventBus);
        MABlocks.init();
        MABlockEntityTypes.init();
        MAItems.init();
        MADataComponents.register(modEventBus);
        modEventBus.addListener(AssemblyPackagerBlockEntity::registerCapabilities);
        modEventBus.addListener(BookPayloads::register);

        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> ModularAssemblyCommand.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(ModularAssembly::onServerStarted);
        NeoForge.EVENT_BUS.addListener(ModularAssembly::onBlockPlaced);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(new StepTypes.Loader()));
        NeoForge.EVENT_BUS.addListener(BookPayloads::onDatapackSync);
        LOGGER.info("Create: Modular Assembly loaded");
    }

    private static void onServerStarted(ServerStartedEvent event) {
        int count = StepReader.all(event.getServer().getRecipeManager()).size();
        LOGGER.info("Create: Modular Assembly sees {} sequenced assembly recipes", count);
    }

    /** A Frogport placed on an Assembly Packager takes the station's address. */
    private static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide()) {
            return;
        }
        if (!AllBlocks.PACKAGE_FROGPORT.has(event.getPlacedBlock())) {
            return;
        }
        if (level.getBlockEntity(event.getPos().below()) instanceof AssemblyPackagerBlockEntity station) {
            station.syncFrogport();
        }
    }
}
