// Create: Modular Assembly - the screen's choice, sent from the client to the server.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.network;

import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlockEntity;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Sets an Assembly Packager's role: a station for {@code station}, or a start station for {@code startRecipe}.
 */
public record ConfigurePackagerPayload(BlockPos pos, String station, Optional<ResourceLocation> startRecipe)
    implements CustomPacketPayload {

    public static final Type<ConfigurePackagerPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(ModularAssembly.MOD_ID, "configure_packager"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ConfigurePackagerPayload> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, ConfigurePackagerPayload::pos,
        ByteBufCodecs.stringUtf8(128), ConfigurePackagerPayload::station,
        ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), ConfigurePackagerPayload::startRecipe,
        ConfigurePackagerPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, STREAM_CODEC, ConfigurePackagerPayload::handle);
    }

    private static void handle(ConfigurePackagerPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            Level level = player.level();
            BlockPos pos = payload.pos();
            if (!level.isLoaded(pos) || player.distanceToSqr(Vec3.atCenterOf(pos)) > 64) {
                return;
            }
            if (!(level.getBlockEntity(pos) instanceof AssemblyPackagerBlockEntity be)) {
                return;
            }
            ResourceLocation start = payload.startRecipe()
                .filter(id -> level.getRecipeManager().byKey(id)
                    .map(holder -> holder.value() instanceof SequencedAssemblyRecipe)
                    .orElse(false))
                .orElse(null);
            be.configure(payload.station(), start);
        });
    }
}
