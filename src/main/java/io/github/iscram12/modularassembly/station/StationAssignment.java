// Create: Modular Assembly - finds the station addresses an item can stand for.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.station;

import com.simibubi.create.content.processing.sequenced.IAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import io.github.iscram12.modularassembly.address.AddressResolver;
import io.github.iscram12.modularassembly.address.Addresses;
import io.github.iscram12.modularassembly.naming.StepNamers;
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
 * step that uses nothing (a Mechanical Press for pressing). An item can fit several steps; the packager then cycles
 * through them on each click.
 */
public final class StationAssignment {
    private StationAssignment() {
    }

    /** Every step address the item can stand for, in recipe order, without duplicates. */
    public static List<String> candidates(RecipeManager recipes, ItemStack held) {
        AddressResolver resolver = Addresses.current();
        Optional<FluidStack> fluid = FluidUtil.getFluidContained(held).filter(stack -> !stack.isEmpty());
        Set<String> addresses = new LinkedHashSet<>();
        for (RecipeHolder<SequencedAssemblyRecipe> holder : StepReader.all(recipes)) {
            for (SequencedRecipe<?> step : holder.value().getSequence()) {
                if (standsFor(step.getAsAssemblyRecipe(), held, fluid)) {
                    addresses.add(resolver.stepAddress(StepNamers.name(step)));
                }
            }
        }
        return new ArrayList<>(addresses);
    }

    static boolean standsFor(IAssemblyRecipe step, ItemStack held, Optional<FluidStack> fluid) {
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
