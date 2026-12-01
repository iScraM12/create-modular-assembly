// Create: Modular Assembly - puts back the assembly progress a machine dropped.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.station;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe.SequencedAssembly;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.naming.StepNamers;
import io.github.iscram12.modularassembly.station.StationRouter.Role;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Some machines from other mods find the right sub-recipe of a sequenced assembly but build their result from the
 * recipe's listed output instead of Create's rolled result. The item that comes out is the recipe's in-between item
 * without Create's assembly progress, so it belongs to no recipe any more. Create: Enchantment Industry 2.5.4b's
 * Printer does this.
 * <p>
 * A station knows what it left for its machine: the item and its recipe ({@link Placed}). When the machine hands back
 * that recipe's bare in-between item instead, the station asks Create for the result the step should have had, the
 * same way Create's own machines do ({@link SequencedAssemblyRecipe#getRecipes} and
 * {@link ProcessingRecipe#rollResults}): the in-between item with the next step's progress, or, after the last step,
 * a roll of the recipe's results. Nothing else is ever changed.
 */
final class ProgressRepair {
    /** Recipe types already reported in the log this run, so the warning comes once per type. */
    private static final Set<ResourceLocation> WARNED = ConcurrentHashMap.newKeySet();

    /**
     * The item a station left for its machine, as it was before the machine worked on it.
     *
     * @param recipe the sequenced assembly recipe the item is part of
     * @param item   a copy of the item, one of it
     */
    record Placed(ResourceLocation recipe, ItemStack item) {
    }

    /** What a repair gives back, and the step that dropped the progress. */
    record Repair(ItemStack result, SequencedRecipe<?> step) {
        ResourceLocation stepType() {
            return BuiltInRegistries.RECIPE_TYPE.getKey(step.getRecipe().getType());
        }

        /** For the log: the repaired in-between item with its progress, or the finished result. */
        String describe() {
            SequencedAssembly progress = result.get(AllDataComponents.SEQUENCED_ASSEMBLY);
            String name = result.getHoverName().getString();
            return progress != null ? name + " at " + Math.round(progress.progress() * 100) + "%"
                : name + " (recipe finished)";
        }
    }

    private ProgressRepair() {
    }

    /**
     * The item the machine should have made from {@code placed}, when {@code stack} is the bare in-between item of the
     * same recipe and the step it skipped is one this station does. Null in every other case.
     */
    @Nullable
    static Repair repair(Level level, Role role, Placed placed, ItemStack stack) {
        if (role.exit() || stack.getCount() != 1 || stack.has(AllDataComponents.SEQUENCED_ASSEMBLY)) {
            return null;
        }
        if (!(level.getRecipeManager().byKey(placed.recipe()).map(RecipeHolder::value).orElse(null)
            instanceof SequencedAssemblyRecipe recipe) || recipe.getSequence().isEmpty()) {
            return null;
        }
        if (recipe.getTransitionalItem().getItem() != stack.getItem() || recipe.getIngredient().test(stack)) {
            // Not this recipe's in-between item, or one that is also a base item and so starts the recipe anew.
            return null;
        }
        SequencedAssembly progress = placed.item().get(AllDataComponents.SEQUENCED_ASSEMBLY);
        if (progress != null && !progress.id().equals(placed.recipe())) {
            return null;
        }
        int counter = progress != null ? progress.step() : 0;
        SequencedRecipe<?> step = recipe.getSequence().get(counter % recipe.getSequence().size());
        if (!role.addresses().contains(role.resolver().stepAddress(StepNamers.name(step)))) {
            return null;
        }
        ItemStack result = createResult(level, placed, step);
        return result.isEmpty() ? null : new Repair(result, step);
    }

    /**
     * Create's own result for the step: {@code getRecipes} sets the step's next result to the recipe's advance, and
     * {@code rollResults} hands it out, exactly as for Create's machines.
     */
    @SuppressWarnings("unchecked")
    private static ItemStack createResult(Level level, Placed placed, SequencedRecipe<?> step) {
        RecipeType<ProcessingRecipe<?, ?>> type = (RecipeType<ProcessingRecipe<?, ?>>) step.getRecipe().getType();
        Class<ProcessingRecipe<?, ?>> recipeClass = (Class<ProcessingRecipe<?, ?>>) (Class<?>) ProcessingRecipe.class;
        List<RecipeHolder<ProcessingRecipe<?, ?>>> found = SequencedAssemblyRecipe.getRecipes(level, placed.item(),
            type, recipeClass, holder -> holder.id().equals(placed.recipe()));
        if (found.isEmpty()) {
            return ItemStack.EMPTY;
        }
        List<ItemStack> results = found.getFirst().value().rollResults(level.random);
        return results.isEmpty() ? ItemStack.EMPTY : results.getFirst().copy();
    }

    /** Warns once per recipe type and run that its machine drops the progress. */
    static void warnOnce(Repair repair) {
        ResourceLocation type = repair.stepType();
        if (type != null && WARNED.add(type)) {
            ModularAssembly.LOGGER.warn("Machines for {} steps return the in-between item of a sequenced assembly "
                + "without Create's assembly progress (a bug in the mod that adds them). Assembly Packager stations put "
                + "the progress back; on a belt or a Depot without a station the item stays stuck.", type);
        }
    }
}
