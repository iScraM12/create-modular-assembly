// Create: Modular Assembly - the Assembly Packager's block entity.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.station;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagerBlock;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagerItemHandler;
import com.simibubi.create.content.logistics.packager.PackagingRequest;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.address.AddressResolver;
import io.github.iscram12.modularassembly.address.Addresses;
import io.github.iscram12.modularassembly.api.AssemblyRouteEvent;
import io.github.iscram12.modularassembly.book.AddressBooks;
import io.github.iscram12.modularassembly.book.BookTable;
import io.github.iscram12.modularassembly.config.MAConfig;
import io.github.iscram12.modularassembly.naming.StepNameTable;
import io.github.iscram12.modularassembly.naming.StepNamers;
import io.github.iscram12.modularassembly.registry.MABlockEntityTypes;
import io.github.iscram12.modularassembly.registry.MADataComponents;
import io.github.iscram12.modularassembly.station.StationRouter.Action;
import io.github.iscram12.modularassembly.station.StationRouter.Role;
import io.github.iscram12.modularassembly.station.StationRouter.Route;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * A Create Packager that works one station of a split assembly line. It unpacks a package only into an empty Depot,
 * leaves the item there while the station's machine still has work on it, and then packs it alone, addressed to the
 * station of its next step, or to the output or scrap address once the recipe is done. Packing, unpacking and the
 * hand-off to a Frogport on top stay Create's own code.
 * <p>
 * Three roles, chosen by setting and layout: a <b>station</b> (a step address is set), a <b>start station</b> (a
 * recipe is chosen; it sends base items from a chest or vault to the recipe's first step), and the <b>exit of a
 * cutting station</b> (a Saw feeds its Depot).
 */
public class AssemblyPackagerBlockEntity extends PackagerBlockEntity implements IHaveGoggleInformation {
    private static final int ROUTE_INTERVAL = 4;
    private static final int FROGPORT_CHECK_INTERVAL = 20;
    private static final String INDENT = "    ";

    /**
     * The automatic address of the step this station serves; empty until a player assigns it. The address the station
     * actually uses comes from {@link #effectiveStation()}, which applies the linked Address Book.
     */
    private String stationAddress = "";
    /** The Address Book this packager uses; null for automatic addresses. */
    @Nullable
    private UUID bookId;
    /** The address this packager last gave its Frogport, so a renamed book updates it but a typed address stays. */
    private String frogportGiven = "";
    /** The recipe a start station starts; null for every other role. */
    @Nullable
    private ResourceLocation startRecipe;
    /** The recipe of the last incomplete item seen here, to tell its finished product from scrap. */
    @Nullable
    private ResourceLocation lastRecipe;
    private String lastSentAddress = "";
    /** The ingredient choices of the item in front of the packager, from its package (see {@link StationRouter.Role}). */
    private List<String> choices = List.of();
    /** On a start station: the choices it sends with every base item (Track: zinc instead of iron nuggets). */
    private List<String> startChoices = List.of();
    /** What the station last left for its machine, to put back progress the machine drops ({@link ProgressRepair}). */
    @Nullable
    private ProgressRepair.Placed placed;
    /** The item last left alone, so the log mentions a blocked station once and not every few ticks. */
    private ItemStack lastIgnored = ItemStack.EMPTY;
    /** What the packager is doing, worked out on the server and sent to clients for the screen and the goggles. */
    private Component status = Component.empty();
    private String statusJson = "";

    public AssemblyPackagerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MABlockEntityTypes.ASSEMBLY_PACKAGER.get(),
            (be, context) -> be.inventory);
    }

    /** The automatic address of the station's step. */
    public String getStationAddress() {
        return stationAddress;
    }

    @Nullable
    public UUID getBookId() {
        return bookId;
    }

    /** How this packager names addresses: by its Address Book, or automatically. Works on both sides. */
    public AddressResolver resolver() {
        return Addresses.forBook(AddressBooks.lookup(level, bookId));
    }

    /** The address this station receives packages at, after its Address Book. */
    public String effectiveStation() {
        return stationAddress.isEmpty() ? "" : resolver().fromAutomatic(stationAddress);
    }

    /** Links this packager to an Address Book; the book is not used up. */
    public void linkBook(@Nullable UUID id) {
        if (java.util.Objects.equals(id, bookId)) {
            return;
        }
        String previous = effectiveStation();
        bookId = id;
        notifyUpdate();
        if (level != null && !level.isClientSide()
            && level.getBlockEntity(worldPosition.above()) instanceof FrogportBlockEntity port
            && (previous.equals(port.addressFilter) || port.addressFilter == null || port.addressFilter.isBlank())) {
            syncFrogport();
        }
    }

    @Nullable
    public List<String> getStartChoices() {
        return startChoices;
    }

    public ResourceLocation getStartRecipe() {
        return startRecipe;
    }

    public String getLastSentAddress() {
        return lastSentAddress;
    }

    /**
     * Whether the station is set up and nothing holds it back: its status line is a plain grey one, not a warning
     * (not set, paused, out of base items, blocked, a setup problem). Lights the lens in the hatch; works on both sides,
     * since clients get the status line.
     */
    public boolean isRunning() {
        TextColor colour = status.getStyle().getColor();
        Integer grey = ChatFormatting.GRAY.getColor();
        return colour != null && grey != null && colour.getValue() == grey;
    }

    public Component getStatus() {
        return status;
    }

    /** Sets the station's step, as a click with an item does. A start station becomes a normal station. */
    public void setStationAddress(String address) {
        if (address.equals(stationAddress) && startRecipe == null) {
            return;
        }
        configure(address, null, List.of());
    }

    /**
     * Applies what the player chose in the screen: a start recipe makes this a start station (and drops the step
     * address), otherwise it is a station for the given step, or unset when the step is empty.
     */
    public void configure(String station, @Nullable ResourceLocation start, List<String> newStartChoices) {
        String previousStation = effectiveStation();
        startRecipe = start;
        startChoices = start != null ? List.copyOf(newStartChoices) : List.of();
        stationAddress = start != null ? "" : station;
        lastIgnored = ItemStack.EMPTY;
        if (start != null) {
            releaseFrogport(previousStation);
        }
        notifyUpdate();
        syncFrogport();
    }

    /**
     * Gives a Frogport sitting on this packager the station's address, so packages for this step land here. The exit
     * of a cutting station and a start station never receive packages, so their Frogports keep no address.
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
        if (level == null || level.isClientSide() || stationAddress.isEmpty() || startRecipe != null
            || feedingSaw() != null) {
            return;
        }
        String effective = effectiveStation();
        if (!(level.getBlockEntity(worldPosition.above()) instanceof FrogportBlockEntity port)
            || effective.equals(port.addressFilter)) {
            return;
        }
        boolean empty = port.addressFilter == null || port.addressFilter.isBlank();
        // The Frogport still holds what this packager gave it, so a changed Address Book may update it.
        boolean ours = !frogportGiven.isEmpty() && frogportGiven.equals(port.addressFilter);
        if (!onlyIfEmpty || empty || ours) {
            setFrogportAddress(port, effective);
            frogportGiven = effective;
            setChanged();
        }
    }

    /** A packager that turns into a start station takes back the step address it gave its Frogport. */
    private void releaseFrogport(String previousStation) {
        if (level == null || level.isClientSide() || previousStation.isEmpty()) {
            return;
        }
        if (level.getBlockEntity(worldPosition.above()) instanceof FrogportBlockEntity port
            && previousStation.equals(port.addressFilter)) {
            setFrogportAddress(port, "");
            frogportGiven = "";
        }
    }

    private static void setFrogportAddress(FrogportBlockEntity port, String address) {
        port.addressFilter = address;
        port.filterChanged();
        port.notifyUpdate();
    }

    // Cutting stations

    /** The block this packager works on: the Depot, machine or storage opposite its face. */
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
        AddressResolver resolver = resolver();
        if (!exit) {
            return Role.station(effectiveStation(), resolver).withChoices(choices);
        }
        Set<String> addresses = new HashSet<>();
        for (String automatic : StationAssignment.candidates(recipes, AllBlocks.MECHANICAL_SAW.asStack())) {
            addresses.add(resolver.fromAutomatic(automatic));
        }
        if (!stationAddress.isEmpty()) {
            addresses.add(effectiveStation());
        }
        return new Role(addresses, true, resolver, choices);
    }

    private String label(boolean exit) {
        return exit ? "Saw exit" : "Station " + effectiveStation();
    }

    /**
     * Gives other mods the last word on the address ({@link AssemblyRouteEvent}). Returns the address to use, or null
     * when a listener wants the item to stay for now.
     */
    @Nullable
    private String finalAddress(ItemStack item, AssemblyRouteEvent.Kind kind, String address) {
        AssemblyRouteEvent event = new AssemblyRouteEvent(level, worldPosition, effectiveStation(), item, kind, address);
        NeoForge.EVENT_BUS.post(event);
        return event.isCanceled() ? null : event.getAddress();
    }

    // Ticking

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
        // While a package is moving in or out, the packager only keeps track of what is in front of it.
        boolean idle = animationTicks == 0 && heldBox.isEmpty() && queuedExitingPackages.isEmpty();
        if (startRecipe != null) {
            start(idle);
            return;
        }
        SawBlockEntity saw = feedingSaw();
        if (saw == null && stationAddress.isEmpty()) {
            setStatus(Component.translatable("create_modular_assembly.station.none").withStyle(ChatFormatting.GOLD));
            return;
        }
        route(idle, saw);
        setStatus(stationStatus(saw));
    }

    // Start station

    @Nullable
    private SequencedAssemblyRecipe startRecipeValue(Level level) {
        if (startRecipe == null) {
            return null;
        }
        return level.getRecipeManager().byKey(startRecipe)
            .map(holder -> holder.value() instanceof SequencedAssemblyRecipe sequenced ? sequenced : null)
            .orElse(null);
    }

    /**
     * Sends one base item at a time to the recipe's first step, about one a second, while there are base items in the
     * storage behind it. A redstone signal pauses it.
     */
    private void start(boolean idle) {
        SequencedAssemblyRecipe recipe = startRecipeValue(level);
        if (recipe == null || recipe.getSequence().isEmpty()) {
            setStatus(Component.translatable("create_modular_assembly.start.missing").withStyle(ChatFormatting.RED));
            return;
        }
        IItemHandler inventory = targetInventory.getInventory();
        if (inventory == null || inventory instanceof PackagerItemHandler) {
            setStatus(Component.translatable("create_modular_assembly.start.no_inventory").withStyle(ChatFormatting.RED));
            return;
        }
        String firstStep = resolver().stepAddress(StationRouter.pick(recipe.getSequence().getFirst(), startChoices));
        Ingredient base = recipe.getIngredient();
        int total = 0;
        int firstSlot = -1;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty() && base.test(stack)) {
                total += stack.getCount();
                if (firstSlot < 0) {
                    firstSlot = slot;
                }
            }
        }
        boolean paused = getBlockState().getValue(PackagerBlock.POWERED);
        if (paused) {
            setStatus(Component.translatable("create_modular_assembly.start.paused").withStyle(ChatFormatting.GOLD));
        } else if (total == 0) {
            setStatus(Component.translatable("create_modular_assembly.start.out_of", baseName(base))
                .withStyle(ChatFormatting.GOLD));
        } else {
            setStatus(Component.translatable("create_modular_assembly.start.sending", total,
                inventory.getStackInSlot(firstSlot).getHoverName(), firstStep).withStyle(ChatFormatting.GRAY));
        }
        if (!idle || paused || firstSlot < 0) {
            return;
        }
        ItemStack item = inventory.extractItem(firstSlot, 1, true);
        if (item.isEmpty()) {
            return;
        }
        String address = finalAddress(item, AssemblyRouteEvent.Kind.START, firstStep);
        if (address == null) {
            return;
        }
        item = inventory.extractItem(firstSlot, 1, false);
        send(item, address, startChoices, "Start " + startRecipe);
    }

    private static Component baseName(Ingredient base) {
        ItemStack[] items = base.getItems();
        return items.length > 0 ? items[0].getHoverName()
            : Component.translatable("create_modular_assembly.start.base_items");
    }

    // Stations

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
                        noteRecipe(StationRouter.recipeOnArrival(recipes, role, stack));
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
            stack = repairProgress(inventory, slot, stack, role, label);
            if (stack.isEmpty()) {
                continue;
            }
            Route route = StationRouter.route(recipes, level.registryAccess(), role, lastRecipe, stack);
            noteRecipe(route.recipe());
            if (route.action() == Action.STAY) {
                notePlaced(recipes, role, stack);
            }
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
            String address = finalAddress(item, route.kind() != null ? route.kind() : AssemblyRouteEvent.Kind.STEP,
                route.address());
            if (address == null) {
                continue;
            }
            item = inventory.extractItem(slot, 1, false);
            send(item, address, choices, label);
            return;
        }
        if (mayPack && empty && (lastRecipe != null || !lastIgnored.isEmpty() || placed != null || !choices.isEmpty())) {
            lastRecipe = null;
            lastIgnored = ItemStack.EMPTY;
            placed = null;
            choices = List.of();
            setChanged();
        }
    }

    /** Remembers an item left for the machine, with its recipe, as it is before the machine works on it. */
    private void notePlaced(RecipeManager recipes, Role role, ItemStack stack) {
        if (placed != null && ItemStack.isSameItemSameComponents(placed.item(), stack)) {
            return;
        }
        ResourceLocation recipe = StationRouter.recipeOnArrival(recipes, role, stack);
        if (recipe != null) {
            placed = new ProgressRepair.Placed(recipe, stack.copyWithCount(1));
            setChanged();
        }
    }

    /**
     * Puts back the assembly progress a machine dropped (see {@link ProgressRepair}): the bare in-between item is taken
     * out of the slot and the item Create would have made goes back in, so the machine and the routing see it as if
     * the step had gone right. Returns what is in the slot afterwards.
     */
    private ItemStack repairProgress(IItemHandler inventory, int slot, ItemStack stack, Role role, String label) {
        if (placed == null || !MAConfig.REPAIR_PROGRESS.get()) {
            return stack;
        }
        ProgressRepair.Repair repair = ProgressRepair.repair(level, role, placed, stack);
        if (repair == null) {
            return stack;
        }
        ItemStack bare = inventory.extractItem(slot, 1, false);
        if (bare.isEmpty()) {
            return stack;
        }
        ItemStack refused = inventory.insertItem(slot, repair.result(), false);
        if (!refused.isEmpty()) {
            // The inventory did not take the repaired item; put the original back as it was.
            ItemStack left = inventory.insertItem(slot, bare, false);
            if (!left.isEmpty()) {
                Block.popResource(level, targetPos(), left);
            }
            return inventory.getStackInSlot(slot);
        }
        ProgressRepair.warnOnce(repair);
        ResourceLocation recipe = placed.recipe();
        noteRecipe(recipe);
        placed = repair.result().has(AllDataComponents.SEQUENCED_ASSEMBLY)
            ? new ProgressRepair.Placed(recipe, repair.result().copyWithCount(1)) : null;
        setChanged();
        if (MAConfig.LOG_ROUTES.get()) {
            ModularAssembly.LOGGER.info("{} at {}: its machine ({}) returned {} without its assembly progress; "
                    + "replaced it with what Create would have made: {}", label, worldPosition.toShortString(),
                repair.stepType(), bare.getHoverName().getString(), repair.describe());
        }
        return inventory.getStackInSlot(slot);
    }

    private void noteRecipe(@Nullable ResourceLocation recipe) {
        if (recipe != null && !recipe.equals(lastRecipe)) {
            lastRecipe = recipe;
            setChanged();
        }
    }

    private void send(ItemStack item, String address, List<String> itemChoices, String label) {
        ItemStack box = PackageItem.containing(List.of(item));
        PackageItem.addAddress(box, address);
        if (!itemChoices.isEmpty()) {
            // The choices travel with the package, so the next stations pick the same alternatives.
            box.set(MADataComponents.CHOICES.get(), itemChoices);
        }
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
     * and a start station never unpack: there is no machine behind them.
     */
    @Override
    public boolean unwrapBox(ItemStack box, boolean simulate) {
        if (startRecipe != null || feedingSaw() != null) {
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
            placed = null;
            choices = List.copyOf(box.getOrDefault(MADataComponents.CHOICES.get(), List.of()));
            for (int slot = 0; slot < contents.getSlots() && lastRecipe == null; slot++) {
                ItemStack stack = contents.getStackInSlot(slot);
                if (!stack.isEmpty()) {
                    lastRecipe = StationRouter.recipeOnArrival(level.getRecipeManager(),
                        Role.station(effectiveStation(), resolver()).withChoices(choices), stack);
                    if (lastRecipe != null) {
                        placed = new ProgressRepair.Placed(lastRecipe, stack.copyWithCount(1));
                    }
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

    // Status, for the screen and the goggles

    private void setStatus(Component newStatus) {
        String json = Component.Serializer.toJson(newStatus, level.registryAccess());
        if (json.equals(statusJson)) {
            return;
        }
        statusJson = json;
        status = newStatus;
        sendData();
        BlockState state = getBlockState();
        boolean running = isRunning();
        if (state.hasProperty(AssemblyPackagerBlock.RUNNING) && state.getValue(AssemblyPackagerBlock.RUNNING) != running) {
            // Only the model changes (the side lamps), so neighbours need no update.
            level.setBlock(worldPosition, state.setValue(AssemblyPackagerBlock.RUNNING, running), Block.UPDATE_CLIENTS);
        }
    }

    private Component stationStatus(@Nullable SawBlockEntity saw) {
        IItemHandler inventory = targetInventory.getInventory();
        if (inventory == null || inventory instanceof PackagerItemHandler) {
            return Component.translatable("create_modular_assembly.station.no_inventory").withStyle(ChatFormatting.RED);
        }
        Component hint = saw == null ? sawHint() : null;
        return hint != null ? hint : stateText(inventory, role(level.getRecipeManager(), saw != null));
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
        return Component.translatable("create_modular_assembly.station.idle").withStyle(ChatFormatting.GRAY);
    }

    /** What the packager is: its step, the recipe it starts, the exit of a cutting station, or not set. */
    public Component roleText() {
        if (startRecipe != null) {
            SequencedAssemblyRecipe recipe = level != null ? startRecipeValue(level) : null;
            Component name = recipe != null && level != null ? recipe.getResultItem(level.registryAccess()).getHoverName()
                : Component.literal(startRecipe.toString());
            return Component.translatable("create_modular_assembly.role.start", name);
        }
        if (feedingSaw() != null) {
            return Component.translatable("create_modular_assembly.role.saw_exit");
        }
        if (!stationAddress.isEmpty()) {
            return Component.translatable("create_modular_assembly.role.station", effectiveStation());
        }
        return Component.translatable("create_modular_assembly.role.none");
    }

    /** On a start station: the names of the picked ingredient choices (Zinc Nugget). */
    private List<Component> startChoiceNames() {
        SequencedAssemblyRecipe recipe = level != null && !startChoices.isEmpty() ? startRecipeValue(level) : null;
        if (recipe == null) {
            return List.of();
        }
        Map<String, Component> names = new LinkedHashMap<>();
        List<SequencedRecipe<?>> sequence = recipe.getSequence();
        for (int index = 0; index < sequence.size(); index++) {
            // Goggles draw on the client, so the names come from the server's table.
            for (StepNameTable.Entry choice : StepNameTable.clientChoices(startRecipe, index, sequence.get(index))) {
                if (choice.pickedIn(startChoices) && !choice.iconStack().isEmpty()) {
                    names.putIfAbsent(choice.key().ingredient(), choice.iconStack().getHoverName());
                }
            }
        }
        return List.copyOf(names.values());
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal(INDENT).append(Component.translatable("block.create_modular_assembly.assembly_packager")));
        tooltip.add(Component.literal(INDENT).append(roleText().copy().withStyle(ChatFormatting.GOLD)));
        if (!status.getString().isEmpty()) {
            tooltip.add(Component.literal(INDENT).append(status));
        }
        for (Component choice : startChoiceNames()) {
            tooltip.add(Component.literal(INDENT).append(Component.translatable(
                "create_modular_assembly.goggles.choices", choice).withStyle(ChatFormatting.GRAY)));
        }
        if (!lastSentAddress.isEmpty()) {
            tooltip.add(Component.literal(INDENT).append(Component.translatable(
                "create_modular_assembly.goggles.last_sent", lastSentAddress).withStyle(ChatFormatting.DARK_GRAY)));
        }
        BookTable book = AddressBooks.lookup(level, bookId);
        if (book != null) {
            tooltip.add(Component.literal(INDENT).append(Component.translatable(
                "create_modular_assembly.goggles.book", book.name()).withStyle(ChatFormatting.DARK_GRAY)));
        }
        return true;
    }

    // Saving

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        stationAddress = tag.getString("StationAddress");
        bookId = tag.hasUUID("Book") ? tag.getUUID("Book") : null;
        frogportGiven = tag.getString("FrogportGiven");
        startRecipe = tag.contains("StartRecipe") ? ResourceLocation.tryParse(tag.getString("StartRecipe")) : null;
        lastSentAddress = tag.getString("LastSentAddress");
        lastRecipe = tag.contains("LastRecipe") ? ResourceLocation.tryParse(tag.getString("LastRecipe")) : null;
        startChoices = readStrings(tag.getList("StartChoices", Tag.TAG_STRING));
        if (!clientPacket) {
            choices = readStrings(tag.getList("Choices", Tag.TAG_STRING));
            placed = null;
            CompoundTag placedTag = tag.getCompound("Placed");
            ResourceLocation placedRecipe = ResourceLocation.tryParse(placedTag.getString("Recipe"));
            ItemStack placedItem = ItemStack.parseOptional(registries, placedTag.getCompound("Item"));
            if (placedRecipe != null && !placedItem.isEmpty()) {
                placed = new ProgressRepair.Placed(placedRecipe, placedItem);
            }
        }
        if (clientPacket && tag.contains("Status")) {
            statusJson = tag.getString("Status");
            Component parsed = Component.Serializer.fromJson(statusJson, registries);
            status = parsed != null ? parsed : Component.empty();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putString("StationAddress", stationAddress);
        if (bookId != null) {
            tag.putUUID("Book", bookId);
        }
        tag.putString("FrogportGiven", frogportGiven);
        if (startRecipe != null) {
            tag.putString("StartRecipe", startRecipe.toString());
        }
        tag.putString("LastSentAddress", lastSentAddress);
        if (lastRecipe != null) {
            tag.putString("LastRecipe", lastRecipe.toString());
        }
        if (!startChoices.isEmpty()) {
            tag.put("StartChoices", writeStrings(startChoices));
        }
        if (!clientPacket && !choices.isEmpty()) {
            tag.put("Choices", writeStrings(choices));
        }
        if (!clientPacket && placed != null) {
            CompoundTag placedTag = new CompoundTag();
            placedTag.putString("Recipe", placed.recipe().toString());
            placedTag.put("Item", placed.item().save(registries));
            tag.put("Placed", placedTag);
        }
        if (clientPacket && !statusJson.isEmpty()) {
            tag.putString("Status", statusJson);
        }
    }

    private static List<String> readStrings(ListTag list) {
        List<String> strings = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            strings.add(list.getString(i));
        }
        return List.copyOf(strings);
    }

    private static ListTag writeStrings(List<String> strings) {
        ListTag list = new ListTag();
        strings.forEach(string -> list.add(StringTag.valueOf(string)));
        return list;
    }
}
