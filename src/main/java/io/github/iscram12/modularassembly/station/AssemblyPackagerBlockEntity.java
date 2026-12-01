// Create: Modular Assembly - the Assembly Packager's block entity.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.station;

import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagerItemHandler;
import com.simibubi.create.content.logistics.packager.PackagingRequest;
import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.config.MAConfig;
import io.github.iscram12.modularassembly.registry.MABlockEntityTypes;
import io.github.iscram12.modularassembly.station.StationRouter.Action;
import io.github.iscram12.modularassembly.station.StationRouter.Route;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * A Create Packager that works one station of a split assembly line. It unpacks a package only into an empty Depot,
 * leaves the item there while the station's machine still has work on it, and then packs it alone, addressed to the
 * station of its next step, or to the output or scrap address once the recipe is done. Packing, unpacking and the
 * hand-off to a Frogport on top stay Create's own code.
 */
public class AssemblyPackagerBlockEntity extends PackagerBlockEntity {
    private static final int ROUTE_INTERVAL = 4;

    /** The address of the step this station serves; empty until a player assigns it. */
    private String stationAddress = "";
    /** The recipe of the last incomplete item seen here, to tell its finished product from scrap. */
    @Nullable
    private ResourceLocation lastRecipe;
    private String lastSentAddress = "";
    /** The item last left alone, so the log mentions a blocked station once and not every few ticks. */
    private ItemStack lastIgnored = ItemStack.EMPTY;

    public AssemblyPackagerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MABlockEntityTypes.ASSEMBLY_PACKAGER.get(),
            (be, context) -> be.inventory);
    }

    public String getStationAddress() {
        return stationAddress;
    }

    public String getLastSentAddress() {
        return lastSentAddress;
    }

    public void setStationAddress(String address) {
        if (address.equals(stationAddress)) {
            return;
        }
        stationAddress = address;
        lastIgnored = ItemStack.EMPTY;
        notifyUpdate();
        syncFrogport();
    }

    /** Gives a Frogport sitting on this packager the station's address, so packages for this step land here. */
    public void syncFrogport() {
        if (level == null || level.isClientSide() || stationAddress.isEmpty()) {
            return;
        }
        if (level.getBlockEntity(worldPosition.above()) instanceof FrogportBlockEntity port
            && !stationAddress.equals(port.addressFilter)) {
            port.addressFilter = stationAddress;
            port.filterChanged();
            port.notifyUpdate();
        }
    }

    // Packing

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide() || stationAddress.isEmpty()) {
            return;
        }
        if ((level.getGameTime() + worldPosition.hashCode()) % ROUTE_INTERVAL != 0) {
            return;
        }
        // While a package is moving in or out, the station only keeps track of the recipe in front of it.
        boolean idle = animationTicks == 0 && heldBox.isEmpty() && queuedExitingPackages.isEmpty();
        route(idle);
    }

    private void route(boolean mayPack) {
        IItemHandler inventory = targetInventory.getInventory();
        if (inventory == null || inventory instanceof PackagerItemHandler) {
            return;
        }
        RecipeManager recipes = level.getRecipeManager();
        boolean empty = true;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            empty = false;
            Route route = StationRouter.route(recipes, level.registryAccess(), stationAddress, lastRecipe, stack);
            if (route.recipe() != null && !route.recipe().equals(lastRecipe)) {
                lastRecipe = route.recipe();
                setChanged();
            }
            if (route.action() == Action.IGNORE) {
                if (mayPack) {
                    noteIgnored(stack);
                }
                continue;
            }
            if (!mayPack || route.action() != Action.SEND || route.address() == null) {
                continue;
            }
            ItemStack item = inventory.extractItem(slot, 1, true);
            if (item.isEmpty()) {
                continue;
            }
            item = inventory.extractItem(slot, 1, false);
            send(item, route.address());
            return;
        }
        if (mayPack && empty && (lastRecipe != null || !lastIgnored.isEmpty())) {
            lastRecipe = null;
            lastIgnored = ItemStack.EMPTY;
            setChanged();
        }
    }

    private void send(ItemStack item, String address) {
        ItemStack box = PackageItem.containing(List.of(item));
        PackageItem.addAddress(box, address);
        heldBox = box;
        animationInward = false;
        animationTicks = CYCLE;
        lastSentAddress = address;
        notifyUpdate();
        if (MAConfig.LOG_ROUTES.get()) {
            ModularAssembly.LOGGER.info("Station {} at {} sent {} to {}", stationAddress, worldPosition.toShortString(),
                item.getHoverName().getString(), address);
        }
    }

    private void noteIgnored(ItemStack stack) {
        if (ItemStack.isSameItemSameComponents(stack, lastIgnored)) {
            return;
        }
        lastIgnored = stack.copyWithCount(1);
        if (MAConfig.LOG_ROUTES.get()) {
            ModularAssembly.LOGGER.info("Station {} at {} leaves {} alone: it is not part of an assembly this station knows",
                stationAddress, worldPosition.toShortString(), stack.getHoverName().getString());
        }
    }

    /** Unpacks only into an empty inventory, so one item at a time sits at the machine. */
    @Override
    public boolean unwrapBox(ItemStack box, boolean simulate) {
        IItemHandler inventory = targetInventory.getInventory();
        if (inventory != null && !isEmpty(inventory)) {
            return false;
        }
        ItemStackHandler contents = PackageItem.getContents(box);
        boolean unwrapped = super.unwrapBox(box, simulate);
        if (unwrapped && !simulate) {
            // Whatever arrives now starts a new round. Its recipe is noted right away: a fast machine can finish the
            // item while the packager is still closing, and the finished product only tells output from scrap
            // through this recipe.
            lastRecipe = null;
            lastIgnored = ItemStack.EMPTY;
            for (int slot = 0; slot < contents.getSlots() && lastRecipe == null; slot++) {
                ItemStack stack = contents.getStackInSlot(slot);
                if (!stack.isEmpty()) {
                    lastRecipe = StationRouter.recipeOnArrival(level.getRecipeManager(), stationAddress, stack);
                }
            }
            setChanged();
        }
        return unwrapped;
    }

    /** The Assembly Packager packs by itself, one item at a time; redstone and stock requests do nothing here. */
    @Override
    public void attemptToSend(List<PackagingRequest> queuedRequests) {
    }

    private static boolean isEmpty(IItemHandler inventory) {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            if (!inventory.getStackInSlot(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    // Player feedback, until the goggles show it (M3)

    public void showStatus(Player player) {
        if (stationAddress.isEmpty()) {
            player.displayClientMessage(Component.translatable("create_modular_assembly.station.none")
                .withStyle(ChatFormatting.GOLD), true);
            return;
        }
        MutableComponent message = Component.translatable("create_modular_assembly.station.status",
            Component.literal(stationAddress).withStyle(ChatFormatting.GOLD));
        IItemHandler inventory = targetInventory.getInventory();
        if (inventory == null || inventory instanceof PackagerItemHandler) {
            message.append(" ").append(Component.translatable("create_modular_assembly.station.no_inventory")
                .withStyle(ChatFormatting.RED));
        } else {
            message.append(" ").append(stateText(inventory));
        }
        player.displayClientMessage(message, true);
    }

    private Component stateText(IItemHandler inventory) {
        RecipeManager recipes = level.getRecipeManager();
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            Route route = StationRouter.route(recipes, level.registryAccess(), stationAddress, lastRecipe, stack);
            return switch (route.action()) {
                case STAY -> Component.translatable("create_modular_assembly.station.waiting", stack.getHoverName())
                    .withStyle(ChatFormatting.GRAY);
                case SEND -> Component.translatable("create_modular_assembly.station.sending", stack.getHoverName(),
                    route.address()).withStyle(ChatFormatting.GRAY);
                case IGNORE -> Component.translatable("create_modular_assembly.station.blocked", stack.getHoverName())
                    .withStyle(ChatFormatting.RED);
            };
        }
        if (!lastSentAddress.isEmpty()) {
            return Component.translatable("create_modular_assembly.station.idle_sent", lastSentAddress)
                .withStyle(ChatFormatting.GRAY);
        }
        return Component.translatable("create_modular_assembly.station.idle").withStyle(ChatFormatting.GRAY);
    }

    // Saving

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        stationAddress = tag.getString("StationAddress");
        lastSentAddress = tag.getString("LastSentAddress");
        lastRecipe = tag.contains("LastRecipe") ? ResourceLocation.tryParse(tag.getString("LastRecipe")) : null;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putString("StationAddress", stationAddress);
        tag.putString("LastSentAddress", lastSentAddress);
        if (lastRecipe != null) {
            tag.putString("LastRecipe", lastRecipe.toString());
        }
    }
}
