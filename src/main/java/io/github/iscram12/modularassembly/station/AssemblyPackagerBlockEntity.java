// Create: Modular Assembly - the Assembly Packager's block entity.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.station;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagerItemHandler;
import com.simibubi.create.content.logistics.packager.PackagingRequest;
import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.config.MAConfig;
import io.github.iscram12.modularassembly.registry.MABlockEntityTypes;
import io.github.iscram12.modularassembly.station.StationRouter.Action;
import io.github.iscram12.modularassembly.station.StationRouter.Role;
import io.github.iscram12.modularassembly.station.StationRouter.Route;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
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
    private static final int FROGPORT_CHECK_INTERVAL = 20;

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

    /**
     * Gives a Frogport sitting on this packager the station's address, so packages for this step land here. The exit
     * of a cutting station never receives packages, so its Frogport keeps no address.
     */
    public void syncFrogport() {
        syncFrogport(false);
    }

    /**
     * @param onlyIfEmpty true to fill in a Frogport that has no address and leave one the player typed alone. The
     *                    station checks this every second, because the Frogport's window, which Create opens when a
     *                    linked Frogport is placed, can open before the address reaches the client and then saves its
     *                    empty field when it closes.
     */
    private void syncFrogport(boolean onlyIfEmpty) {
        if (level == null || level.isClientSide() || stationAddress.isEmpty() || feedingSaw() != null) {
            return;
        }
        if (level.getBlockEntity(worldPosition.above()) instanceof FrogportBlockEntity port
            && !stationAddress.equals(port.addressFilter)
            && (!onlyIfEmpty || port.addressFilter == null || port.addressFilter.isBlank())) {
            port.addressFilter = stationAddress;
            port.filterChanged();
            port.notifyUpdate();
        }
    }

    // Cutting stations

    /** The block this packager works on: the Depot or machine opposite its face. */
    private BlockPos targetPos() {
        return worldPosition.relative(getBlockState().getValue(BlockStateProperties.FACING).getOpposite());
    }

    /**
     * The Saw that pushes its cut items onto this packager's Depot, if any. Such a packager is the exit of a cutting
     * station: Create's Saw only cuts items put into it, so one Assembly Packager feeds the Saw and a second one, this
     * one, sends the cut items on from the Depot behind it. No setting is needed; the layout says it.
     */
    @Nullable
    public SawBlockEntity feedingSaw() {
        if (level == null) {
            return null;
        }
        BlockPos depot = targetPos();
        if (!(level.getBlockEntity(depot) instanceof DepotBlockEntity)) {
            return null;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getBlockEntity(depot.relative(side)) instanceof SawBlockEntity saw
                && saw.getBlockState().getValue(BlockStateProperties.FACING) == Direction.UP
                && sawExit(saw).equals(depot)) {
                return saw;
            }
        }
        return null;
    }

    /** Where a Saw pushes its cut items: along its blade, in the direction it spins. */
    private static BlockPos sawExit(SawBlockEntity saw) {
        return saw.getBlockPos().offset(BlockPos.containing(saw.getItemMovementVec()));
    }

    private Role role(RecipeManager recipes, boolean exit) {
        if (!exit) {
            return Role.station(stationAddress);
        }
        Set<String> addresses = new HashSet<>(StationAssignment.candidates(recipes, AllBlocks.MECHANICAL_SAW.asStack()));
        if (!stationAddress.isEmpty()) {
            addresses.add(stationAddress);
        }
        return new Role(addresses, true);
    }

    private String label(boolean exit) {
        return exit ? "Saw exit" : "Station " + stationAddress;
    }

    // Packing

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide()) {
            return;
        }
        long time = level.getGameTime() + worldPosition.hashCode();
        if (time % FROGPORT_CHECK_INTERVAL == 0) {
            syncFrogport(true);
        }
        if (time % ROUTE_INTERVAL != 0) {
            return;
        }
        SawBlockEntity saw = feedingSaw();
        if (saw == null && stationAddress.isEmpty()) {
            return;
        }
        // While a package is moving in or out, the station only keeps track of the recipe in front of it.
        boolean idle = animationTicks == 0 && heldBox.isEmpty() && queuedExitingPackages.isEmpty();
        route(idle, saw);
    }

    private void route(boolean mayPack, @Nullable SawBlockEntity saw) {
        IItemHandler inventory = targetInventory.getInventory();
        if (inventory == null || inventory instanceof PackagerItemHandler) {
            return;
        }
        RecipeManager recipes = level.getRecipeManager();
        Role role = role(recipes, saw != null);
        String label = label(saw != null);
        boolean empty = true;
        if (saw != null) {
            // The item in the Saw is the next one to land here; its recipe tells its finished product from scrap.
            IItemHandler sawInventory = level.getCapability(Capabilities.ItemHandler.BLOCK, saw.getBlockPos(), Direction.UP);
            if (sawInventory != null) {
                for (int slot = 0; slot < sawInventory.getSlots(); slot++) {
                    ItemStack stack = sawInventory.getStackInSlot(slot);
                    if (!stack.isEmpty()) {
                        empty = false;
                        noteRecipe(StationRouter.recipeOnArrival(recipes, role.addresses(), stack));
                    }
                }
            }
        }
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            empty = false;
            Route route = StationRouter.route(recipes, level.registryAccess(), role, lastRecipe, stack);
            noteRecipe(route.recipe());
            if (route.action() == Action.IGNORE) {
                if (mayPack) {
                    noteIgnored(stack, label);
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
            send(item, route.address(), label);
            return;
        }
        if (mayPack && empty && (lastRecipe != null || !lastIgnored.isEmpty())) {
            lastRecipe = null;
            lastIgnored = ItemStack.EMPTY;
            setChanged();
        }
    }

    private void noteRecipe(@Nullable ResourceLocation recipe) {
        if (recipe != null && !recipe.equals(lastRecipe)) {
            lastRecipe = recipe;
            setChanged();
        }
    }

    private void send(ItemStack item, String address, String label) {
        ItemStack box = PackageItem.containing(List.of(item));
        PackageItem.addAddress(box, address);
        heldBox = box;
        animationInward = false;
        animationTicks = CYCLE;
        lastSentAddress = address;
        notifyUpdate();
        if (MAConfig.LOG_ROUTES.get()) {
            ModularAssembly.LOGGER.info("{} at {} sent {} to {}", label, worldPosition.toShortString(),
                item.getHoverName().getString(), address);
        }
    }

    private void noteIgnored(ItemStack stack, String label) {
        if (ItemStack.isSameItemSameComponents(stack, lastIgnored)) {
            return;
        }
        lastIgnored = stack.copyWithCount(1);
        if (MAConfig.LOG_ROUTES.get()) {
            ModularAssembly.LOGGER.info("{} at {} leaves {} alone: it is not part of an assembly this station knows",
                label, worldPosition.toShortString(), stack.getHoverName().getString());
        }
    }

    /**
     * Unpacks only into an empty inventory, so one item at a time sits at the machine. The exit of a cutting station
     * never unpacks: there is no machine at its Depot.
     */
    @Override
    public boolean unwrapBox(ItemStack box, boolean simulate) {
        if (feedingSaw() != null) {
            return false;
        }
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
                    lastRecipe = StationRouter.recipeOnArrival(level.getRecipeManager(),
                        Role.station(stationAddress).addresses(), stack);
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
        SawBlockEntity saw = feedingSaw();
        if (saw == null && stationAddress.isEmpty()) {
            player.displayClientMessage(Component.translatable("create_modular_assembly.station.none")
                .withStyle(ChatFormatting.GOLD), true);
            return;
        }
        MutableComponent message = saw != null
            ? Component.translatable("create_modular_assembly.station.saw_exit").withStyle(ChatFormatting.GOLD)
            : Component.translatable("create_modular_assembly.station.status",
                Component.literal(stationAddress).withStyle(ChatFormatting.GOLD));
        IItemHandler inventory = targetInventory.getInventory();
        if (inventory == null || inventory instanceof PackagerItemHandler) {
            message.append(" ").append(Component.translatable("create_modular_assembly.station.no_inventory")
                .withStyle(ChatFormatting.RED));
        } else {
            message.append(" ").append(stateText(inventory, role(level.getRecipeManager(), saw != null)));
        }
        Component sawHint = saw == null ? sawHint() : null;
        if (sawHint != null) {
            message.append(" ").append(sawHint);
        }
        player.displayClientMessage(message, true);
    }

    /** For a packager feeding a Saw: what is wrong with the Saw's setup, if anything. */
    @Nullable
    private Component sawHint() {
        if (!(level.getBlockEntity(targetPos()) instanceof SawBlockEntity saw)) {
            return null;
        }
        String key;
        if (saw.getBlockState().getValue(BlockStateProperties.FACING) != Direction.UP) {
            key = "create_modular_assembly.station.saw_not_up";
        } else if (sawExit(saw).equals(worldPosition)) {
            key = "create_modular_assembly.station.saw_backwards";
        } else if (!(level.getBlockEntity(sawExit(saw)) instanceof DepotBlockEntity)) {
            key = "create_modular_assembly.station.saw_no_depot";
        } else {
            return null;
        }
        return Component.translatable(key).withStyle(ChatFormatting.RED);
    }

    private Component stateText(IItemHandler inventory, Role role) {
        RecipeManager recipes = level.getRecipeManager();
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            Route route = StationRouter.route(recipes, level.registryAccess(), role, lastRecipe, stack);
            // An item the packager cannot take out (it is still inside a Saw) waits for the machine to let it go.
            boolean stuck = route.action() == Action.SEND && inventory.extractItem(slot, 1, true).isEmpty();
            return switch (stuck ? Action.STAY : route.action()) {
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
