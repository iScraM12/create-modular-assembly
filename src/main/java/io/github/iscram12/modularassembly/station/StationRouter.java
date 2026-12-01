// Create: Modular Assembly - decides what a station does with an item in front of it.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.station;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import io.github.iscram12.modularassembly.address.AddressResolver;
import io.github.iscram12.modularassembly.address.Addresses;
import io.github.iscram12.modularassembly.naming.StepNamers;
import io.github.iscram12.modularassembly.naming.TokenIndex;
import io.github.iscram12.modularassembly.step.AssemblyStep;
import io.github.iscram12.modularassembly.step.StepReader;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.jetbrains.annotations.Nullable;

/**
 * The routing rules of a station, in order:
 * <ol>
 * <li>An incomplete item stays when its next step has this station's address (the machine has not worked on it yet,
 * or the recipe repeats the step); otherwise it is sent to the address of its next step.</li>
 * <li>A base item stays when a recipe it starts has its first step here; the machine will start it.</li>
 * <li>Anything else that came out of the recipe this station last worked on is finished: the recipe's main result goes
 * to the output address, any other result to the scrap address.</li>
 * <li>Without that memory (an item put on the Depot by hand, or one finished before the station saw it), the main
 * result of a recipe whose last step is done here still goes to the output address.</li>
 * <li>Everything else is left alone.</li>
 * </ol>
 * Rule 2 comes before rule 3 so that a stack of base items waiting at the first station is not mistaken for scrap.
 */
public final class StationRouter {
    public enum Action {
        /** Leave the item for the machine. */
        STAY,
        /** Pack the item and send it to {@link Route#address()}. */
        SEND,
        /** Not an item this station knows what to do with; leave it alone. */
        IGNORE
    }

    /**
     * @param address the next address, for STAY and SEND
     * @param recipe  the recipe of an incomplete item, so the station can tell its finished product from scrap later
     */
    public record Route(Action action, @Nullable String address, @Nullable ResourceLocation recipe) {
        static final Route IGNORE = new Route(Action.IGNORE, null, null);
    }

    private StationRouter() {
    }

    public static Route route(RecipeManager recipes, HolderLookup.Provider registries, String station,
                              @Nullable ResourceLocation lastRecipe, ItemStack stack) {
        AddressResolver resolver = Addresses.current();

        Optional<AssemblyStep> next = StepReader.next(recipes, stack);
        if (next.isPresent()) {
            AssemblyStep step = next.get();
            String address = resolver.stepAddress(StepNamers.name(step.next()));
            return new Route(address.equals(station) ? Action.STAY : Action.SEND, address, step.recipeId());
        }
        if (stack.has(AllDataComponents.SEQUENCED_ASSEMBLY)) {
            // Assembly data for a recipe that no longer exists (a removed or changed recipe).
            return Route.IGNORE;
        }

        for (AssemblyStep first : StepReader.firstSteps(recipes, stack)) {
            String address = resolver.stepAddress(StepNamers.name(first.next()));
            if (address.equals(station)) {
                return new Route(Action.STAY, address, null);
            }
        }

        if (lastRecipe != null) {
            Optional<SequencedAssemblyRecipe> recipe = recipes.byKey(lastRecipe)
                .map(holder -> holder.value() instanceof SequencedAssemblyRecipe sequenced ? sequenced : null);
            if (recipe.isPresent()) {
                String word = TokenIndex.item(BuiltInRegistries.ITEM.getKey(stack.getItem()));
                if (ItemStack.isSameItem(recipe.get().getResultItem(registries), stack)) {
                    return new Route(Action.SEND, resolver.outputAddress(word), null);
                }
                for (ProcessingOutput output : recipe.get().resultPool) {
                    if (ItemStack.isSameItem(output.getStack(), stack)) {
                        return new Route(Action.SEND, resolver.scrapAddress(word), null);
                    }
                }
            }
        }

        for (RecipeHolder<SequencedAssemblyRecipe> holder : StepReader.all(recipes)) {
            SequencedAssemblyRecipe recipe = holder.value();
            if (recipe.getSequence().isEmpty() || !ItemStack.isSameItem(recipe.getResultItem(registries), stack)) {
                continue;
            }
            if (resolver.stepAddress(StepNamers.name(recipe.getSequence().getLast())).equals(station)) {
                String word = TokenIndex.item(BuiltInRegistries.ITEM.getKey(stack.getItem()));
                return new Route(Action.SEND, resolver.outputAddress(word), null);
            }
        }
        return Route.IGNORE;
    }

    /**
     * The recipe an item arriving at this station belongs to: the recipe of an incomplete item, or the recipe a base
     * item starts here. The station remembers it from the moment of unpacking, because a fast machine can finish the
     * item before the station looks at it again.
     */
    @Nullable
    public static ResourceLocation recipeOnArrival(RecipeManager recipes, String station, ItemStack stack) {
        Optional<AssemblyStep> next = StepReader.next(recipes, stack);
        if (next.isPresent()) {
            return next.get().recipeId();
        }
        AddressResolver resolver = Addresses.current();
        for (AssemblyStep first : StepReader.firstSteps(recipes, stack)) {
            if (resolver.stepAddress(StepNamers.name(first.next())).equals(station)) {
                return first.recipeId();
            }
        }
        return null;
    }
}
