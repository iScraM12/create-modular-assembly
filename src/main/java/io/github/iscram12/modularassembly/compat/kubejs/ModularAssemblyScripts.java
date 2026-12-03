// Create: Modular Assembly - address helpers for KubeJS server scripts.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.compat.kubejs;

import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import io.github.iscram12.modularassembly.address.Addresses;
import io.github.iscram12.modularassembly.naming.StepNamers;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlockEntity;
import io.github.iscram12.modularassembly.station.StationRouter;
import io.github.iscram12.modularassembly.step.AssemblyStep;
import io.github.iscram12.modularassembly.step.StepReader;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

/**
 * The global {@code ModularAssembly} in server scripts. Automatic addresses are the ones a packager without an Address
 * Book uses; {@link #addressAt} gives what a given packager (with its book) would use.
 * <pre>{@code
 * ModularAssembly.nextStep(item)            // 'deploy/cogwheel', or null if the item is not mid-assembly
 * ModularAssembly.firstSteps(item)          // ['deploy/cogwheel'] for a base item, one per recipe it starts
 * ModularAssembly.recipeSteps('create:sequenced_assembly/precision_mechanism') // its steps in order
 * ModularAssembly.stationAddress(level, pos) // the address a packager serves, or null
 * ModularAssembly.addressAt(level, pos, item) // where that packager would send the item's next step
 * }</pre>
 */
public final class ModularAssemblyScripts {
    private ModularAssemblyScripts() {
    }

    /** The automatic address of the item's next step, or null if it is not an incomplete item. */
    @Nullable
    public static String nextStep(ItemStack item) {
        RecipeManager recipes = recipes();
        return recipes == null ? null : StepReader.next(recipes, item)
            .map(step -> Addresses.AUTOMATIC.stepAddress(StepNamers.name(step.next()))).orElse(null);
    }

    /** The automatic addresses of the first steps of every recipe this base item starts. */
    public static List<String> firstSteps(ItemStack item) {
        RecipeManager recipes = recipes();
        List<String> steps = new ArrayList<>();
        if (recipes != null) {
            for (AssemblyStep step : StepReader.firstSteps(recipes, item)) {
                steps.add(Addresses.AUTOMATIC.stepAddress(StepNamers.name(step.next())));
            }
        }
        return steps;
    }

    /** The automatic addresses of a sequenced assembly recipe's steps, in order (one loop); empty if unknown. */
    public static List<String> recipeSteps(String recipeId) {
        RecipeManager recipes = recipes();
        ResourceLocation id = ResourceLocation.tryParse(recipeId);
        List<String> steps = new ArrayList<>();
        if (recipes != null && id != null && recipes.byKey(id).orElse(null) instanceof
            net.minecraft.world.item.crafting.RecipeHolder<?> holder
            && holder.value() instanceof SequencedAssemblyRecipe recipe) {
            for (SequencedRecipe<?> step : recipe.getSequence()) {
                steps.add(Addresses.AUTOMATIC.stepAddress(StepNamers.name(step)));
            }
        }
        return steps;
    }

    /** The address the Assembly Packager at this position serves (with its Address Book), or null. */
    @Nullable
    public static String stationAddress(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof AssemblyPackagerBlockEntity packager) {
            String address = packager.effectiveStation();
            return address.isEmpty() ? null : address;
        }
        return null;
    }

    /**
     * Where the Assembly Packager at this position would send the item's next step, with its Address Book (renames,
     * lines, a recipe's own address); null if there is no packager or the item is not an incomplete item.
     */
    @Nullable
    public static String addressAt(Level level, BlockPos pos, ItemStack item) {
        if (!(level.getBlockEntity(pos) instanceof AssemblyPackagerBlockEntity packager)) {
            return null;
        }
        return StepReader.next(level.getRecipeManager(), item)
            .map(step -> packager.resolver().stepAddress(StationRouter.pick(step.next(), List.of()), step.recipeId(),
                step.indexInLoop()))
            .orElse(null);
    }

    @Nullable
    private static RecipeManager recipes() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : server.getRecipeManager();
    }
}
