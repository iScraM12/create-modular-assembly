// Create: Modular Assembly - the Assembly Packager's block entity.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.station;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.compat.computercraft.events.PackageEvent;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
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
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.item.ItemHelper;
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
import io.github.iscram12.modularassembly.address.RecipeKeys;
import io.github.iscram12.modularassembly.step.AssemblyStep;
import io.github.iscram12.modularassembly.step.StepReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Iterator;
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
import net.minecraft.world.Containers;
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
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * A Create Packager that works one station of a split assembly line. It takes a package only while the station is
 * empty and keeps its items (a batch of up to {@value #MAX_BATCH}) in its own queue, puts them on the Depot one at a
 * time, leaves each there while the station's machine still has work on it, and collects the finished ones. Once the
 * whole batch is through, it packs them together, addressed to the station of their next step, or to the output or
 * scrap address once the recipe is done. Packing and the hand-off to a Frogport on top stay Create's own code.
 * <p>
 * Roles, chosen by setting and layout: a <b>station</b> (a step address is set; its target may also be a belt, which
 * makes it the entry of a line), a <b>start station</b> (a recipe is chosen; it sends base items from a chest or vault
 * to the recipe's first step), and an <b>exit</b> (no step address, and a Saw or the end of a belt hands it items, or
 * a Saw feeds its Depot). Any packager but a start station catches items a Saw or a belt end hands it, through
 * Create's {@link DirectBeltInputBehaviour}, and sends them on by their progress; a station whose Saw spins back toward
 * it is a whole cutting station in two blocks.
 */
public class AssemblyPackagerBlockEntity extends PackagerBlockEntity implements IHaveGoggleInformation {
    private static final int ROUTE_INTERVAL = 4;
    private static final int FROGPORT_CHECK_INTERVAL = 20;
    private static final String INDENT = "    ";
    /**
     * The most items a start station sends in one package. A package has nine slots and incomplete assembly items do
     * not stack, so nine is also the most a batch can hold after its first step.
     */
    public static final int MAX_BATCH = PackageItem.SLOTS;
    /** How long a start station waits for its storage to fill a batch before it sends the items it has. */
    private static final int PARTIAL_BATCH_WAIT = 100;
    /** How long a Saw exit waits, with the Saw empty, for the rest of a batch before it sends what came out. */
    private static final int EXIT_TIMEOUT = 100;
    private static final int MAX_EXPECTED = 16;
    /** How long an exit waits after the last item from a belt, with the belt empty, before its batch may leave. */
    private static final int CATCH_SETTLE = 20;
    /** The most caught items waiting to leave; more stay on the belt or in the Saw until a package has gone. */
    private static final int MAX_CAUGHT = 2 * MAX_BATCH;
    private static final int MAX_RECENT_RECIPES = 4;
    /** How long a line's exit waits, with nothing arriving, for the rest of a batch its entry announced. */
    private static final int LINE_TIMEOUT = 200;
    private static final int MAX_IN_FLIGHT = 64;
    /** How often a stopped line's exit looks along the line again to see whether the idle machine was fixed. */
    private static final int STALL_CHECK = 40;
    /** The side lamps of a stopped line's exit flash on and off this many ticks each. */
    private static final int FLASH = 10;

    /**
     * A finished item waiting to leave with the rest of its batch.
     *
     * @param ready true once its batch is complete, so it may be packed
     */
    private record Outgoing(ItemStack item, String address, List<String> choices, boolean ready) {
    }

    /** On a Saw exit: a batch the feeding packager put into the Saw, and how many of its items are still to come. */
    /**
     * On a line's exit: one item its entry put on the belt, as it was then, with the choices of its package. The exit
     * takes these in order as the items come off the line (belts keep order).
     */
    private record Flight(ItemStack item, List<String> choices) {
    }

    private record Expected(int remaining, List<String> choices) {
    }

    /**
     * The automatic address of the step this station serves; empty until a player assigns it. The address the station
     * actually uses comes from {@link #effectiveStation()}, which applies the linked Address Book.
     */
    private String stationAddress = "";
    /** On a line's entry: the id of its line in the Address Book; 0 for none. Its address is the line's name. */
    private int lineId;
    /** On a line's entry: its exit packager; on a line's exit: its entry packager. */
    @Nullable
    private BlockPos partner;
    /** On a line's exit: the id of its line in the Address Book; 0 for none. */
    private int exitLineId;
    /** On a line's exit: the items on their way along the line, oldest first. */
    private final ArrayDeque<Flight> inFlight = new ArrayDeque<>();
    /**
     * On a line's exit: an item that came off the line unchanged (a machine did nothing, e.g. an empty Deployer); it
     * stays at the end of the line, and the exit stops, until the machine for {@link #stalledStep} is back.
     */
    private ItemStack stalledItem = ItemStack.EMPTY;
    /** The automatic address of the step that was not done to {@link #stalledItem}. */
    private String stalledStep = "";
    private long lastStallCheck;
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
    /** The items of the package being worked through, waiting for their turn at the machine. */
    private final ItemStackHandler queue = new ItemStackHandler(PackageItem.SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /** Finished items waiting for the rest of their batch, then packed by address. */
    private final List<Outgoing> outgoing = new ArrayList<>();
    /** On a Saw exit: the batches put into the Saw, oldest first. */
    private final List<Expected> expected = new ArrayList<>();
    /** On a start station: how many base items go into one package. */
    private int batchSize = 1;
    /** On a start station: never send a batch that is not full (unless {@link #sendPartial} is asked once). */
    private boolean fullBatches;
    /** On a start station with {@link #fullBatches}: send the next batch even if it is not full (the screen's button). */
    private boolean sendPartial;
    private int lastStock = -1;
    private long stockChanged;
    private long lastArrival;
    /** True while the machine does not take the next item from the queue. */
    private boolean feedRefused;
    /**
     * On a packager that catches items: the recipes of incomplete items seen coming (in the Saw, on the belt, caught),
     * newest last, so a finished item that comes out of the line is told from scrap.
     */
    private final LinkedHashSet<ResourceLocation> recentRecipes = new LinkedHashSet<>();
    /** An item a Saw or belt tried to hand over that the packager could not route, and when. */
    private ItemStack refusedCatch = ItemStack.EMPTY;
    private long refusedAt = Long.MIN_VALUE;

    public AssemblyPackagerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.add(new DirectBeltInputBehaviour(this).setInsertionHandler(this::catchItem));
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
        BookTable.Line line = entryLine();
        if (line != null) {
            return io.github.iscram12.modularassembly.naming.Tokens.fit(line.name());
        }
        if (stationAddress.isEmpty()) {
            return "";
        }
        String address = resolver().fromAutomatic(stationAddress);
        if (RecipeKeys.isKey(address) && level != null) {
            // A recipe's step whose own address the book no longer has: the step's normal address.
            address = RecipeKeys.parse(address)
                .flatMap(key -> level.getRecipeManager().byKey(key.recipe())
                    .map(holder -> holder.value() instanceof SequencedAssemblyRecipe recipe
                        && key.index() < recipe.getSequence().size()
                        ? resolver().stepAddress(StepNamers.name(recipe.getSequence().get(key.index()))) : null))
                .orElse("");
        }
        return address;
    }

    /** The table of the Address Book this packager uses, if any. Works on both sides. */
    @Nullable
    public BookTable bookTable() {
        return AddressBooks.lookup(level, bookId);
    }

        /** The line this packager is the entry of, if its book still has it. Works on both sides. */
    @Nullable
    public BookTable.Line entryLine() {
        if (lineId == 0) {
            return null;
        }
        BookTable book = AddressBooks.lookup(level, bookId);
        return book != null ? book.line(lineId) : null;
    }

    /** The line this packager is the exit of, if its book still has it. Works on both sides. */
    @Nullable
    public BookTable.Line exitLine() {
        if (exitLineId == 0) {
            return null;
        }
        BookTable book = AddressBooks.lookup(level, bookId);
        return book != null ? book.line(exitLineId) : null;
    }

    /** Whether this packager serves a step: a step address set, or the entry of a line. */
    public boolean hasStation() {
        return !stationAddress.isEmpty() || lineId != 0;
    }

    /** The block in front of this packager that it works on. */
    public BlockPos targetPosition() {
        return targetPos();
    }

    /**
     * Makes this packager the entry of a line of the given book: it takes the line's packages (its Frogport gets the
     * line's name) and puts their items on the belt in front of it. Any step or exit role it had goes.
     */
    public void makeLineEntry(UUID book, int line) {
        String previous = effectiveStation();
        bookId = book;
        lineId = line;
        exitLineId = 0;
        partner = null;
        stationAddress = "";
        startRecipe = null;
        lastIgnored = ItemStack.EMPTY;
        notifyUpdate();
        if (level != null && !level.isClientSide()
            && level.getBlockEntity(worldPosition.above()) instanceof FrogportBlockEntity port
            && (previous.equals(port.addressFilter) || port.addressFilter == null || port.addressFilter.isBlank()
            || port.addressFilter.equals(frogportGiven))) {
            setFrogportAddress(port, effectiveStation());
            frogportGiven = effectiveStation();
        }
    }

    /** On a line's entry: remembers its exit, which is told how many items each package brings. */
    public void pairExit(BlockPos exit) {
        partner = exit;
        notifyUpdate();
    }

    /** Makes this packager the exit of a line: it catches the line's items and sends them on. */
    public void makeLineExit(UUID book, int line, BlockPos entry) {
        String previous = effectiveStation();
        bookId = book;
        exitLineId = line;
        lineId = 0;
        partner = entry;
        stationAddress = "";
        startRecipe = null;
        expected.clear();
        inFlight.clear();
        stalledItem = ItemStack.EMPTY;
        notifyUpdate();
        releaseFrogport(previous);
    }

    /** The exit this entry is paired with, if it is still there and still paired back. */
    @Nullable
    private AssemblyPackagerBlockEntity pairedExit() {
        if (lineId == 0 || partner == null || level == null) {
            return null;
        }
        return level.getBlockEntity(partner) instanceof AssemblyPackagerBlockEntity exit && exit.exitLineId == lineId
            && worldPosition.equals(exit.partner) ? exit : null;
    }

    /** Links this packager to an Address Book; the book is not used up. */
    public void linkBook(@Nullable UUID id) {
        if (java.util.Objects.equals(id, bookId)) {
            return;
        }
        String previous = effectiveStation();
        bookId = id;
        // Line ids belong to a book: a different book (or none) ends the line roles.
        lineId = 0;
        exitLineId = 0;
        partner = null;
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

    /** On a start station: how many base items go into one package. */
    public int getBatchSize() {
        return batchSize;
    }

    /** On a start station: whether it waits for full batches instead of sending what it has after a moment. */
    public boolean isFullBatches() {
        return fullBatches;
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
        configure(address, null, List.of(), batchSize, fullBatches);
    }

    /**
     * Applies what the player chose in the screen: a start recipe makes this a start station (and drops the step
     * address), otherwise it is a station for the given step, or unset when the step is empty.
     */
    public void configure(String station, @Nullable ResourceLocation start, List<String> newStartChoices,
                          int newBatchSize, boolean newFullBatches) {
        String previousStation = effectiveStation();
        fullBatches = start != null && newFullBatches;
        sendPartial = false;
        startRecipe = start;
        startChoices = start != null ? List.copyOf(newStartChoices) : List.of();
        batchSize = Math.max(1, Math.min(MAX_BATCH, newBatchSize));
        lastStock = -1;
        stationAddress = start != null ? "" : station;
        if (start != null || !station.isEmpty()) {
            lineId = 0;
            exitLineId = 0;
            partner = null;
        }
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
        if (level == null || level.isClientSide() || !hasStation() || startRecipe != null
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

    /** A Saw next to this packager that pushes its cut items straight into it (no Depot between). */
    @Nullable
    public SawBlockEntity catchingSaw() {
        if (level == null) {
            return null;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getBlockEntity(worldPosition.relative(side)) instanceof SawBlockEntity saw
                && saw.getBlockState().getValue(BlockStateProperties.FACING) == Direction.UP
                && sawExit(saw).equals(worldPosition)) {
                return saw;
            }
        }
        return null;
    }

    /** The controller of a belt whose end hands its items into this packager, if any. */
    @Nullable
    public BeltBlockEntity feedingBelt() {
        if (level == null) {
            return null;
        }
        for (Direction side : Direction.values()) {
            if (side == Direction.UP) {
                continue;
            }
            BeltBlockEntity controller = BeltHelper.getControllerBE(level, worldPosition.relative(side));
            if (controller != null && beltEnd(controller).equals(worldPosition)) {
                return controller;
            }
        }
        return null;
    }

    /** The position a belt hands its items to at its end, in the direction it runs. */
    private static BlockPos beltEnd(BeltBlockEntity controller) {
        boolean positive = controller.getDirectionAwareBeltMovementSpeed() > 0;
        return BeltHelper.getPositionForOffset(controller, positive ? controller.beltLength : -1);
    }

    /** Whether this packager's target is a belt (the entry of a line). */
    private boolean targetIsBelt() {
        return level != null && level.getBlockEntity(targetPos()) instanceof BeltBlockEntity;
    }

    /** Whether the belt in front of this packager runs into it, so items put on it would come straight back. */
    private boolean targetBeltRunsBack() {
        if (level == null || !(level.getBlockEntity(targetPos()) instanceof BeltBlockEntity segment)) {
            return false;
        }
        BeltBlockEntity controller = segment.getControllerBE();
        return controller != null && controller.getSpeed() != 0 && beltEnd(controller).equals(worldPosition);
    }

    /**
     * Whether this packager only catches items and sends them on: no step is set, and a Saw or a belt end hands it
     * items. Its target, if any, is not part of the station.
     */
    public boolean catchOnly() {
        return !hasStation() && startRecipe == null && feedingSaw() == null
            && (exitLineId != 0 || catchingSaw() != null || feedingBelt() != null);
    }

    private Role role(RecipeManager recipes, boolean exit) {
        return role(recipes, exit, true);
    }

    /**
     * @param sawSteps for an exit: whether a Saw's steps count as done here (the last-step fallback for finished
     *                 items); not for the end of a belt, whose machines this packager does not know
     */
    private Role role(RecipeManager recipes, boolean exit, boolean sawSteps) {
        AddressResolver resolver = resolver();
        if (!exit) {
            return Role.station(effectiveStation(), resolver).withChoices(choices);
        }
        Set<String> addresses = new HashSet<>();
        if (sawSteps) {
            for (String automatic : StationAssignment.candidates(recipes, AllBlocks.MECHANICAL_SAW.asStack())) {
                addresses.add(resolver.fromAutomatic(automatic));
            }
        }
        if (hasStation()) {
            addresses.add(effectiveStation());
        }
        return new Role(addresses, true, resolver, choices);
    }

    private String label(boolean exit) {
        if (exit) {
            BookTable.Line line = exitLine();
            if (line != null) {
                return "Exit of line " + line.name();
            }
            return feedingBelt() != null && catchingSaw() == null && feedingSaw() == null ? "Line exit" : "Saw exit";
        }
        BookTable.Line line = entryLine();
        return line != null ? "Entry of line " + line.name() : "Station " + effectiveStation();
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
        if (lineId != 0 && entryLine() == null) {
            setStatus(Component.translatable("create_modular_assembly.role.line_missing").withStyle(ChatFormatting.GOLD));
            return;
        }
        SawBlockEntity saw = feedingSaw();
        boolean catchOnly = saw == null && catchOnly();
        if (saw == null && !hasStation() && !catchOnly) {
            setStatus(Component.translatable("create_modular_assembly.station.none").withStyle(ChatFormatting.GOLD));
            return;
        }
        route(idle, saw, catchOnly);
        if (stalled() && level.getGameTime() - refusedAt > CATCH_SETTLE * 2) {
            // The item was taken off the belt: nothing holds the line any more.
            stalledItem = ItemStack.EMPTY;
            stalledStep = "";
            setChanged();
        }
        setStatus(stationStatus(saw, catchOnly));
        if (stalled()) {
            flashLamps();
        }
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

    /** The screen's "send now" button: a start station waiting for a full batch sends what it has once. */
    public void requestPartialBatch() {
        if (startRecipe != null) {
            sendPartial = true;
        }
    }

    /**
     * Sends base items to the recipe's first step, a batch of {@link #batchSize} per package, about one package a
     * second, while there are base items in the storage behind it. When fewer are there than a batch, it waits until
     * the storage stops filling up for a moment and then sends what it has; with {@link #fullBatches} it waits until
     * the batch is full, or until {@link #requestPartialBatch} asks once. A redstone signal pauses it.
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
        String firstStep = resolver().stepAddress(StationRouter.pick(recipe.getSequence().getFirst(), startChoices),
            startRecipe, 0);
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
        long now = level.getGameTime();
        if (total != lastStock) {
            lastStock = total;
            stockChanged = now;
        }
        int amount = Math.min(batchSize, total);
        if (total == 0) {
            sendPartial = false;
        }
        // A batch that is not full yet waits while the storage still fills up (or, for full batches only, until it
        // is full or the screen's button asks for it once).
        boolean partial = amount > 0 && amount < batchSize;
        boolean waitingFull = partial && fullBatches && !sendPartial;
        boolean filling = waitingFull || partial && !fullBatches && now - stockChanged < PARTIAL_BATCH_WAIT;
        boolean paused = getBlockState().getValue(PackagerBlock.POWERED);
        if (paused) {
            setStatus(Component.translatable("create_modular_assembly.start.paused").withStyle(ChatFormatting.GOLD));
        } else if (total == 0) {
            setStatus(Component.translatable("create_modular_assembly.start.out_of", baseName(base))
                .withStyle(ChatFormatting.GOLD));
        } else {
            Component name = inventory.getStackInSlot(firstSlot).getHoverName();
            setStatus((waitingFull ? Component.translatable("create_modular_assembly.start.waiting_full", total,
                batchSize, name)
                : filling ? Component.translatable("create_modular_assembly.start.filling", total, batchSize, name)
                : batchSize > 1 ? Component.translatable("create_modular_assembly.start.sending_batch", total, name,
                batchSize, firstStep)
                : Component.translatable("create_modular_assembly.start.sending", total, name, firstStep))
                .withStyle(ChatFormatting.GRAY));
        }
        if (!idle || paused || amount == 0 || filling) {
            return;
        }
        List<ItemStack> items = takeBase(inventory, base, amount, true);
        if (items.isEmpty()) {
            return;
        }
        String address = finalAddress(items.getFirst().copyWithCount(amount), AssemblyRouteEvent.Kind.START, firstStep);
        if (address == null) {
            return;
        }
        items = takeBase(inventory, base, amount, false);
        lastStock = total - count(items);
        stockChanged = now;
        sendPartial = false;
        send(items, address, startChoices, "Start " + startRecipe);
    }

    /** Takes up to {@code amount} base items from the storage, merged into as few stacks as they go. */
    private static List<ItemStack> takeBase(IItemHandler inventory, Ingredient base, int amount, boolean simulate) {
        List<ItemStack> taken = new ArrayList<>();
        int left = amount;
        for (int slot = 0; slot < inventory.getSlots() && left > 0; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty() || !base.test(stack)) {
                continue;
            }
            ItemStack item = inventory.extractItem(slot, Math.min(left, stack.getCount()), simulate);
            if (!item.isEmpty()) {
                left -= item.getCount();
                merge(taken, item);
            }
        }
        return taken;
    }

    /** Adds a stack to a list, topping up an equal stack first. */
    private static void merge(List<ItemStack> stacks, ItemStack item) {
        ItemStack rest = item.copy();
        for (ItemStack stack : stacks) {
            if (!rest.isEmpty() && ItemStack.isSameItemSameComponents(stack, rest)
                && stack.getCount() < stack.getMaxStackSize()) {
                int moved = Math.min(rest.getCount(), stack.getMaxStackSize() - stack.getCount());
                stack.grow(moved);
                rest.shrink(moved);
            }
        }
        if (!rest.isEmpty()) {
            stacks.add(rest);
        }
    }

    private static int count(List<ItemStack> stacks) {
        return stacks.stream().mapToInt(ItemStack::getCount).sum();
    }

    private static Component baseName(Ingredient base) {
        ItemStack[] items = base.getItems();
        return items.length > 0 ? items[0].getHoverName()
            : Component.translatable("create_modular_assembly.start.base_items");
    }

    // Stations

    /**
     * One look at the station: finished items move from the Depot to the outgoing list, the next item of the batch goes
     * onto the Depot, and a complete batch is packed, one package per address, when the packager is free. On an exit
     * the items come from a Saw or a belt instead ({@link #catchItem}); this only decides when their batch may leave.
     */
    private void route(boolean mayPack, @Nullable SawBlockEntity saw, boolean catchOnly) {
        IItemHandler target = targetInventory.getInventory();
        boolean hasTarget = target != null && !(target instanceof PackagerItemHandler);
        if (!hasTarget && !catchOnly) {
            return;
        }
        // An exit that only catches items ignores whatever is in front of it.
        IItemHandler inventory = catchOnly || !hasTarget ? NOTHING : target;
        RecipeManager recipes = level.getRecipeManager();
        boolean exit = saw != null || catchOnly;
        if (exit) {
            // An exit never sees the package; the packager feeding the Saw told it the batch's choices.
            List<String> batchChoices = expected.isEmpty() ? List.of() : expected.getFirst().choices();
            if (!batchChoices.equals(choices)) {
                choices = batchChoices;
                setChanged();
            }
        }
        Role role = role(recipes, saw != null);
        String label = label(exit);
        boolean sawEmpty = true;
        SawBlockEntity watched = saw != null ? saw : catchingSaw();
        if (watched != null) {
            // The item in the Saw is the next one to come out; its recipe tells its finished product from scrap.
            IItemHandler sawInventory = level.getCapability(Capabilities.ItemHandler.BLOCK, watched.getBlockPos(),
                Direction.UP);
            if (sawInventory != null) {
                for (int slot = 0; slot < sawInventory.getSlots(); slot++) {
                    ItemStack stack = sawInventory.getStackInSlot(slot);
                    if (!stack.isEmpty()) {
                        sawEmpty = false;
                        noteRecipe(StationRouter.recipeOnArrival(recipes, role, stack));
                    }
                }
            }
        }
        BeltBlockEntity belt = feedingBelt();
        boolean beltEmpty = true;
        if (belt != null) {
            // Items still on the belt tell which recipes the line works on.
            for (TransportedItemStack transported : belt.getInventory().getTransportedItems()) {
                beltEmpty = false;
                noteRecipe(StationRouter.recipeOnArrival(recipes, role, transported.stack));
            }
        }
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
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
            if (route.action() != Action.SEND || route.address() == null) {
                continue;
            }
            ItemStack item = inventory.extractItem(slot, stack.getCount(), true);
            if (item.isEmpty()) {
                continue;
            }
            String address = finalAddress(item, route.kind() != null ? route.kind() : AssemblyRouteEvent.Kind.STEP,
                route.address());
            if (address == null) {
                continue;
            }
            item = inventory.extractItem(slot, item.getCount(), false);
            outgoing.add(new Outgoing(item, address, choices, false));
            setChanged();
            if (exit) {
                arrived(item.getCount());
            }
        }
        if (!exit) {
            feed(inventory, recipes, role);
        }
        boolean holding = !isEmpty(inventory) || !isEmpty(queue);
        long since = level.getGameTime() - lastArrival;
        if (exit) {
            if (expected.isEmpty()) {
                // Nobody said how many items to expect: a Saw's items leave right away, a belt's once it is empty.
                if (belt == null || (beltEmpty && since > CATCH_SETTLE) || since > EXIT_TIMEOUT) {
                    markReady();
                }
            } else if (sawEmpty && beltEmpty && !holding && hasUnready()
                && since > (belt != null || exitLineId != 0 ? LINE_TIMEOUT : EXIT_TIMEOUT)) {
                // The rest of the batch is not coming (taken out by hand, or the machine refused it): send what came.
                if (MAConfig.LOG_ROUTES.get()) {
                    ModularAssembly.LOGGER.info("{} at {}: {} item(s) of the batch did not come out; sending the rest",
                        label, worldPosition.toShortString(), expected.getFirst().remaining());
                }
                expected.removeFirst();
                markReady();
            }
        } else if (!holding) {
            markReady();
        }
        if (mayPack) {
            flush(label);
        }
        if (mayPack && !holding && outgoing.isEmpty() && expected.isEmpty()
            && (lastRecipe != null || !lastIgnored.isEmpty() || placed != null || !choices.isEmpty())) {
            lastRecipe = null;
            lastIgnored = ItemStack.EMPTY;
            placed = null;
            choices = List.of();
            setChanged();
        }
    }

    /** What an exit that ignores its target looks at: nothing. */
    private static final IItemHandler NOTHING = new ItemStackHandler(0);

    /**
     * Takes an item a Saw or the end of a belt hands to this packager and lines it up to leave with its batch,
     * addressed by its progress like on an exit: to its next step (also when that is this packager's own step), to
     * output or scrap once finished. An item it cannot route stays where it is, so the line stops and the status says
     * why. A start station catches nothing.
     */
    private ItemStack catchItem(TransportedItemStack transported, Direction side, boolean simulate) {
        ItemStack stack = transported.stack;
        if (level == null || level.isClientSide() || startRecipe != null || stack.isEmpty()
            || outgoing.size() >= MAX_CAUGHT) {
            return stack;
        }
        RecipeManager recipes = level.getRecipeManager();
        boolean fromSaw = feedingSaw() != null || catchingSaw() != null;
        List<String> batchChoices = expected.isEmpty() ? choices : expected.getFirst().choices();
        Flight flight = exitLineId != 0 ? matchFlight(recipes, stack) : null;
        String retryStep = null;
        if (flight != null) {
            batchChoices = flight.choices();
            if (ItemStack.isSameItemSameComponents(flight.item(), stack)) {
                // It came off the line as it went on: a machine did nothing. Stop here instead of sending it round,
                // until the machine is back; then it goes round again to the step it missed.
                retryStep = stallResolved(recipes, stack, flight);
                if (retryStep == null) {
                    return stack;
                }
            }
        }
        Role role = role(recipes, true, fromSaw).withChoices(batchChoices);
        List<ResourceLocation> known = new ArrayList<>(recentRecipes);
        java.util.Collections.reverse(known);
        Route route = StationRouter.route(recipes, level.registryAccess(), role, known, stack);
        if (retryStep != null && !retryStep.isEmpty()) {
            // A base item has no progress to route by; send it straight back to the line whose step it missed.
            BookTable.Line line = exitLine();
            route = new Route(Action.SEND, line != null ? io.github.iscram12.modularassembly.naming.Tokens.fit(line.name())
                : resolver().fromAutomatic(retryStep), route.recipe(), AssemblyRouteEvent.Kind.STEP);
        }
        if (route.action() != Action.SEND || route.address() == null) {
            if (!simulate) {
                refusedAt = level.getGameTime();
                if (!ItemStack.isSameItemSameComponents(refusedCatch, stack)) {
                    refusedCatch = stack.copyWithCount(1);
                    noteIgnored(stack, label(true));
                }
            }
            return stack;
        }
        if (simulate) {
            return ItemStack.EMPTY;
        }
        String address = finalAddress(stack, route.kind() != null ? route.kind() : AssemblyRouteEvent.Kind.STEP,
            route.address());
        if (address == null) {
            return stack;
        }
        noteRecipe(route.recipe());
        refusedCatch = ItemStack.EMPTY;
        if (flight != null) {
            consumeFlight(flight, stack.getCount());
        }
        outgoing.add(new Outgoing(stack.copy(), address, batchChoices, false));
        arrived(stack.getCount());
        setChanged();
        return ItemStack.EMPTY;
    }

    /** On a line's exit: the entry put this item on the belt. */
    private void launched(ItemStack item, List<String> itemChoices) {
        if (inFlight.size() >= MAX_IN_FLIGHT) {
            inFlight.removeFirst();
        }
        inFlight.addLast(new Flight(item.copy(), List.copyOf(itemChoices)));
        setChanged();
    }

    /**
     * The flight an item coming off the line belongs to: the oldest one, since belts keep order; for an incomplete item
     * the oldest one of its recipe, dropping older flights of other recipes (taken off the belt by hand).
     */
    @Nullable
    private Flight matchFlight(RecipeManager recipes, ItemStack stack) {
        if (inFlight.isEmpty()) {
            return null;
        }
        ResourceLocation recipe = StepReader.next(recipes, stack).map(AssemblyStep::recipeId).orElse(null);
        if (recipe == null) {
            return inFlight.getFirst();
        }
        for (Flight flight : inFlight) {
            ResourceLocation flightRecipe = StepReader.next(recipes, flight.item()).map(AssemblyStep::recipeId)
                .orElseGet(() -> StepReader.firstSteps(recipes, flight.item()).stream().map(AssemblyStep::recipeId)
                    .filter(recipe::equals).findFirst().orElse(null));
            if (recipe.equals(flightRecipe)) {
                while (inFlight.getFirst() != flight) {
                    inFlight.removeFirst();
                }
                return flight;
            }
        }
        return inFlight.getFirst();
    }

    private void consumeFlight(Flight flight, int count) {
        if (inFlight.peekFirst() != flight) {
            return;
        }
        inFlight.removeFirst();
        if (flight.item().getCount() > count) {
            inFlight.addFirst(new Flight(flight.item().copyWithCount(flight.item().getCount() - count), flight.choices()));
        }
        setChanged();
    }

    /**
     * For an item that came off the line unchanged: notes the stop the first time, and every {@value #STALL_CHECK}
     * ticks looks along the line again; once a machine does the item's next step (a Deployer was given the right item,
     * a Spout the right fluid), the stop ends: returns the step the item missed, so it goes round again. Null while
     * stopped.
     */
    @Nullable
    private String stallResolved(RecipeManager recipes, ItemStack stack, Flight flight) {
        long now = level.getGameTime();
        refusedAt = now;
        if (!ItemStack.isSameItemSameComponents(stalledItem, stack)) {
            stalledItem = stack.copyWithCount(1);
            stalledStep = StepReader.next(recipes, stack)
                .map(step -> Addresses.AUTOMATIC.stepAddress(StationRouter.pick(step.next(), flight.choices())))
                .orElseGet(() -> StepReader.firstSteps(recipes, stack).stream().findFirst()
                    .map(step -> Addresses.AUTOMATIC.stepAddress(StationRouter.pick(step.next(), flight.choices())))
                    .orElse(""));
            lastStallCheck = now;
            setChanged();
            if (MAConfig.LOG_ROUTES.get()) {
                ModularAssembly.LOGGER.info("{} at {}: {} came off the line unchanged ({} not done); the line stops",
                    label(true), worldPosition.toShortString(), stack.getHoverName().getString(), stalledStep);
            }
            return null;
        }
        if (now - lastStallCheck < STALL_CHECK) {
            return null;
        }
        lastStallCheck = now;
        if (!(level.getBlockEntity(partner) instanceof AssemblyPackagerBlockEntity entry)
            || !io.github.iscram12.modularassembly.book.LinePairing.detectSteps(level, entry).contains(stalledStep)) {
            return null;
        }
        if (MAConfig.LOG_ROUTES.get()) {
            ModularAssembly.LOGGER.info("{} at {}: a machine for {} is back; the line goes on", label(true),
                worldPosition.toShortString(), stalledStep);
        }
        String step = stalledStep;
        stalledItem = ItemStack.EMPTY;
        stalledStep = "";
        setChanged();
        return step;
    }

    /** Whether this line's exit has stopped because an item came off the line unchanged. */
    public boolean stalled() {
        return !stalledItem.isEmpty();
    }

    /** Puts the next queued item on the Depot (or into the Saw) once the one before it has left. */
    private void feed(IItemHandler inventory, RecipeManager recipes, Role role) {
        if (isEmpty(queue) || !isEmpty(inventory)) {
            feedRefused = false;
            return;
        }
        for (int slot = 0; slot < queue.getSlots(); slot++) {
            ItemStack next = queue.extractItem(slot, 1, true);
            if (next.isEmpty()) {
                continue;
            }
            if (!ItemHandlerHelper.insertItem(inventory, next, true).isEmpty()) {
                // A belt takes the next item once the one before has moved on; that is no refusal.
                feedRefused = !targetIsBelt();
                return;
            }
            feedRefused = false;
            next = queue.extractItem(slot, 1, false);
            ItemHandlerHelper.insertItem(inventory, next, false);
            AssemblyPackagerBlockEntity exit = targetIsBelt() ? pairedExit() : null;
            if (exit != null) {
                exit.launched(next, choices);
            }
            // Noted now: a fast machine can finish the item before the station looks again.
            noteRecipe(StationRouter.recipeOnArrival(recipes, role, next));
            notePlaced(recipes, role, next);
            return;
        }
    }

    /** On a Saw exit: counts items of the expected batch as they come out; a complete batch may leave. */
    private void arrived(int count) {
        lastArrival = level.getGameTime();
        if (expected.isEmpty()) {
            return;
        }
        Expected head = expected.removeFirst();
        if (head.remaining() > count) {
            expected.addFirst(new Expected(head.remaining() - count, head.choices()));
        } else {
            markReady();
        }
        setChanged();
    }

    /**
     * On a Saw exit: the packager feeding the Saw has taken a package of {@code count} items. They come out one by one
     * and leave together, with the package's choices.
     */
    void expectBatch(int count, List<String> batchChoices) {
        if (count <= 0) {
            return;
        }
        if (expected.size() >= MAX_EXPECTED) {
            expected.removeFirst();
        }
        expected.add(new Expected(count, List.copyOf(batchChoices)));
        lastArrival = level.getGameTime();
        setChanged();
    }

    /** The exit packager of the cutting station whose Saw this packager feeds, if there is one. */
    @Nullable
    private AssemblyPackagerBlockEntity sawExitPackager() {
        if (!(level.getBlockEntity(targetPos()) instanceof SawBlockEntity saw)) {
            return null;
        }
        BlockPos depot = sawExit(saw);
        if (depot.equals(worldPosition)) {
            return this;
        }
        if (level.getBlockEntity(depot) instanceof AssemblyPackagerBlockEntity direct) {
            return direct;
        }
        for (Direction side : Direction.values()) {
            if (level.getBlockEntity(depot.relative(side)) instanceof AssemblyPackagerBlockEntity exit
                && exit.targetPos().equals(depot) && exit.feedingSaw() == saw) {
                return exit;
            }
        }
        return null;
    }

    private boolean hasUnready() {
        return outgoing.stream().anyMatch(entry -> !entry.ready());
    }

    private void markReady() {
        if (!hasUnready()) {
            return;
        }
        outgoing.replaceAll(entry -> new Outgoing(entry.item(), entry.address(), entry.choices(), true));
        setChanged();
    }

    /** Packs the ready items for one address (and the same choices) into a package and sends it. */
    private void flush(String label) {
        Outgoing first = outgoing.stream().filter(Outgoing::ready).findFirst().orElse(null);
        if (first == null) {
            return;
        }
        List<ItemStack> items = new ArrayList<>();
        for (Iterator<Outgoing> it = outgoing.iterator(); it.hasNext(); ) {
            Outgoing entry = it.next();
            if (!entry.ready() || !entry.address().equals(first.address()) || !entry.choices().equals(first.choices())) {
                continue;
            }
            List<ItemStack> trial = new ArrayList<>(items.size() + 1);
            items.forEach(stack -> trial.add(stack.copy()));
            merge(trial, entry.item());
            if (trial.size() > PackageItem.SLOTS) {
                break;
            }
            items = trial;
            it.remove();
        }
        setChanged();
        send(items, first.address(), first.choices(), label);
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
        if (recipe == null) {
            return;
        }
        if (!recipe.equals(lastRecipe)) {
            lastRecipe = recipe;
            setChanged();
        }
        if (recentRecipes.isEmpty() || !recipe.equals(recentRecipes.getLast())) {
            recentRecipes.remove(recipe);
            recentRecipes.add(recipe);
            while (recentRecipes.size() > MAX_RECENT_RECIPES) {
                recentRecipes.removeFirst();
            }
            setChanged();
        }
    }

    private void send(List<ItemStack> items, String address, List<String> itemChoices, String label) {
        if (items.isEmpty()) {
            return;
        }
        ItemStack box = PackageItem.containing(items);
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
                describe(items).getString(), address);
        }
    }

    /** "Incomplete Precision Mechanism", or "3 x Incomplete Precision Mechanism", or several such, comma-separated. */
    private static Component describe(List<ItemStack> items) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, Component> names = new LinkedHashMap<>();
        for (ItemStack stack : items) {
            String key = stack.getHoverName().getString();
            counts.merge(key, stack.getCount(), Integer::sum);
            names.putIfAbsent(key, stack.getHoverName());
        }
        net.minecraft.network.chat.MutableComponent text = Component.empty();
        boolean first = true;
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            if (!first) {
                text.append(", ");
            }
            first = false;
            text.append(entry.getValue() > 1
                ? Component.translatable("create_modular_assembly.station.count", entry.getValue(), names.get(entry.getKey()))
                : names.get(entry.getKey()));
        }
        return text;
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
     * Takes a package only while the station is empty: nothing at the machine, nothing queued, nothing waiting to
     * leave. Its items go into the packager's queue and from there onto the Depot one at a time. The exit of a cutting
     * station and a start station never take packages: there is no machine behind them. A packager feeding a Saw tells
     * the exit behind the Saw how many items to expect.
     */
    @Override
    public boolean unwrapBox(ItemStack box, boolean simulate) {
        if (startRecipe != null || animationTicks > 0 || level == null || feedingSaw() != null || catchOnly()
            || targetBeltRunsBack() || (lineId != 0 && entryLine() == null)) {
            return false;
        }
        IItemHandler inventory = targetInventory.getInventory();
        if (inventory == null || inventory instanceof PackagerItemHandler || !isEmpty(inventory) || !isEmpty(queue)
            || !outgoing.isEmpty()) {
            return false;
        }
        List<ItemStack> items = ItemHelper.getNonEmptyStacks(PackageItem.getContents(box));
        if (items.isEmpty() || simulate) {
            return true;
        }
        for (ItemStack item : items) {
            ItemStack left = ItemHandlerHelper.insertItem(queue, item.copy(), false);
            if (!left.isEmpty()) {
                // A package has as many slots as the queue, so this does not happen; never lose items if it does.
                Block.popResource(level, worldPosition.above(), left);
            }
        }
        // Whatever arrives now starts a new round. Its recipe is noted right away: a fast machine can finish the item
        // while the packager is still closing, and the finished product only tells output from scrap through it.
        lastRecipe = null;
        lastIgnored = ItemStack.EMPTY;
        placed = null;
        feedRefused = false;
        choices = List.copyOf(box.getOrDefault(MADataComponents.CHOICES.get(), List.of()));
        Role role = Role.station(effectiveStation(), resolver()).withChoices(choices);
        for (ItemStack item : items) {
            lastRecipe = StationRouter.recipeOnArrival(level.getRecipeManager(), role, item);
            if (lastRecipe != null) {
                placed = new ProgressRepair.Placed(lastRecipe, item.copyWithCount(1));
                break;
            }
        }
        AssemblyPackagerBlockEntity exit = pairedExit();
        if (exit == null) {
            exit = sawExitPackager();
        }
        if (exit != null && exit != this) {
            exit.expectBatch(count(items), choices);
        }
        // What Create's own unwrapBox does once the items are out: the inward animation and the computer event.
        computerBehaviour.prepareComputerEvent(new PackageEvent(box, "package_received"));
        previouslyUnwrapped = box;
        animationInward = true;
        animationTicks = CYCLE;
        notifyUpdate();
        return true;
    }

    @Override
    public void destroy() {
        super.destroy();
        ItemHelper.dropContents(level, worldPosition, queue);
        for (Outgoing entry : outgoing) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                entry.item().copy());
        }
        outgoing.clear();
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

    /** The side lamps of a stopped line's exit flash; the lens stays dark (its status is red). */
    private void flashLamps() {
        BlockState state = getBlockState();
        boolean on = (level.getGameTime() / FLASH) % 2 == 0;
        if (state.hasProperty(AssemblyPackagerBlock.RUNNING) && state.getValue(AssemblyPackagerBlock.RUNNING) != on) {
            level.setBlock(worldPosition, state.setValue(AssemblyPackagerBlock.RUNNING, on), Block.UPDATE_CLIENTS);
        }
    }

    private Component stationStatus(@Nullable SawBlockEntity saw, boolean catchOnly) {
        IItemHandler inventory = targetInventory.getInventory();
        if (catchOnly) {
            inventory = NOTHING;
        } else if (inventory == null || inventory instanceof PackagerItemHandler) {
            return Component.translatable("create_modular_assembly.station.no_inventory").withStyle(ChatFormatting.RED);
        }
        Component hint = saw == null && !catchOnly ? sawHint() : null;
        if (hint == null && !catchOnly && targetBeltRunsBack()) {
            hint = Component.translatable("create_modular_assembly.station.belt_runs_back").withStyle(ChatFormatting.RED);
        }
        if (hint != null) {
            return hint;
        }
        List<ItemStack> ready = outgoing.stream().filter(Outgoing::ready).map(Outgoing::item).toList();
        if (!ready.isEmpty()) {
            return Component.translatable("create_modular_assembly.station.sending", describe(ready),
                outgoing.stream().filter(Outgoing::ready).findFirst().get().address()).withStyle(ChatFormatting.GRAY);
        }
        if (stalled()) {
            return Component.translatable("create_modular_assembly.station.stalled", stalledItem.getHoverName(),
                stalledStep).withStyle(ChatFormatting.RED);
        }
        if (!refusedCatch.isEmpty() && level.getGameTime() - refusedAt <= CATCH_SETTLE) {
            return Component.translatable("create_modular_assembly.station.blocked", refusedCatch.getHoverName())
                .withStyle(ChatFormatting.RED);
        }
        if (catchOnly) {
            if (!expected.isEmpty()) {
                return Component.translatable("create_modular_assembly.station.saw_batch",
                    expected.getFirst().remaining()).withStyle(ChatFormatting.GRAY);
            }
            List<ItemStack> collected = outgoing.stream().map(Outgoing::item).toList();
            return (collected.isEmpty() ? Component.translatable("create_modular_assembly.station.line_idle")
                : Component.translatable("create_modular_assembly.station.collecting", describe(collected)))
                .withStyle(ChatFormatting.GRAY);
        }
        int queued = count(ItemHelper.getNonEmptyStacks(queue));
        if (feedRefused && isEmpty(inventory)) {
            ItemStack next = ItemHelper.getNonEmptyStacks(queue).stream().findFirst().orElse(ItemStack.EMPTY);
            return Component.translatable("create_modular_assembly.station.refused", next.getHoverName())
                .withStyle(ChatFormatting.RED);
        }
        if (saw != null && !expected.isEmpty() && isEmpty(inventory)) {
            return Component.translatable("create_modular_assembly.station.saw_batch", expected.getFirst().remaining())
                .withStyle(ChatFormatting.GRAY);
        }
        Component state = stateText(inventory, role(level.getRecipeManager(), saw != null));
        return queued > 0 ? Component.translatable("create_modular_assembly.station.queued", state, queued)
            .withStyle(state.getStyle()) : state;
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
        } else if (!sawExit(saw).equals(worldPosition)
            && !(level.getBlockEntity(sawExit(saw)) instanceof DepotBlockEntity)
            && !(level.getBlockEntity(sawExit(saw)) instanceof AssemblyPackagerBlockEntity)) {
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
                case STAY -> Component.translatable(targetIsBelt() ? "create_modular_assembly.station.on_belt"
                    : "create_modular_assembly.station.waiting", stack.getHoverName()).withStyle(ChatFormatting.GRAY);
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
        BookTable.Line entry = entryLine();
        if (entry != null) {
            return Component.translatable("create_modular_assembly.role.line_entry", entry.name());
        }
        if (lineId != 0) {
            return Component.translatable("create_modular_assembly.role.line_missing");
        }
        BookTable.Line exitOf = exitLine();
        if (exitOf != null) {
            return Component.translatable("create_modular_assembly.role.line_exit_of", exitOf.name());
        }
        if (catchOnly()) {
            return Component.translatable(catchingSaw() != null ? "create_modular_assembly.role.saw_exit"
                : "create_modular_assembly.role.line_exit");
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
        if (startRecipe != null) {
            tooltip.add(Component.literal(INDENT).append(Component.translatable(
                "create_modular_assembly.goggles.batch", batchSize).withStyle(ChatFormatting.GRAY)));
            if (fullBatches && batchSize > 1) {
                tooltip.add(Component.literal(INDENT).append(Component.translatable(
                    "create_modular_assembly.goggles.full_batches").withStyle(ChatFormatting.GRAY)));
            }
        }
        if (!lastSentAddress.isEmpty()) {
            tooltip.add(Component.literal(INDENT).append(Component.translatable(
                "create_modular_assembly.goggles.last_sent", lastSentAddress).withStyle(ChatFormatting.DARK_GRAY)));
        }
        if (partner != null && (lineId != 0 || exitLineId != 0)) {
            tooltip.add(Component.literal(INDENT).append(Component.translatable(lineId != 0
                ? "create_modular_assembly.goggles.exit_at" : "create_modular_assembly.goggles.entry_at",
                partner.toShortString()).withStyle(ChatFormatting.DARK_GRAY)));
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
        lineId = tag.getInt("LineId");
        inFlight.clear();
        ListTag flightTag = tag.getList("InFlight", Tag.TAG_COMPOUND);
        for (int i = 0; i < flightTag.size(); i++) {
            CompoundTag entry = flightTag.getCompound(i);
            ItemStack item = ItemStack.parseOptional(registries, entry.getCompound("Item"));
            if (!item.isEmpty()) {
                inFlight.add(new Flight(item, readStrings(entry.getList("Choices", Tag.TAG_STRING))));
            }
        }
        stalledItem = ItemStack.parseOptional(registries, tag.getCompound("StalledItem"));
        stalledStep = tag.getString("StalledStep");
        exitLineId = tag.getInt("ExitLineId");
        partner = net.minecraft.nbt.NbtUtils.readBlockPos(tag, "Partner").orElse(null);
        bookId = tag.hasUUID("Book") ? tag.getUUID("Book") : null;
        frogportGiven = tag.getString("FrogportGiven");
        startRecipe = tag.contains("StartRecipe") ? ResourceLocation.tryParse(tag.getString("StartRecipe")) : null;
        lastSentAddress = tag.getString("LastSentAddress");
        lastRecipe = tag.contains("LastRecipe") ? ResourceLocation.tryParse(tag.getString("LastRecipe")) : null;
        startChoices = readStrings(tag.getList("StartChoices", Tag.TAG_STRING));
        batchSize = tag.contains("BatchSize") ? Math.max(1, Math.min(MAX_BATCH, tag.getInt("BatchSize"))) : 1;
        fullBatches = tag.getBoolean("FullBatches");
        if (!clientPacket) {
            sendPartial = tag.getBoolean("SendPartial");
        }
        if (!clientPacket) {
            choices = readStrings(tag.getList("Choices", Tag.TAG_STRING));
            queue.deserializeNBT(registries, tag.getCompound("Queue"));
            outgoing.clear();
            ListTag outgoingTag = tag.getList("Outgoing", Tag.TAG_COMPOUND);
            for (int i = 0; i < outgoingTag.size(); i++) {
                CompoundTag entry = outgoingTag.getCompound(i);
                ItemStack item = ItemStack.parseOptional(registries, entry.getCompound("Item"));
                if (!item.isEmpty()) {
                    outgoing.add(new Outgoing(item, entry.getString("Address"),
                        readStrings(entry.getList("Choices", Tag.TAG_STRING)), entry.getBoolean("Ready")));
                }
            }
            expected.clear();
            ListTag expectedTag = tag.getList("Expected", Tag.TAG_COMPOUND);
            for (int i = 0; i < expectedTag.size(); i++) {
                CompoundTag entry = expectedTag.getCompound(i);
                expected.add(new Expected(entry.getInt("Remaining"), readStrings(entry.getList("Choices", Tag.TAG_STRING))));
            }
            recentRecipes.clear();
            ListTag recentTag = tag.getList("RecentRecipes", Tag.TAG_STRING);
            for (int i = 0; i < recentTag.size(); i++) {
                ResourceLocation recent = ResourceLocation.tryParse(recentTag.getString(i));
                if (recent != null) {
                    recentRecipes.add(recent);
                }
            }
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
        if (lineId != 0) {
            tag.putInt("LineId", lineId);
        }
        if (!inFlight.isEmpty()) {
            ListTag flightTag = new ListTag();
            for (Flight flight : inFlight) {
                CompoundTag entry = new CompoundTag();
                entry.put("Item", flight.item().save(registries));
                entry.put("Choices", writeStrings(flight.choices()));
                flightTag.add(entry);
            }
            tag.put("InFlight", flightTag);
        }
        if (!stalledItem.isEmpty()) {
            tag.put("StalledItem", stalledItem.save(registries));
            tag.putString("StalledStep", stalledStep);
        }
        if (exitLineId != 0) {
            tag.putInt("ExitLineId", exitLineId);
        }
        if (partner != null) {
            tag.put("Partner", net.minecraft.nbt.NbtUtils.writeBlockPos(partner));
        }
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
        if (batchSize != 1) {
            tag.putInt("BatchSize", batchSize);
        }
        if (fullBatches) {
            tag.putBoolean("FullBatches", true);
        }
        if (!clientPacket && sendPartial) {
            tag.putBoolean("SendPartial", true);
        }
        if (!clientPacket && !choices.isEmpty()) {
            tag.put("Choices", writeStrings(choices));
        }
        if (!clientPacket) {
            tag.put("Queue", queue.serializeNBT(registries));
            ListTag outgoingTag = new ListTag();
            for (Outgoing entry : outgoing) {
                CompoundTag entryTag = new CompoundTag();
                entryTag.put("Item", entry.item().save(registries));
                entryTag.putString("Address", entry.address());
                if (!entry.choices().isEmpty()) {
                    entryTag.put("Choices", writeStrings(entry.choices()));
                }
                entryTag.putBoolean("Ready", entry.ready());
                outgoingTag.add(entryTag);
            }
            if (!outgoingTag.isEmpty()) {
                tag.put("Outgoing", outgoingTag);
            }
            ListTag expectedTag = new ListTag();
            for (Expected entry : expected) {
                CompoundTag entryTag = new CompoundTag();
                entryTag.putInt("Remaining", entry.remaining());
                if (!entry.choices().isEmpty()) {
                    entryTag.put("Choices", writeStrings(entry.choices()));
                }
                expectedTag.add(entryTag);
            }
            if (!expectedTag.isEmpty()) {
                tag.put("Expected", expectedTag);
            }
            if (!recentRecipes.isEmpty()) {
                ListTag recentTag = new ListTag();
                recentRecipes.forEach(recent -> recentTag.add(StringTag.valueOf(recent.toString())));
                tag.put("RecentRecipes", recentTag);
            }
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
