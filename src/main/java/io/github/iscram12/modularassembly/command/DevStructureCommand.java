// Create: Modular Assembly - a development command that saves a structure file, for the Ponder scenes.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * {@code /modularassembly savestructure <name> <from> <to>} writes the blocks between two corners to
 * {@code ponder/<name>.nbt} in the game directory. Vanilla structure blocks only write files from their screen; this
 * lets {@code tools/ponder/build_scenes.py} build and save the Ponder scenes over RCON. Registered in development runs
 * only.
 */
final class DevStructureCommand {
    private DevStructureCommand() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("savestructure").requires(source -> source.hasPermission(2))
            .then(Commands.argument("name", StringArgumentType.word())
                .then(Commands.argument("from", BlockPosArgument.blockPos())
                    .then(Commands.argument("to", BlockPosArgument.blockPos())
                        .executes(DevStructureCommand::save))));
    }

    private static int save(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String name = StringArgumentType.getString(context, "name");
        BlockPos a = BlockPosArgument.getBlockPos(context, "from");
        BlockPos b = BlockPosArgument.getBlockPos(context, "to");
        BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
        BlockPos size = new BlockPos(Math.abs(a.getX() - b.getX()) + 1, Math.abs(a.getY() - b.getY()) + 1,
            Math.abs(a.getZ() - b.getZ()) + 1);
        StructureTemplate template = new StructureTemplate();
        template.fillFromWorld(source.getLevel(), min, size, false, Blocks.STRUCTURE_VOID);
        Path file = source.getServer().getServerDirectory().resolve("ponder").resolve(name + ".nbt");
        try {
            Files.createDirectories(file.getParent());
            NbtIo.writeCompressed(template.save(new net.minecraft.nbt.CompoundTag()), file);
        } catch (IOException e) {
            source.sendFailure(Component.literal("Could not write " + file + ": " + e.getMessage()));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Saved " + file.toAbsolutePath()), false);
        return 1;
    }
}
