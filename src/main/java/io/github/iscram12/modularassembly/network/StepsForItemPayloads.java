// Create: Modular Assembly - asks the server which station steps an item stands for (JEI drops on the screen).
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.network;

import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.client.ClientHooks;
import io.github.iscram12.modularassembly.station.StationAssignment;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * An item dropped from JEI on a station's screen picks the step it is used in, like clicking the packager with it.
 * Clients get recipes without their tags, so only the server can tell which steps an item fits and how they are named;
 * the screen asks, and the server answers with the automatic addresses, in the order a click would cycle through them.
 */
public final class StepsForItemPayloads {
    private static final int MAX_STEPS = 64;

    private StepsForItemPayloads() {
    }

    public record Request(ItemStack item) implements CustomPacketPayload {
        public static final Type<Request> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ModularAssembly.MOD_ID, "steps_for_item"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, Request::item, Request::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Reply(ItemStack item, List<String> addresses) implements CustomPacketPayload {
        public static final Type<Reply> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ModularAssembly.MOD_ID, "steps_for_item_reply"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Reply> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, Reply::item,
            ByteBufCodecs.stringUtf8(128).apply(ByteBufCodecs.list(MAX_STEPS)), Reply::addresses,
            Reply::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    static void handleRequest(Request payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || payload.item().isEmpty()) {
                return;
            }
            List<String> addresses = StationAssignment.candidates(player.level().getRecipeManager(), payload.item());
            PacketDistributor.sendToPlayer(player, new Reply(payload.item().copyWithCount(1),
                addresses.stream().limit(MAX_STEPS).toList()));
        });
    }

    static void handleReply(Reply payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientHooks.stepsForItem(payload.item(), payload.addresses()));
    }
}
