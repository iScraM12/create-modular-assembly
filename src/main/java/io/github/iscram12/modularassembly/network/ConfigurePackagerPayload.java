// Create: Modular Assembly - the screen's choice, sent from the client to the server.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.network;

import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.naming.StepNamers;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlockEntity;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Sets an Assembly Packager's role: a station for {@code station}, or a start station for {@code startRecipe} that
 * sends {@code batchSize} base items per package ({@code fullBatches}: only full ones). {@code sendNow} is the screen's
 * button that makes a start station waiting for a full batch send what it has once.
 */
public record ConfigurePackagerPayload(BlockPos pos, String station, Optional<ResourceLocation> startRecipe,
                                       List<String> startChoices, int batchSize, boolean fullBatches,
                                       boolean sendNow) implements CustomPacketPayload {

    private static final int MAX_CHOICES = 8;

    public static final Type<ConfigurePackagerPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(ModularAssembly.MOD_ID, "configure_packager"));

    private static final StreamCodec<io.netty.buffer.ByteBuf, List<String>> CHOICES_CODEC =
        ByteBufCodecs.stringUtf8(128).apply(ByteBufCodecs.list(MAX_CHOICES));
    private static final StreamCodec<io.netty.buffer.ByteBuf, Optional<ResourceLocation>> RECIPE_CODEC =
        ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC);

    // Written out by hand: StreamCodec.composite takes at most six fields.
    public static final StreamCodec<RegistryFriendlyByteBuf, ConfigurePackagerPayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> {
            BlockPos.STREAM_CODEC.encode(buf, payload.pos());
            ByteBufCodecs.stringUtf8(128).encode(buf, payload.station());
            RECIPE_CODEC.encode(buf, payload.startRecipe());
            CHOICES_CODEC.encode(buf, payload.startChoices());
            ByteBufCodecs.VAR_INT.encode(buf, payload.batchSize());
            ByteBufCodecs.BOOL.encode(buf, payload.fullBatches());
            ByteBufCodecs.BOOL.encode(buf, payload.sendNow());
        },
        buf -> new ConfigurePackagerPayload(BlockPos.STREAM_CODEC.decode(buf), ByteBufCodecs.stringUtf8(128).decode(buf),
            RECIPE_CODEC.decode(buf), CHOICES_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
            ByteBufCodecs.BOOL.decode(buf), ByteBufCodecs.BOOL.decode(buf)));

    /** Keeps only ingredient words the recipe's steps really offer as choices. */
    private static List<String> validChoices(SequencedAssemblyRecipe recipe, List<String> requested) {
        Set<String> offered = new HashSet<>();
        for (SequencedRecipe<?> step : recipe.getSequence()) {
            List<StepNamers.Choice> choices = StepNamers.choices(step);
            if (choices.size() > 1) {
                choices.forEach(choice -> offered.add(choice.key().ingredient()));
            }
        }
        return requested.stream().filter(offered::contains).distinct().limit(MAX_CHOICES).toList();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ConfigurePackagerPayload payload, IPayloadContext context) {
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
            SequencedAssemblyRecipe recipe = payload.startRecipe()
                .flatMap(id -> level.getRecipeManager().byKey(id))
                .map(holder -> holder.value() instanceof SequencedAssemblyRecipe sequenced ? sequenced : null)
                .orElse(null);
            ResourceLocation start = recipe != null ? payload.startRecipe().get() : null;
            // configure() keeps the batch size between 1 and a package's slots.
            be.configure(payload.station(), start, recipe != null ? validChoices(recipe, payload.startChoices()) : List.of(),
                payload.batchSize(), payload.fullBatches());
            if (payload.sendNow()) {
                be.requestPartialBatch();
            }
        });
    }
}
