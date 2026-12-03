// Create: Modular Assembly - network messages for Address Books and datapack step types.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.network;

import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.book.AddressBooks;
import io.github.iscram12.modularassembly.book.BookTable;
import io.github.iscram12.modularassembly.client.ClientHooks;
import io.github.iscram12.modularassembly.naming.StepNameTable;
import io.github.iscram12.modularassembly.naming.StepTypes;
import io.github.iscram12.modularassembly.registry.MADataComponents;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

public final class BookPayloads {
    private BookPayloads() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ModularAssembly.MOD_ID, name));
    }

    /** Server to client: book tables, all of them (at login) or the ones that changed. */
    public record SyncBooks(Map<UUID, BookTable> tables, boolean replaceAll) implements CustomPacketPayload {
        public static final Type<SyncBooks> TYPE = payloadType("sync_books");
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncBooks> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, UUIDUtil.STREAM_CODEC, BookTable.STREAM_CODEC), SyncBooks::tables,
            ByteBufCodecs.BOOL, SyncBooks::replaceAll,
            SyncBooks::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to client: open the editor of this book. */
    public record OpenEditor(UUID id, BookTable table) implements CustomPacketPayload {
        public static final Type<OpenEditor> TYPE = payloadType("open_book");
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenEditor> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, OpenEditor::id,
            BookTable.STREAM_CODEC, OpenEditor::table,
            OpenEditor::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: the edited table of a book the player holds. */
    public record UpdateBook(UUID id, BookTable table) implements CustomPacketPayload {
        public static final Type<UpdateBook> TYPE = payloadType("update_book");
        public static final StreamCodec<RegistryFriendlyByteBuf, UpdateBook> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, UpdateBook::id,
            BookTable.STREAM_CODEC, UpdateBook::table,
            UpdateBook::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client to server: arm the book in hand to pair one of its lines (the Lines page's Pair button). */
    public record ArmBook(UUID id, int lineId) implements CustomPacketPayload {
        public static final Type<ArmBook> TYPE = payloadType("arm_book");
        public static final StreamCodec<RegistryFriendlyByteBuf, ArmBook> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, ArmBook::id,
            net.minecraft.network.codec.ByteBufCodecs.VAR_INT, ArmBook::lineId,
            ArmBook::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to client: the datapack step types, so screens name steps like the server. */
    /** The server's step names ({@link StepNameTable}), so client screens show the addresses stations really use. */
    public record SyncStepNames(Map<ResourceLocation, List<List<StepNameTable.Entry>>> table)
        implements CustomPacketPayload {
        public static final Type<SyncStepNames> TYPE = payloadType("sync_step_names");
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncStepNames> STREAM_CODEC = StreamCodec.composite(
            StepNameTable.STREAM_CODEC, SyncStepNames::table, SyncStepNames::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SyncStepTypes(List<StepTypes.Definition> definitions) implements CustomPacketPayload {
        public static final Type<SyncStepTypes> TYPE = payloadType("sync_step_types");
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncStepTypes> STREAM_CODEC = StreamCodec.composite(
            StepTypes.Definition.STREAM_CODEC.apply(ByteBufCodecs.list(512)), SyncStepTypes::definitions,
            SyncStepTypes::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(ConfigurePackagerPayload.TYPE, ConfigurePackagerPayload.STREAM_CODEC,
            ConfigurePackagerPayload::handle);
        registrar.playToClient(SyncBooks.TYPE, SyncBooks.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> AddressBooks.setClientTables(payload.tables(), payload.replaceAll())));
        registrar.playToClient(OpenEditor.TYPE, OpenEditor.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> ClientHooks.openBookEditor(payload.id(), payload.table())));
        registrar.playToClient(SyncStepTypes.TYPE, SyncStepTypes.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> {
            Map<ResourceLocation, StepTypes.Definition> definitions = new HashMap<>();
            payload.definitions().forEach(definition -> definitions.put(definition.recipeType(), definition));
            StepTypes.set(definitions);
        }));
        registrar.playToClient(SyncStepNames.TYPE, SyncStepNames.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> StepNameTable.setClient(payload.table())));
        registrar.playToServer(UpdateBook.TYPE, UpdateBook.STREAM_CODEC, BookPayloads::handleUpdate);
        registrar.playToServer(ArmBook.TYPE, ArmBook.STREAM_CODEC, BookPayloads::handleArm);
        registrar.playToServer(StepsForItemPayloads.Request.TYPE, StepsForItemPayloads.Request.STREAM_CODEC,
            StepsForItemPayloads::handleRequest);
        registrar.playToClient(StepsForItemPayloads.Reply.TYPE, StepsForItemPayloads.Reply.STREAM_CODEC,
            StepsForItemPayloads::handleReply);
    }

    private static void handleUpdate(UpdateBook payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !holdsBook(player, payload.id())) {
                return;
            }
            BookTable table = payload.table().cleaned();
            AddressBooks.get(player.server).put(payload.id(), table);
            broadcast(player.server, payload.id(), table);
        });
    }

    private static void handleArm(ArmBook payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack stack = player.getItemInHand(hand);
                if (payload.id().equals(stack.get(MADataComponents.BOOK_ID.get()))) {
                    io.github.iscram12.modularassembly.book.LinePairing.arm(player, stack, payload.lineId(),
                        AddressBooks.get(player.server).table(payload.id()));
                    return;
                }
            }
        });
    }

    private static boolean holdsBook(ServerPlayer player, UUID id) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (id.equals(stack.get(MADataComponents.BOOK_ID.get()))) {
                return true;
            }
        }
        return false;
    }

    /** Tells every player about a changed book. */
    public static void broadcast(MinecraftServer server, UUID id, BookTable table) {
        PacketDistributor.sendToAllPlayers(new SyncBooks(Map.of(id, table), false));
    }

    public static void openEditor(ServerPlayer player, UUID id, @Nullable BookTable table) {
        PacketDistributor.sendToPlayer(player, new OpenEditor(id, table != null ? table : BookTable.named(BookTable.DEFAULT_NAME)));
    }

    /** At login and after /reload: the step types, the step names and all books. */
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        MinecraftServer server = event.getPlayerList().getServer();
        SyncStepTypes stepTypes = new SyncStepTypes(new ArrayList<>(StepTypes.all().values()));
        Map<ResourceLocation, List<List<StepNameTable.Entry>>> names = StepNameTable.build(server.getRecipeManager());
        StepNameTable.setServer(names);
        SyncStepNames stepNames = new SyncStepNames(names);
        SyncBooks books = new SyncBooks(AddressBooks.get(server).tables(), true);
        event.getRelevantPlayers().forEach(player -> {
            PacketDistributor.sendToPlayer(player, stepTypes);
            PacketDistributor.sendToPlayer(player, stepNames);
            PacketDistributor.sendToPlayer(player, books);
        });
    }
}
