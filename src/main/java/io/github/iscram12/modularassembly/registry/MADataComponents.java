// Create: Modular Assembly - item data components.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.registry;

import io.github.iscram12.modularassembly.ModularAssembly;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class MADataComponents {
    private static final DeferredRegister.DataComponents COMPONENTS =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ModularAssembly.MOD_ID);

    /** The id of an Address Book; its table lives in the world's saved data under this id. */
    public static final Supplier<DataComponentType<UUID>> BOOK_ID = COMPONENTS.registerComponentType("book_id",
        builder -> builder.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC));

    private MADataComponents() {
    }

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
    }
}
