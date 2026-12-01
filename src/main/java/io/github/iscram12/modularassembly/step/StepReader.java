// Create: Modular Assembly - reads which step an item needs next.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.step;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe.SequencedAssembly;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * Works out an item's next assembly step from the data Create already stores on incomplete items: the recipe ID and a
 * step counter that keeps counting through the loops. The next sub-recipe is {@code sequence[counter % size]}, the same
 * rule Create uses. The item itself is never changed.
 */
public final class StepReader {
    private StepReader() {
    }

    /** The next step of an incomplete item, or empty when the item is not in the middle of an assembly. */
    public static Optional<AssemblyStep> next(RecipeManager recipes, ItemStack stack) {
        SequencedAssembly data = stack.get(AllDataComponents.SEQUENCED_ASSEMBLY);
        if (data == null) {
            return Optional.empty();
        }
        return recipes.byKey(data.id())
            .filter(holder -> holder.value() instanceof SequencedAssemblyRecipe)
            .map(holder -> {
                SequencedAssemblyRecipe recipe = (SequencedAssemblyRecipe) holder.value();
                // Create also requires the transitional item; an item with stale data is not part of this recipe.
                if (recipe.getTransitionalItem().getItem() != stack.getItem() || recipe.getSequence().isEmpty()) {
                    return null;
                }
                int counter = Math.max(0, data.step());
                return new AssemblyStep(holder.id(), recipe, counter, recipe.getSequence().get(counter % recipe.getSequence().size()));
            });
    }

    /**
     * The first step of every recipe a base item can start, sorted by recipe ID. Empty when the item is incomplete or
     * starts no recipe. More than one entry means the start station has to be told which recipe to run.
     */
    public static List<AssemblyStep> firstSteps(RecipeManager recipes, ItemStack stack) {
        List<AssemblyStep> steps = new ArrayList<>();
        if (stack.isEmpty() || stack.has(AllDataComponents.SEQUENCED_ASSEMBLY)) {
            return steps;
        }
        for (RecipeHolder<SequencedAssemblyRecipe> holder : all(recipes)) {
            SequencedAssemblyRecipe recipe = holder.value();
            if (!recipe.getSequence().isEmpty() && recipe.getIngredient().test(stack)) {
                steps.add(new AssemblyStep(holder.id(), recipe, 0, recipe.getSequence().getFirst()));
            }
        }
        return steps;
    }

    /** Every sequenced assembly recipe, sorted by ID. */
    public static List<RecipeHolder<SequencedAssemblyRecipe>> all(RecipeManager recipes) {
        RecipeType<SequencedAssemblyRecipe> type = AllRecipeTypes.SEQUENCED_ASSEMBLY.getType();
        List<RecipeHolder<SequencedAssemblyRecipe>> list = new ArrayList<>(recipes.getAllRecipesFor(type));
        list.sort(Comparator.comparing(holder -> holder.id().toString()));
        return list;
    }
}
