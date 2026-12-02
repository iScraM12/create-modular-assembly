// Create: Modular Assembly - pairs a line's entry and exit packagers with an Address Book.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.book;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
import com.simibubi.create.content.fluids.spout.SpoutBlockEntity;
import io.github.iscram12.modularassembly.network.BookPayloads;
import io.github.iscram12.modularassembly.registry.MADataComponents;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlockEntity;
import io.github.iscram12.modularassembly.station.StationAssignment;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Pairing a line by hand: the Lines page of an Address Book arms the book for one line; the next packager clicked
 * becomes the line's entry (it takes the line's name as its address), the one after it the exit. Then the book follows
 * the line from the entry (belts, the machines over them, Saws in line) and ticks the steps of the machines it finds.
 */
public final class LinePairing {
    /** How far an exit may be from its entry. */
    public static final int MAX_DISTANCE = 64;
    private static final int MAX_WALK = 512;

    /**
     * @param lineId the line being paired
     * @param entry  the entry packager, once clicked
     */
    public record Armed(int lineId, Optional<BlockPos> entry) {
        public static final Codec<Armed> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("line").forGetter(Armed::lineId),
            BlockPos.CODEC.optionalFieldOf("entry").forGetter(Armed::entry)
        ).apply(instance, Armed::new));
        public static final StreamCodec<ByteBuf, Armed> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Armed::lineId,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Armed::entry,
            Armed::new);
    }

    private LinePairing() {
    }

    /** Arms a book for a line (from the Lines page). */
    public static void arm(Player player, ItemStack book, int lineId, @Nullable BookTable table) {
        BookTable.Line line = table != null ? table.line(lineId) : null;
        if (line == null) {
            return;
        }
        book.set(MADataComponents.PAIRING.get(), new Armed(lineId, Optional.empty()));
        player.displayClientMessage(Component.translatable("create_modular_assembly.line.armed", line.name())
            .withStyle(ChatFormatting.GOLD), true);
    }

    public static void cancel(Player player, ItemStack book) {
        book.remove(MADataComponents.PAIRING.get());
        player.displayClientMessage(Component.translatable("create_modular_assembly.line.cancelled")
            .withStyle(ChatFormatting.GOLD), true);
    }

    /** A click on a packager with an armed book: the first one becomes the entry, the second the exit. */
    public static void click(ServerLevel level, Player player, ItemStack book, AssemblyPackagerBlockEntity packager) {
        Armed armed = book.get(MADataComponents.PAIRING.get());
        UUID bookId = AddressBookItem.ensureId(level, book);
        AddressBooks books = AddressBooks.get(level.getServer());
        BookTable table = books.table(bookId);
        BookTable.Line line = armed != null && table != null ? table.line(armed.lineId()) : null;
        if (armed == null || line == null) {
            book.remove(MADataComponents.PAIRING.get());
            return;
        }
        if (packager.getStartRecipe() != null) {
            say(player, Component.translatable("create_modular_assembly.line.not_start"), ChatFormatting.RED);
            return;
        }
        if (armed.entry().isEmpty()) {
            packager.makeLineEntry(bookId, line.id());
            book.set(MADataComponents.PAIRING.get(), new Armed(line.id(), Optional.of(packager.getBlockPos())));
            say(player, Component.translatable("create_modular_assembly.line.entry_set", line.name()), ChatFormatting.GOLD);
            return;
        }
        BlockPos entryPos = armed.entry().get();
        if (entryPos.equals(packager.getBlockPos())) {
            say(player, Component.translatable("create_modular_assembly.line.same"), ChatFormatting.RED);
            return;
        }
        if (!entryPos.closerThan(packager.getBlockPos(), MAX_DISTANCE)
            || !(level.getBlockEntity(entryPos) instanceof AssemblyPackagerBlockEntity entry)) {
            say(player, Component.translatable("create_modular_assembly.line.entry_gone"), ChatFormatting.RED);
            book.remove(MADataComponents.PAIRING.get());
            return;
        }
        int found = pair(level, bookId, line, entry, packager);
        book.remove(MADataComponents.PAIRING.get());
        say(player, Component.translatable("create_modular_assembly.line.paired", line.name(), found),
            ChatFormatting.GOLD);
    }

    /**
     * Pairs entry and exit for a line and adds the steps of the machines found between them to the line. Returns how
     * many steps were found. Also used by {@code /modularassembly pair}.
     */
    public static int pair(ServerLevel level, UUID bookId, BookTable.Line line, AssemblyPackagerBlockEntity entry,
                           AssemblyPackagerBlockEntity exit) {
        entry.makeLineEntry(bookId, line.id());
        entry.pairExit(exit.getBlockPos());
        exit.makeLineExit(bookId, line.id(), entry.getBlockPos());
        List<String> found = detectSteps(level, entry);
        AddressBooks books = AddressBooks.get(level.getServer());
        BookTable table = books.table(bookId);
        if (table != null && !found.isEmpty()) {
            Set<String> steps = new LinkedHashSet<>(line.steps());
            steps.addAll(found);
            // A step belongs to one line: take it out of the book's other lines.
            List<BookTable.Line> lines = new ArrayList<>();
            for (BookTable.Line other : table.lines()) {
                if (other.id() == line.id()) {
                    lines.add(other.withSteps(new ArrayList<>(steps)));
                } else {
                    List<String> kept = new ArrayList<>(other.steps());
                    kept.removeAll(found);
                    lines.add(other.withSteps(kept));
                }
            }
            BookTable updated = table.withLines(lines).cleaned();
            books.put(bookId, updated);
            BookPayloads.broadcast(level.getServer(), bookId, updated);
        }
        return found.size();
    }

    /**
     * Follows the line from the entry's target: along each belt in the direction it runs, looking at the machine two
     * blocks above every segment (Deployer, Press, Spout, or another mod's machine), through Mechanical Saws in line,
     * on to the next belt, until it reaches a packager or anything else. Returns the automatic step addresses found.
     */
    public static List<String> detectSteps(Level level, AssemblyPackagerBlockEntity entry) {
        RecipeManager recipes = level.getRecipeManager();
        Set<String> steps = new LinkedHashSet<>();
        Set<BlockPos> visited = new HashSet<>();
        BlockPos pos = entry.targetPosition();
        for (int walked = 0; walked < MAX_WALK && visited.add(pos); walked++) {
            BlockEntity at = level.getBlockEntity(pos);
            if (at instanceof BeltBlockEntity segment) {
                BeltBlockEntity controller = segment.getControllerBE();
                if (controller == null) {
                    break;
                }
                boolean positive = controller.getDirectionAwareBeltMovementSpeed() >= 0;
                int index = segment.index;
                int step = positive ? 1 : -1;
                for (int i = index; i >= 0 && i < controller.beltLength; i += step) {
                    BlockPos segmentPos = BeltHelper.getPositionForOffset(controller, i);
                    visited.add(segmentPos);
                    steps.addAll(machineSteps(level, recipes, segmentPos.above(2)));
                }
                pos = BeltHelper.getPositionForOffset(controller, positive ? controller.beltLength : -1);
            } else if (at instanceof SawBlockEntity saw
                && saw.getBlockState().getValue(BlockStateProperties.FACING) == Direction.UP) {
                steps.addAll(StationAssignment.forMachine(recipes, AllBlocks.MECHANICAL_SAW.asStack(), ItemStack.EMPTY,
                    Optional.empty()));
                pos = saw.getBlockPos().offset(BlockPos.containing(saw.getItemMovementVec()));
            } else {
                break;
            }
        }
        return new ArrayList<>(steps);
    }

    /** The steps the machine at this position does to items below it. */
    private static List<String> machineSteps(Level level, RecipeManager recipes, BlockPos pos) {
        BlockEntity at = level.getBlockEntity(pos);
        if (at == null) {
            return List.of();
        }
        ItemStack machine = new ItemStack(at.getBlockState().getBlock().asItem());
        if (machine.isEmpty()) {
            return List.of();
        }
        if (at instanceof DeployerBlockEntity deployer) {
            if (deployer.getBlockState().getValue(BlockStateProperties.FACING) != Direction.DOWN) {
                return List.of();
            }
            // The held item is only saved, not exposed.
            ItemStack held = ItemStack.parseOptional(level.registryAccess(),
                deployer.saveWithoutMetadata(level.registryAccess()).getCompound("HeldItem"));
            return held.isEmpty() ? List.of()
                : StationAssignment.forMachine(recipes, machine, held, Optional.empty());
        }
        if (at instanceof SpoutBlockEntity) {
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
            FluidStack fluid = tank != null && tank.getTanks() > 0 ? tank.getFluidInTank(0) : FluidStack.EMPTY;
            return fluid.isEmpty() ? List.of()
                : StationAssignment.forMachine(recipes, machine, ItemStack.EMPTY, Optional.of(fluid));
        }
        return StationAssignment.forMachine(recipes, machine, ItemStack.EMPTY, Optional.empty());
    }

    private static void say(Player player, Component text, ChatFormatting colour) {
        player.displayClientMessage(text.copy().withStyle(colour), true);
    }
}
