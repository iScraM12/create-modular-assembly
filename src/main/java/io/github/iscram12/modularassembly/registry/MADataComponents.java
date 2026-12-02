// Create: Modular Assembly - item data components.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.registry;

import com.mojang.serialization.Codec;
import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.book.LinePairing;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class MADataComponents {
    private static final DeferredRegister.DataComponents COMPONENTS =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ModularAssembly.MOD_ID);

    /** The id of an Address Book; its table lives in the world's saved data under this id. */
    public static final Supplier<DataComponentType<UUID>> BOOK_ID = COMPONENTS.registerComponentType("book_id",
        builder -> builder.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC));

    /**
     * On a package: the ingredient words picked at the start station where a step offers a choice (Track:
     * {@code nuggets_zinc}). Each station passes them on with the item, so every step goes to the chosen station.
     */
    public static final Supplier<DataComponentType<List<String>>> CHOICES = COMPONENTS.registerComponentType("choices",
        builder -> builder.persistent(Codec.STRING.listOf())
            .networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(16))));

    /** On an Address Book armed to pair a line: which line, and the entry packager once it was clicked. */
    public static final Supplier<DataComponentType<LinePairing.Armed>> PAIRING = COMPONENTS.registerComponentType(
        "pairing", builder -> builder.persistent(LinePairing.Armed.CODEC).networkSynchronized(LinePairing.Armed.STREAM_CODEC));

    private MADataComponents() {
    }

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
    }
}
