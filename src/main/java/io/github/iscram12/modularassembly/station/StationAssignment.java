// Create: Modular Assembly - finds the station addresses an item can stand for.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.station;

import com.simibubi.create.content.processing.sequenced.IAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import io.github.iscram12.modularassembly.address.AddressResolver;
import io.github.iscram12.modularassembly.address.Addresses;
import io.github.iscram12.modularassembly.naming.StepKey;
import io.github.iscram12.modularassembly.naming.StepNamers;
import io.github.iscram12.modularassembly.naming.StepTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import io.github.iscram12.modularassembly.step.StepReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

/**
 * A player tells an Assembly Packager which step it serves by clicking it with something that stands for the step:
 * the item a step uses (a Cogwheel for "deploy a Cogwheel"), a filled bucket for a filling step, or the machine for a
 * step that uses nothing (a Mechanical Press for pressing; for a datapack step type without ingredient, its machine).
 * An item can fit several steps; the packager then cycles through them on each click. Stations store the automatic
 * address; an Address Book renames it when the packager uses one.
 */
public final class StationAssignment {
    private StationAssignment() {
    }

    /** Every automatic step address the item can stand for, in recipe order, without duplicates. */
    public static List<String> candidates(RecipeManager recipes, ItemStack held) {
        AddressResolver resolver = Addresses.AUTOMATIC;
        Optional<FluidStack> fluid = FluidUtil.getFluidContained(held).filter(stack -> !stack.isEmpty());
        Set<String> addresses = new LinkedHashSet<>();
        for (RecipeHolder<SequencedAssemblyRecipe> holder : StepReader.all(recipes)) {
            for (SequencedRecipe<?> step : holder.value().getSequence()) {
                if (standsFor(step, held, fluid)) {
                    addresses.add(resolver.stepAddress(keyFor(step, held)));
                }
            }
        }
        return new ArrayList<>(addresses);
    }

    /**
     * The per-recipe keys of a book ({@link io.github.iscram12.modularassembly.address.RecipeKeys}) whose step the item
     * stands for, so clicking with it can also pick a step one recipe sends to its own station.
     */
    public static List<String> recipeKeys(RecipeManager recipes, ItemStack held, java.util.Collection<String> keys) {
        Optional<FluidStack> fluid = FluidUtil.getFluidContained(held).filter(stack -> !stack.isEmpty());
        List<String> found = new ArrayList<>();
        for (String key : keys) {
            io.github.iscram12.modularassembly.address.RecipeKeys.parse(key)
                .flatMap(parsed -> recipes.byKey(parsed.recipe())
                    .map(holder -> holder.value() instanceof SequencedAssemblyRecipe recipe
                        && parsed.index() < recipe.getSequence().size() ? recipe.getSequence().get(parsed.index()) : null))
                .filter(step -> standsFor(step, held, fluid))
                .ifPresent(step -> found.add(key));
        }
        return found;
    }

    /**
     * Every automatic step address a machine does to the items below it: steps the machine is required for (or the
     * machine a datapack step type names), whose item ingredient is the machine's held item (a Deployer's), whose fluid
     * is in its tank (a Spout's), or that need neither. Used when a line is paired, to tick the steps of its machines.
     */
    public static List<String> forMachine(RecipeManager recipes, ItemStack machine, ItemStack held,
                                          Optional<FluidStack> fluid) {
        AddressResolver resolver = Addresses.AUTOMATIC;
        Set<String> addresses = new LinkedHashSet<>();
        for (RecipeHolder<SequencedAssemblyRecipe> holder : StepReader.all(recipes)) {
            for (SequencedRecipe<?> sequenced : holder.value().getSequence()) {
                IAssemblyRecipe step = sequenced.getAsAssemblyRecipe();
                StepTypes.Definition definition =
                    StepTypes.get(BuiltInRegistries.RECIPE_TYPE.getKey(sequenced.getRecipe().getType()));
                Set<ItemLike> machines = new HashSet<>();
                step.addRequiredMachines(machines);
                boolean byMachine = machines.stream().anyMatch(required -> machine.is(required.asItem()))
                    || (definition != null && definition.machine().isPresent()
                    && machine.is(BuiltInRegistries.ITEM.get(definition.machine().get())));
                if (!byMachine) {
                    continue;
                }
                List<Ingredient> items = new ArrayList<>();
                step.addAssemblyIngredients(items);
                items.removeIf(ingredient -> ingredient == null || ingredient.isEmpty());
                List<SizedFluidIngredient> fluids = new ArrayList<>();
                step.addAssemblyFluidIngredients(fluids);
                boolean fits;
                if (definition != null && !definition.ingredient()) {
                    fits = true;
                } else if (!items.isEmpty()) {
                    fits = !held.isEmpty() && items.stream().anyMatch(ingredient -> ingredient.test(held));
                } else if (!fluids.isEmpty()) {
                    fits = fluid.isPresent() && fluids.stream().anyMatch(ingredient -> ingredient.ingredient().test(fluid.get()));
                } else {
                    fits = true;
                }
                if (fits) {
                    addresses.add(resolver.stepAddress(held.isEmpty() ? StepNamers.name(sequenced)
                        : keyFor(sequenced, held)));
                }
            }
        }
        return new ArrayList<>(addresses);
    }

    /** The step's name for this item: the choice it fits (zinc nuggets give {@code deploy/nuggets_zinc}). */
    static StepKey keyFor(SequencedRecipe<?> step, ItemStack held) {
        for (StepNamers.Choice choice : StepNamers.choices(step)) {
            if (choice.ingredient() != null && choice.ingredient().test(held)) {
                return choice.key();
            }
        }
        return StepNamers.name(step);
    }

    static boolean standsFor(SequencedRecipe<?> sequenced, ItemStack held, Optional<FluidStack> fluid) {
        IAssemblyRecipe step = sequenced.getAsAssemblyRecipe();
        StepTypes.Definition definition = StepTypes.get(BuiltInRegistries.RECIPE_TYPE.getKey(sequenced.getRecipe().getType()));
        if (definition != null && definition.machine().isPresent()
            && held.is(BuiltInRegistries.ITEM.get(definition.machine().get()))) {
            return true;
        }
        if (definition != null && !definition.ingredient()) {
            // The address leaves the ingredient out, so only the machine stands for the step.
            Set<ItemLike> machines = new HashSet<>();
            step.addRequiredMachines(machines);
            return machines.stream().anyMatch(machine -> held.is(machine.asItem()));
        }
        List<Ingredient> items = new ArrayList<>();
        step.addAssemblyIngredients(items);
        for (Ingredient ingredient : items) {
            if (ingredient != null && !ingredient.isEmpty() && ingredient.test(held)) {
                return true;
            }
        }
        List<SizedFluidIngredient> fluids = new ArrayList<>();
        step.addAssemblyFluidIngredients(fluids);
        if (fluid.isPresent()) {
            for (SizedFluidIngredient ingredient : fluids) {
                if (ingredient.ingredient().test(fluid.get())) {
                    return true;
                }
            }
        }
        if (items.isEmpty() && fluids.isEmpty()) {
            Set<ItemLike> machines = new HashSet<>();
            step.addRequiredMachines(machines);
            for (ItemLike machine : machines) {
                if (held.is(machine.asItem())) {
                    return true;
                }
            }
        }
        return false;
    }
}
