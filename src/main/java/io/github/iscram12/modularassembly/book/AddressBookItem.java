// Create: Modular Assembly - the Address Book item.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.book;

import io.github.iscram12.modularassembly.address.Addresses;
import io.github.iscram12.modularassembly.network.BookPayloads;
import io.github.iscram12.modularassembly.registry.MADataComponents;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlockEntity;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Renames addresses for the packagers linked to it. Right-click opens its list; clicking an Assembly Packager links
 * the packager to the book (the book stays in hand), sneak-clicking unlinks it. Armed by the Lines page to pair a line
 * (it glints), the next clicks pick the line's entry and exit ({@link LinePairing}); sneak-using it cancels. Every book has its own list, so two
 * factories can use different names.
 */
public class AddressBookItem extends Item {
    public AddressBookItem(Properties properties) {
        super(properties);
    }

    /** Gives a fresh book its id and an empty table. Server only. */
    public static UUID ensureId(ServerLevel level, ItemStack stack) {
        UUID id = stack.get(MADataComponents.BOOK_ID.get());
        AddressBooks books = AddressBooks.get(level.getServer());
        if (id == null) {
            id = UUID.randomUUID();
            stack.set(MADataComponents.BOOK_ID.get(), id);
        }
        if (books.table(id) == null) {
            BookTable table = BookTable.named(stack.getHoverName().getString().equals(
                Component.translatable("item.create_modular_assembly.address_book").getString())
                ? BookTable.DEFAULT_NAME : stack.getHoverName().getString()).cleaned();
            books.put(id, table);
            BookPayloads.broadcast(level.getServer(), id, table);
        }
        return id;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && stack.has(MADataComponents.PAIRING.get())) {
            if (!level.isClientSide()) {
                LinePairing.cancel(player, stack);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            UUID id = ensureId(serverLevel, stack);
            BookPayloads.openEditor(serverPlayer, id, AddressBooks.get(serverLevel.getServer()).table(id));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level.getBlockEntity(context.getClickedPos()) instanceof AssemblyPackagerBlockEntity packager)) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (level instanceof ServerLevel serverLevel && player != null) {
            ItemStack stack = context.getItemInHand();
            if (stack.has(MADataComponents.PAIRING.get())) {
                if (player.isShiftKeyDown()) {
                    LinePairing.cancel(player, stack);
                } else {
                    LinePairing.click(serverLevel, player, stack, packager);
                }
            } else if (player.isShiftKeyDown()) {
                packager.linkBook(null);
                player.displayClientMessage(Component.translatable("create_modular_assembly.book.unlinked")
                    .withStyle(ChatFormatting.GOLD), true);
            } else {
                UUID id = ensureId(serverLevel, stack);
                packager.linkBook(id);
                BookTable table = AddressBooks.get(serverLevel.getServer()).table(id);
                player.displayClientMessage(Component.translatable("create_modular_assembly.book.linked",
                    table != null ? table.name() : BookTable.DEFAULT_NAME).withStyle(ChatFormatting.GOLD), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(MADataComponents.PAIRING.get()) || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        UUID id = stack.get(MADataComponents.BOOK_ID.get());
        BookTable table = id == null ? null : AddressBooks.clientTable(id);
        if (table == null) {
            tooltip.add(Component.translatable("create_modular_assembly.book.tooltip_new").withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(Component.literal(table.name()).withStyle(ChatFormatting.GOLD));
        LinePairing.Armed armed = stack.get(MADataComponents.PAIRING.get());
        BookTable.Line pairing = armed != null ? table.line(armed.lineId()) : null;
        if (pairing != null) {
            tooltip.add(Component.translatable(armed.entry().isPresent() ? "create_modular_assembly.book.tooltip_pair_exit"
                : "create_modular_assembly.book.tooltip_pair_entry", pairing.name()).withStyle(ChatFormatting.YELLOW));
        }
        if (!table.lines().isEmpty()) {
            tooltip.add(Component.translatable("create_modular_assembly.book.tooltip_lines", table.lines().size())
                .withStyle(ChatFormatting.GRAY));
        }
        String example = Addresses.forBook(table).fromAutomatic("deploy/cogwheel");
        if (!example.equals("deploy/cogwheel")) {
            tooltip.add(Component.translatable("create_modular_assembly.book.tooltip_affix", example)
                .withStyle(ChatFormatting.GRAY));
        }
        int renames = table.renames().size() + table.words().size();
        tooltip.add(Component.translatable(renames == 1 ? "create_modular_assembly.book.tooltip_renames_one"
            : "create_modular_assembly.book.tooltip_renames", renames).withStyle(ChatFormatting.GRAY));
        if (!table.unknown().isEmpty()) {
            tooltip.add(Component.translatable("create_modular_assembly.book.tooltip_unknown",
                Addresses.forBook(table).unknownAddress()).withStyle(ChatFormatting.GRAY));
        }
        if (flag.isAdvanced()) {
            tooltip.add(Component.literal(id.toString()).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
