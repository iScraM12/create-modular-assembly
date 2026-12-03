// Create: Modular Assembly - the step names as the server works them out, for the client.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.naming;

import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import io.github.iscram12.modularassembly.step.StepReader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.jetbrains.annotations.Nullable;

/**
 * Minecraft sends recipes to clients without their tags: {@code #c:nuggets/iron} arrives as a plain list of items. A
 * client naming steps from its own copy would call the Track's step {@code deploy/iron_nugget} where the server says
 * {@code deploy/nuggets_iron}, and screens would show and store addresses the stations never use. So the server names
 * every step of every sequenced assembly recipe ({@link StepNamers#choices}) and sends the table at login and after
 * {@code /reload}; client screens and goggles read it.
 */
public final class StepNameTable {
    /** One choice of one step: its name, and the item that shows it when the step offers a choice. */
    public record Entry(StepKey key, Optional<ResourceLocation> icon) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(128), entry -> entry.key().step(),
            ByteBufCodecs.stringUtf8(256), entry -> entry.key().ingredient() == null ? "" : entry.key().ingredient(),
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Entry::icon,
            (step, ingredient, icon) -> new Entry(new StepKey(step, ingredient), icon));

        /** The item that shows this choice; empty for a step without a choice. */
        public ItemStack iconStack() {
            return icon.map(id -> new ItemStack(BuiltInRegistries.ITEM.get(id))).orElse(ItemStack.EMPTY);
        }

        /** Whether this choice's ingredient word is among the picked ones. */
        public boolean pickedIn(Collection<String> picks) {
            return key.ingredient() != null && picks.contains(key.ingredient());
        }
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Map<ResourceLocation, List<List<Entry>>>> STREAM_CODEC =
        ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC,
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list()).apply(ByteBufCodecs.list()));

    private static volatile Map<ResourceLocation, List<List<Entry>>> client = Map.of();
    /** The server's own table, kept for address lookups (lines); rebuilt on every datapack sync. */
    @Nullable
    private static volatile Map<ResourceLocation, List<List<Entry>>> server;

    private StepNameTable() {
    }

    /** On the server: every step's choices, by recipe and step index. */
    public static Map<ResourceLocation, List<List<Entry>>> build(RecipeManager recipes) {
        Map<ResourceLocation, List<List<Entry>>> table = new HashMap<>();
        for (RecipeHolder<SequencedAssemblyRecipe> holder : StepReader.all(recipes)) {
            List<List<Entry>> steps = new ArrayList<>();
            for (SequencedRecipe<?> step : holder.value().getSequence()) {
                List<StepNamers.Choice> choices = StepNamers.choices(step);
                List<Entry> entries = new ArrayList<>();
                for (StepNamers.Choice choice : choices) {
                    Optional<ResourceLocation> icon = Optional.empty();
                    if (choices.size() > 1 && choice.ingredient() != null && choice.ingredient().getItems().length > 0) {
                        icon = Optional.of(BuiltInRegistries.ITEM.getKey(choice.ingredient().getItems()[0].getItem()));
                    }
                    entries.add(new Entry(choice.key(), icon));
                }
                steps.add(List.copyOf(entries));
            }
            table.put(holder.id(), List.copyOf(steps));
        }
        return table;
    }

    /** Called whenever the server builds the table for its clients (login, /reload). */
    public static void setServer(Map<ResourceLocation, List<List<Entry>>> table) {
        server = Map.copyOf(table);
    }

    /**
     * The automatic addresses of every choice of each step of a recipe, by step position; empty if unknown. Uses the
     * server's table where a server runs in this game (dedicated, or the integrated one in singleplayer), otherwise
     * the table the server sent.
     */
    public static List<List<String>> automaticSteps(ResourceLocation recipe) {
        Map<ResourceLocation, List<List<Entry>>> table = server;
        if (table == null) {
            net.minecraft.server.MinecraftServer running = net.neoforged.neoforge.server.ServerLifecycleHooks
                .getCurrentServer();
            if (running != null) {
                table = build(running.getRecipeManager());
                server = table;
            } else {
                table = client;
            }
        }
        List<List<Entry>> steps = table.get(recipe);
        if (steps == null) {
            return List.of();
        }
        List<List<String>> addresses = new ArrayList<>();
        for (List<Entry> choices : steps) {
            addresses.add(choices.stream()
                .map(entry -> io.github.iscram12.modularassembly.address.Addresses.AUTOMATIC.stepAddress(entry.key()))
                .toList());
        }
        return addresses;
    }

    public static void setClient(Map<ResourceLocation, List<List<Entry>>> table) {
        client = Map.copyOf(table);
    }

    /**
     * On the client: a step's choices as the server names them. Without a table from the server (it should always
     * come), the client's own copy of the recipe is named instead.
     */
    public static List<Entry> clientChoices(ResourceLocation recipe, int index, SequencedRecipe<?> step) {
        List<Entry> entries = entries(recipe, index);
        if (entries != null) {
            return entries;
        }
        List<StepNamers.Choice> choices = StepNamers.choices(step);
        return choices.stream().map(choice -> new Entry(choice.key(), choices.size() > 1 && choice.ingredient() != null
            && choice.ingredient().getItems().length > 0
            ? Optional.of(BuiltInRegistries.ITEM.getKey(choice.ingredient().getItems()[0].getItem()))
            : Optional.empty())).toList();
    }

    /** On the client: a step's name as the server names it (its first choice). */
    public static StepKey clientName(ResourceLocation recipe, int index, SequencedRecipe<?> step) {
        return clientChoices(recipe, index, step).getFirst().key();
    }

    @Nullable
    private static List<Entry> entries(ResourceLocation recipe, int index) {
        List<List<Entry>> steps = client.get(recipe);
        return steps != null && index < steps.size() && !steps.get(index).isEmpty() ? steps.get(index) : null;
    }
}
