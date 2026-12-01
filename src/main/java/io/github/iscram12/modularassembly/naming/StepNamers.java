// Create: Modular Assembly - turns an assembly step into a step key.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.naming;

import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.IAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SingleFluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.fluids.crafting.TagFluidIngredient;
import org.jetbrains.annotations.Nullable;

/**
 * Names assembly steps, first match wins: a namer a mod registered for the step's recipe type (Java API), then a
 * datapack step type definition ({@link StepTypes}), then the automatic namer, which reads what Create's
 * {@link IAssemblyRecipe} reports about the step: its recipe type gives the step word, its first item ingredient (or
 * else its first fluid) gives the ingredient word.
 */
public final class StepNamers {
    private static final Map<RecipeType<?>, StepNamer> NAMERS = new ConcurrentHashMap<>();

    private StepNamers() {
    }

    /** Registers a namer for one recipe type. A later registration for the same type replaces the earlier one. */
    public static void register(RecipeType<?> type, StepNamer namer) {
        NAMERS.put(type, namer);
    }

    public static StepKey name(SequencedRecipe<?> step) {
        ProcessingRecipe<?, ?> recipe = step.getRecipe();
        StepNamer namer = NAMERS.get(recipe.getType());
        if (namer != null) {
            StepKey key = namer.name(step);
            if (key != null) {
                return key;
            }
        }
        StepKey automatic = automatic(step);
        StepTypes.Definition definition = StepTypes.get(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()));
        if (definition != null) {
            return new StepKey(definition.word().filter(word -> !word.isBlank()).orElse(automatic.step()),
                definition.ingredient() ? automatic.ingredient() : null);
        }
        return automatic;
    }

    /** One way to do a step whose item ingredient offers a choice: its name and what it takes. */
    public record Choice(StepKey key, @Nullable Ingredient ingredient) {
        /** Whether this choice's ingredient word is among the picked ones. */
        public boolean pickedIn(Collection<String> picks) {
            return key.ingredient() != null && picks.contains(key.ingredient());
        }
    }

    /**
     * A step's names, one for each choice its first item ingredient offers: Create's Track takes iron or zinc nuggets,
     * so its Deployer steps are {@code deploy/nuggets_iron} and {@code deploy/nuggets_zinc}. The first is always
     * {@link #name}; a step without a choice, or one a mod or datapack names differently, has only that one.
     */
    public static List<Choice> choices(SequencedRecipe<?> step) {
        StepKey key = name(step);
        Ingredient first = key.ingredient() == null ? null : firstItemIngredient(step.getAsAssemblyRecipe());
        if (first == null) {
            return List.of(new Choice(key, null));
        }
        List<Choice> choices = new ArrayList<>();
        Set<String> words = new HashSet<>();
        for (Ingredient option : options(first)) {
            String word = itemIngredientWord(option);
            if (word != null && words.add(word)) {
                choices.add(new Choice(new StepKey(key.step(), word), option));
            }
        }
        if (choices.size() < 2 || !choices.getFirst().key().equals(key)) {
            return List.of(new Choice(key, null));
        }
        return List.copyOf(choices);
    }

    /** The choices an ingredient offers: the children of a compound one, the values of a list, or itself. */
    static List<Ingredient> options(Ingredient ingredient) {
        if (ingredient.isCustom() && ingredient.getCustomIngredient() instanceof CompoundIngredient compound) {
            List<Ingredient> options = new ArrayList<>();
            for (Ingredient child : compound.children()) {
                options.addAll(options(child));
            }
            return options;
        }
        if (!ingredient.isCustom() && ingredient.getValues().length > 1) {
            return Arrays.stream(ingredient.getValues()).map(value -> Ingredient.fromValues(Stream.of(value))).toList();
        }
        return List.of(ingredient);
    }

    /** The item ingredient that gives a step its ingredient word, if an item ingredient does. */
    @Nullable
    static Ingredient firstItemIngredient(IAssemblyRecipe assembly) {
        List<Ingredient> items = new ArrayList<>();
        assembly.addAssemblyIngredients(items);
        for (Ingredient ingredient : items) {
            if (itemIngredientWord(ingredient) != null) {
                return ingredient;
            }
        }
        return null;
    }

    /** The automatic name, from the recipe type and the step's first ingredient. */
    public static StepKey automatic(SequencedRecipe<?> step) {
        ProcessingRecipe<?, ?> recipe = step.getRecipe();
        return new StepKey(stepWord(recipe.getType(), recipe), ingredientWord(step.getAsAssemblyRecipe()));
    }

    static String stepWord(RecipeType<?> type, Object recipe) {
        ResourceLocation id = BuiltInRegistries.RECIPE_TYPE.getKey(type);
        if (id != null) {
            return TokenIndex.recipeType(id);
        }
        // An unregistered recipe type (some mods have them) still gets a stable word from its class.
        return recipe.getClass().getSimpleName().replace("Recipe", "").toLowerCase(Locale.ROOT);
    }

    @Nullable
    static String ingredientWord(IAssemblyRecipe assembly) {
        List<Ingredient> items = new ArrayList<>();
        assembly.addAssemblyIngredients(items);
        for (Ingredient ingredient : items) {
            String word = itemIngredientWord(ingredient);
            if (word != null) {
                return word;
            }
        }
        List<SizedFluidIngredient> fluids = new ArrayList<>();
        assembly.addAssemblyFluidIngredients(fluids);
        for (SizedFluidIngredient fluid : fluids) {
            String word = fluidIngredientWord(fluid.ingredient());
            if (word != null) {
                return word;
            }
        }
        return null;
    }

    @Nullable
    static String itemIngredientWord(Ingredient ingredient) {
        if (ingredient == null || ingredient.isEmpty()) {
            return null;
        }
        // A list of choices in JSON (Create's Track takes iron or zinc nuggets) is a compound ingredient: use its first choice.
        if (ingredient.isCustom() && ingredient.getCustomIngredient() instanceof CompoundIngredient compound
            && !compound.children().isEmpty()) {
            return itemIngredientWord(compound.children().getFirst());
        }
        if (!ingredient.isCustom()) {
            Ingredient.Value[] values = ingredient.getValues();
            if (values.length > 0) {
                Ingredient.Value first = values[0];
                if (first instanceof Ingredient.TagValue tagValue) {
                    return TokenIndex.tag(tagValue.tag());
                }
                if (first instanceof Ingredient.ItemValue itemValue) {
                    return TokenIndex.item(BuiltInRegistries.ITEM.getKey(itemValue.item().getItem()));
                }
            }
        }
        ItemStack[] stacks = ingredient.getItems();
        if (stacks.length > 0) {
            return TokenIndex.item(BuiltInRegistries.ITEM.getKey(stacks[0].getItem()));
        }
        return null;
    }

    @Nullable
    static String fluidIngredientWord(FluidIngredient ingredient) {
        if (ingredient == null || ingredient.hasNoFluids()) {
            return null;
        }
        if (ingredient instanceof TagFluidIngredient tag) {
            return TokenIndex.tag(tag.tag());
        }
        if (ingredient instanceof SingleFluidIngredient single) {
            Holder<Fluid> fluid = single.fluid();
            return TokenIndex.fluid(BuiltInRegistries.FLUID.getKey(fluid.value()));
        }
        FluidStack[] stacks = ingredient.getStacks();
        if (stacks.length > 0) {
            return TokenIndex.fluid(BuiltInRegistries.FLUID.getKey(stacks[0].getFluid()));
        }
        return null;
    }
}
