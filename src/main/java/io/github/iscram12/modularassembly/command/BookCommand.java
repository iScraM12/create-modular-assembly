// Create: Modular Assembly - /modularassembly book, edits Address Books from the console.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.iscram12.modularassembly.book.AddressBooks;
import io.github.iscram12.modularassembly.book.BookTable;
import io.github.iscram12.modularassembly.network.BookPayloads;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.Component;

/**
 * Operator commands for Address Books, for servers and scripts and for testing without a player:
 * {@code /modularassembly book <id> show|name|prefix|suffix|rename|unrename}. A book's id is shown in the book's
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
                    .executes(context -> edit(context, table -> new BookTable(text(context), table.prefix(),
                        table.suffix(), table.renames())))))
                .then(Commands.literal("prefix").then(Commands.argument("text", StringArgumentType.string())
                    .executes(context -> edit(context, table -> new BookTable(table.name(), text(context),
                        table.suffix(), table.renames()))))
                    .executes(context -> edit(context, table -> new BookTable(table.name(), "", table.suffix(),
                        table.renames()))))
                .then(Commands.literal("suffix").then(Commands.argument("text", StringArgumentType.string())
                    .executes(context -> edit(context, table -> new BookTable(table.name(), table.prefix(),
                        text(context), table.renames()))))
                    .executes(context -> edit(context, table -> new BookTable(table.name(), table.prefix(), "",
                        table.renames()))))
                .then(Commands.literal("rename").then(Commands.argument("from", StringArgumentType.string())
                    .then(Commands.argument("to", StringArgumentType.string())
                        .executes(context -> edit(context, table -> {
                            Map<String, String> renames = new HashMap<>(table.renames());
                            renames.put(StringArgumentType.getString(context, "from"),
                                StringArgumentType.getString(context, "to"));
                            return new BookTable(table.name(), table.prefix(), table.suffix(), renames);
                        })))))
                .then(Commands.literal("unrename").then(Commands.argument("from", StringArgumentType.string())
                    .executes(context -> edit(context, table -> {
                        Map<String, String> renames = new HashMap<>(table.renames());
                        renames.remove(StringArgumentType.getString(context, "from"));
                        return new BookTable(table.name(), table.prefix(), table.suffix(), renames);
                    })))));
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
            + table.suffix() + "\", renames " + table.renames();
    }
}
