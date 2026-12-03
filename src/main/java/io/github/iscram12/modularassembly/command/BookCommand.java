// Create: Modular Assembly - /modularassembly book, edits Address Books from the console.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.iscram12.modularassembly.book.AddressBooks;
import io.github.iscram12.modularassembly.book.BookTable;
import io.github.iscram12.modularassembly.network.BookPayloads;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import io.github.iscram12.modularassembly.book.LinePairing;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;

/**
 * Operator commands for Address Books, for servers and scripts and for testing without a player:
 * {@code /modularassembly book <id> show|name|prefix|suffix|rename|unrename|word|unword|recipe|unrecipe|line|pair}. A book's id is shown in the book's
 * tooltip with advanced tooltips (F3+H) and by {@code show}.
 */
final class BookCommand {
    private BookCommand() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("book")
            .requires(source -> source.hasPermission(2))
            .then(Commands.argument("id", UuidArgument.uuid())
                .then(Commands.literal("show").executes(BookCommand::show))
                .then(Commands.literal("name").then(Commands.argument("text", StringArgumentType.greedyString())
                    .executes(context -> edit(context, table -> table.withName(text(context))))))
                .then(field("prefix", BookTable::withPrefix))
                .then(field("suffix", BookTable::withSuffix))
                .then(field("output", BookTable::withOutput))
                .then(field("scrap", BookTable::withScrap))
                .then(field("default", BookTable::withUnknown))
                .then(Commands.literal("rename").then(Commands.argument("from", StringArgumentType.string())
                    .then(Commands.argument("to", StringArgumentType.string())
                        .executes(context -> edit(context, table -> table.withRenames(
                            put(table.renames(), from(context), StringArgumentType.getString(context, "to"))))))))
                .then(Commands.literal("unrename").then(Commands.argument("from", StringArgumentType.string())
                    .executes(context -> edit(context, table -> table.withRenames(
                        remove(table.renames(), from(context)))))))
                .then(Commands.literal("word").then(Commands.argument("from", StringArgumentType.string())
                    .then(Commands.argument("to", StringArgumentType.string())
                        .executes(context -> edit(context, table -> table.withWords(
                            put(table.words(), from(context), StringArgumentType.getString(context, "to"))))))))
                .then(Commands.literal("unword").then(Commands.argument("from", StringArgumentType.string())
                    .executes(context -> edit(context, table -> table.withWords(remove(table.words(), from(context)))))))
                .then(Commands.literal("line")
                    .then(Commands.literal("add").then(Commands.argument("line", StringArgumentType.string())
                        .executes(context -> edit(context, table -> table.lineNamed(line(context)) != null ? table
                            : table.withLine(new BookTable.Line(table.nextLineId(), line(context), List.of()))))))
                    .then(Commands.literal("step").then(Commands.argument("line", StringArgumentType.string())
                        .then(Commands.argument("step", StringArgumentType.string())
                            .executes(context -> edit(context, table -> toggleStep(table, line(context),
                                StringArgumentType.getString(context, "step")))))))
                    .then(Commands.literal("remove").then(Commands.argument("line", StringArgumentType.string())
                        .executes(context -> edit(context, table -> {
                            List<BookTable.Line> kept = new ArrayList<>(table.lines());
                            kept.removeIf(other -> other.name().equals(line(context)));
                            return table.withLines(kept);
                        })))))
                .then(Commands.literal("recipe").then(Commands.argument("key", StringArgumentType.string())
                    .then(Commands.argument("address", StringArgumentType.string())
                        .executes(context -> edit(context, table -> table.withRecipeRenames(put(table.recipeRenames(),
                            StringArgumentType.getString(context, "key"),
                            StringArgumentType.getString(context, "address"))))))))
                .then(Commands.literal("unrecipe").then(Commands.argument("key", StringArgumentType.string())
                    .executes(context -> edit(context, table -> table.withRecipeRenames(remove(table.recipeRenames(),
                        StringArgumentType.getString(context, "key")))))))
                .then(Commands.literal("pair").then(Commands.argument("line", StringArgumentType.string())
                    .then(Commands.argument("entry", BlockPosArgument.blockPos())
                        .then(Commands.argument("exit", BlockPosArgument.blockPos()).executes(BookCommand::pair))))));
    }

    private static String line(CommandContext<CommandSourceStack> context) {
        return StringArgumentType.getString(context, "line");
    }

    /** Adds a step to a line, or takes it out if the line has it. */
    private static BookTable toggleStep(BookTable table, String lineName, String step) {
        BookTable.Line line = table.lineNamed(lineName);
        if (line == null) {
            return table;
        }
        List<String> steps = new ArrayList<>(line.steps());
        if (!steps.remove(step)) {
            steps.add(step);
        }
        return table.withLine(line.withSteps(steps));
    }

    /** Pairs a line's entry and exit like the book does, and ticks the steps found along the line. */
    private static int pair(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        UUID id = UuidArgument.getUuid(context, "id");
        ServerLevel level = context.getSource().getLevel();
        BookTable table = AddressBooks.get(context.getSource().getServer()).table(id);
        BookTable.Line line = table != null ? table.lineNamed(line(context)) : null;
        BlockPos entryPos = BlockPosArgument.getLoadedBlockPos(context, "entry");
        BlockPos exitPos = BlockPosArgument.getLoadedBlockPos(context, "exit");
        if (line == null || !(level.getBlockEntity(entryPos) instanceof AssemblyPackagerBlockEntity entry)
            || !(level.getBlockEntity(exitPos) instanceof AssemblyPackagerBlockEntity exit)) {
            context.getSource().sendFailure(Component.literal("Needs an existing line and two Assembly Packagers"));
            return 0;
        }
        int found = LinePairing.pair(level, id, line, entry, exit);
        BookTable updated = AddressBooks.get(context.getSource().getServer()).table(id);
        context.getSource().sendSuccess(() -> Component.literal("Paired line " + line.name() + ", " + found
            + " step(s) found: " + (updated != null && updated.line(line.id()) != null
            ? updated.line(line.id()).steps() : List.of())), true);
        return 1;
    }

    /** {@code <field> "text"} sets a text field, {@code <field>} alone clears it. */
    private static LiteralArgumentBuilder<CommandSourceStack> field(String name,
                                                                   BiFunction<BookTable, String, BookTable> set) {
        return Commands.literal(name)
            .then(Commands.argument("text", StringArgumentType.string())
                .executes(context -> edit(context, table -> set.apply(table, text(context)))))
            .executes(context -> edit(context, table -> set.apply(table, "")));
    }

    private static String from(CommandContext<CommandSourceStack> context) {
        return StringArgumentType.getString(context, "from");
    }

    private static Map<String, String> put(Map<String, String> map, String key, String value) {
        Map<String, String> copy = new LinkedHashMap<>(map);
        copy.put(key, value);
        return copy;
    }

    private static Map<String, String> remove(Map<String, String> map, String key) {
        Map<String, String> copy = new LinkedHashMap<>(map);
        copy.remove(key);
        return copy;
    }

    private static String text(CommandContext<CommandSourceStack> context) {
        return StringArgumentType.getString(context, "text");
    }

    private static int show(CommandContext<CommandSourceStack> context) {
        UUID id = UuidArgument.getUuid(context, "id");
        BookTable table = AddressBooks.get(context.getSource().getServer()).table(id);
        if (table == null) {
            context.getSource().sendFailure(Component.literal("No Address Book with id " + id));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal(describe(id, table)), false);
        return 1;
    }

    /** Applies a change; a book that does not exist yet is created, so a script can prepare one. */
    private static int edit(CommandContext<CommandSourceStack> context, UnaryOperator<BookTable> change) {
        UUID id = UuidArgument.getUuid(context, "id");
        AddressBooks books = AddressBooks.get(context.getSource().getServer());
        BookTable current = books.table(id);
        BookTable updated = change.apply(current != null ? current : BookTable.named(BookTable.DEFAULT_NAME)).cleaned();
        books.put(id, updated);
        BookPayloads.broadcast(context.getSource().getServer(), id, updated);
        context.getSource().sendSuccess(() -> Component.literal(describe(id, updated)), true);
        return 1;
    }

    private static String describe(UUID id, BookTable table) {
        return "Address Book " + id + ": \"" + table.name() + "\", prefix \"" + table.prefix() + "\", suffix \""
            + table.suffix() + "\", renames " + table.renames() + ", words " + table.words() + ", output \""
            + table.output() + "\", scrap \"" + table.scrap() + "\", default \"" + table.unknown() + "\", lines "
            + table.lines() + ", recipes " + table.recipeRenames();
    }
}
