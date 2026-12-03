// Create: Modular Assembly - the Assembly Packager block.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.station;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packager.PackagerBlock;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import io.github.iscram12.modularassembly.book.AddressBookItem;
import io.github.iscram12.modularassembly.client.ClientHooks;
import io.github.iscram12.modularassembly.registry.MABlockEntityTypes;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A Packager that serves one assembly step. Click it with the step's item, a filled bucket or the machine to set the
 * station; click with an empty hand to open its screen (station step or start recipe, and what it is doing);
 * sneak-click with an empty hand to clear it.
 * Like Create's Repackager it has no stock link state: it is not part of the stock network.
 */
public class AssemblyPackagerBlock extends PackagerBlock {
    /**
     * Whether the station is set up and nothing holds it back (the same rule as the lens in the hatch); lights the
     * redstone lamps on the side panels. Set by the block entity when its status changes.
     */
    public static final BooleanProperty RUNNING = BooleanProperty.create("running");

    public AssemblyPackagerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(RUNNING, false));
    }

    @Override
    public BlockEntityType<? extends PackagerBlockEntity> getBlockEntityType() {
        return MABlockEntityTypes.ASSEMBLY_PACKAGER.get();
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED, RUNNING);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hitResult) {
        if (!(level.getBlockEntity(pos) instanceof AssemblyPackagerBlockEntity be)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
        }

        if (stack.isEmpty()) {
            if (player.isShiftKeyDown()) {
                if (!level.isClientSide()) {
                    be.setStationAddress("");
                    player.displayClientMessage(Component.translatable("create_modular_assembly.station.cleared")
                        .withStyle(ChatFormatting.GOLD), true);
                }
                return ItemInteractionResult.SUCCESS;
            }
            // An empty hand takes a waiting package, as on Create's Packager; otherwise it opens the screen.
            if (!be.heldBox.isEmpty() || be.animationTicks > 0) {
                return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
            }
            if (level.isClientSide()) {
                ClientHooks.openScreen(be);
            }
            return ItemInteractionResult.SUCCESS;
        }

        if (PackageItem.isPackage(stack) || isCreateTool(stack)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
        }
        if (stack.getItem() instanceof AddressBookItem) {
            // The book links itself to the packager in its own useOn.
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (!level.isClientSide()) {
            assign(be, stack, player);
        }
        return ItemInteractionResult.SUCCESS;
    }

    private static boolean isCreateTool(ItemStack stack) {
        return AllItems.WRENCH.isIn(stack) || AllBlocks.FACTORY_GAUGE.isIn(stack) || AllBlocks.STOCK_LINK.isIn(stack)
            || AllBlocks.PACKAGE_FROGPORT.isIn(stack);
    }

    private static void assign(AssemblyPackagerBlockEntity be, ItemStack held, Player player) {
        List<String> candidates = new java.util.ArrayList<>(
            StationAssignment.candidates(be.getLevel().getRecipeManager(), held));
        // Steps the linked book gives an address of their own, for one recipe, come after the plain steps.
        io.github.iscram12.modularassembly.book.BookTable book = be.bookTable();
        if (book != null) {
            candidates.addAll(StationAssignment.recipeKeys(be.getLevel().getRecipeManager(), held,
                book.recipeRenames().keySet()));
        }
        if (candidates.isEmpty()) {
            player.displayClientMessage(Component.translatable("create_modular_assembly.station.no_step",
                held.getHoverName()).withStyle(ChatFormatting.RED), true);
            return;
        }
        // Each click moves on to the next step the item fits, so one item can pick any of them.
        int current = candidates.indexOf(be.getStationAddress());
        int index = (current + 1) % candidates.size();
        String address = candidates.get(index);
        be.setStationAddress(address);
        Component shown = Component.literal(be.effectiveStation()).withStyle(ChatFormatting.GOLD);
        player.displayClientMessage(candidates.size() == 1
            ? Component.translatable("create_modular_assembly.station.set", shown)
            : Component.translatable("create_modular_assembly.station.set_choice", shown, index + 1, candidates.size()),
            true);
    }
}
