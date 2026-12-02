// Create: Modular Assembly - /modularassembly, shows the addresses the mod would use.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.address.AddressResolver;
import io.github.iscram12.modularassembly.address.Addresses;
import io.github.iscram12.modularassembly.naming.StepKey;
import io.github.iscram12.modularassembly.naming.StepNamers;
import io.github.iscram12.modularassembly.naming.TokenIndex;
import io.github.iscram12.modularassembly.step.AssemblyStep;
import io.github.iscram12.modularassembly.step.StepReader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ItemLike;

/**
 * {@code /modularassembly next} shows the next step and address of the item in the main hand.
 * {@code /modularassembly recipes} lists every sequenced assembly recipe with its step addresses (also written to the
 * log, so a whole pack can be checked at once).
 */
public final class ModularAssemblyCommand {
    private ModularAssemblyCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root = Commands.literal("modularassembly")
            .then(Commands.literal("next").executes(context -> next(context.getSource())))
            .then(Commands.literal("recipes").executes(context -> recipes(context.getSource())))
            .then(BookCommand.build());
        if (!net.neoforged.fml.loading.FMLEnvironment.production) {
            root.then(DevStructureCommand.build());
        }
        dispatcher.register(root);
    }

    private static int next(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) {
            source.sendFailure(Component.literal("Hold an item in your main hand."));
            return 0;
        }
        RecipeManager recipes = source.getServer().getRecipeManager();
        AddressResolver resolver = Addresses.current();

        Optional<AssemblyStep> next = StepReader.next(recipes, stack);
        if (next.isPresent()) {
            AssemblyStep step = next.get();
            source.sendSuccess(() -> Component.empty()
                .append(stack.getHoverName().copy().withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" is on " + step.recipeId() + ", step " + (step.counter() + 1) + " of "
                    + step.totalSteps() + " (loop " + (step.loop() + 1) + " of " + step.recipe().getLoops() + ")")
                    .withStyle(ChatFormatting.GRAY)), false);
            sendStep(source, "Next: ", step.next(), resolver);
            return 1;
        }

        // A finished product can also be the base of another recipe (a Precision Mechanism starts Let it Walk's
        // Stabilization Module), so both are shown. A station knows which recipe an item came from and sends finished
        // items to the output; only a start station starts new recipes.
        int found = 0;
        List<Producer> producedBy = producers(recipes, stack, source);
        if (!producedBy.isEmpty()) {
            String word = TokenIndex.item(BuiltInRegistries.ITEM.getKey(stack.getItem()));
            source.sendSuccess(() -> Component.empty()
                .append(stack.getHoverName().copy().withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" is the product of " + producedBy.getFirst().id() + ". Finished items go to ")
                    .withStyle(ChatFormatting.GRAY))
                .append(address(resolver.outputAddress(word))), false);
            found++;
        }

        List<AssemblyStep> starts = StepReader.firstSteps(recipes, stack);
        if (!starts.isEmpty()) {
            source.sendSuccess(() -> Component.empty()
                .append(stack.getHoverName().copy().withStyle(ChatFormatting.WHITE))
                .append(Component.literal(starts.size() == 1 ? " starts 1 recipe:" : " starts " + starts.size()
                    + " recipes; a start station will need to be told which one:").withStyle(ChatFormatting.GRAY)), false);
            for (AssemblyStep start : starts) {
                ItemStack result = start.recipe().getResultItem(source.registryAccess());
                source.sendSuccess(() -> Component.literal("- " + start.recipeId() + " makes ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(result.getHoverName().copy().withStyle(ChatFormatting.WHITE)), false);
                sendStep(source, "  First step: ", start.next(), resolver);
            }
            found += starts.size();
        }
        if (found > 0) {
            return found;
        }

        source.sendFailure(Component.literal("This item is not part of any sequenced assembly recipe."));
        return 0;
    }

    private static int recipes(CommandSourceStack source) {
        RecipeManager recipes = source.getServer().getRecipeManager();
        AddressResolver resolver = Addresses.current();
        List<RecipeHolder<SequencedAssemblyRecipe>> all = StepReader.all(recipes);
        source.sendSuccess(() -> Component.literal(all.size() + " sequenced assembly recipes (also written to the log):")
            .withStyle(ChatFormatting.GRAY), false);
        ModularAssembly.LOGGER.info("/modularassembly recipes: {} sequenced assembly recipes", all.size());
        for (RecipeHolder<SequencedAssemblyRecipe> holder : all) {
            SequencedAssemblyRecipe recipe = holder.value();
            List<String> addresses = new ArrayList<>();
            for (SequencedRecipe<?> step : recipe.getSequence()) {
                addresses.add(resolver.stepAddress(StepNamers.name(step)));
            }
            ItemStack result = recipe.getResultItem(source.registryAccess());
            String output = resolver.outputAddress(TokenIndex.item(BuiltInRegistries.ITEM.getKey(result.getItem())));
            String line = holder.id() + " (" + recipe.getLoops() + (recipe.getLoops() == 1 ? " loop" : " loops") + "): "
                + String.join(" > ", addresses) + " => " + output;
            ModularAssembly.LOGGER.info("  {}", line);
            source.sendSuccess(() -> Component.literal(line).withStyle(ChatFormatting.WHITE), false);
        }
        return all.size();
    }

    private static void sendStep(CommandSourceStack source, String label, SequencedRecipe<?> step, AddressResolver resolver) {
        StepKey key = StepNamers.name(step);
        Set<ItemLike> machines = new LinkedHashSet<>();
        step.getAsAssemblyRecipe().addRequiredMachines(machines);
        MutableComponent line = Component.literal(label).withStyle(ChatFormatting.GRAY)
            .append(Component.literal(key.step()).withStyle(ChatFormatting.WHITE));
        if (key.ingredient() != null) {
            line.append(Component.literal(" with ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(key.ingredient()).withStyle(ChatFormatting.WHITE));
        }
        if (!machines.isEmpty()) {
            line.append(Component.literal(" at ").withStyle(ChatFormatting.GRAY));
            boolean first = true;
            for (ItemLike machine : machines) {
                if (!first) {
                    line.append(Component.literal(" or ").withStyle(ChatFormatting.GRAY));
                }
                line.append(new ItemStack(machine).getHoverName().copy().withStyle(ChatFormatting.WHITE));
                first = false;
            }
        }
        line.append(Component.literal(". Address: ").withStyle(ChatFormatting.GRAY))
            .append(address(resolver.stepAddress(key)));
        source.sendSuccess(() -> line, false);
    }

    /** An address in gold; clicking it copies it, for pasting into a Frogport. */
    private static MutableComponent address(String address) {
        return Component.literal(address).withStyle(Style.EMPTY
            .withColor(ChatFormatting.GOLD)
            .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, address))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Click to copy"))));
    }

    private record Producer(ResourceLocation id) {
    }

    private static List<Producer> producers(RecipeManager recipes, ItemStack stack, CommandSourceStack source) {
        List<Producer> list = new ArrayList<>();
        for (RecipeHolder<SequencedAssemblyRecipe> holder : StepReader.all(recipes)) {
            if (holder.value().getResultItem(source.registryAccess()).is(stack.getItem())) {
                list.add(new Producer(holder.id()));
            }
        }
        return list;
    }
}
