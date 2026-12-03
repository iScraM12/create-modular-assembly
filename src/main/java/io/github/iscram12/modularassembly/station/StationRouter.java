// Create: Modular Assembly - decides what a station does with an item in front of it.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.station;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import io.github.iscram12.modularassembly.address.AddressResolver;
import io.github.iscram12.modularassembly.api.AssemblyRouteEvent;
import io.github.iscram12.modularassembly.naming.StepKey;
import io.github.iscram12.modularassembly.naming.StepNamers;
import io.github.iscram12.modularassembly.naming.TokenIndex;
import io.github.iscram12.modularassembly.step.AssemblyStep;
import io.github.iscram12.modularassembly.step.StepReader;
import java.util.List;
import java.util.Optional;
import java.util.Set;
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
 * <p>
 * A station's exit (the packager at a Saw's output Depot) has no machine of its own: it never keeps an item, skips
 * rule 2, and sends every incomplete item on, also back to its own step when the recipe repeats it.
 */
public final class StationRouter {
    public enum Action {
        /** Leave the item for the machine. */
        STAY,
        /** Pack the item and send it to {@link Route#address()}. */
        SEND,
        /** Not an item this station knows what to do with, and its Address Book names no default: leave it alone. */
        IGNORE
    }

    /**
     * What a packager stands for.
     *
     * @param addresses the step addresses done here, as the resolver names them; empty for a station not set yet
     * @param exit      true for a packager that only sends items on (at a Saw's output), false for a station with a
     *                  machine
     * @param resolver  how this packager names addresses: automatic, or by its Address Book
     * @param choices   the ingredient words picked for the item in front of the packager, where a step offers a
     *                  choice (Track: {@code nuggets_zinc}); they came with its package from the start station
     */
    public record Role(Set<String> addresses, boolean exit, AddressResolver resolver, List<String> choices) {
        public Role {
            choices = List.copyOf(choices);
        }

        public static Role station(String address, AddressResolver resolver) {
            return new Role(address.isEmpty() ? Set.of() : Set.of(address), false, resolver, List.of());
        }

        public Role withChoices(List<String> newChoices) {
            return new Role(addresses, exit, resolver, newChoices);
        }
    }

    /**
     * @param address the next address, for STAY and SEND
     * @param recipe  the recipe of an incomplete item, so the station can tell its finished product from scrap later
     * @param kind    why a SEND goes out: to a step, to output, to scrap, or to the book's default address
     */
    public record Route(Action action, @Nullable String address, @Nullable ResourceLocation recipe,
                        @Nullable AssemblyRouteEvent.Kind kind) {
        static final Route IGNORE = new Route(Action.IGNORE, null, null, null);
    }

    private StationRouter() {
    }

    public static Route route(RecipeManager recipes, HolderLookup.Provider registries, Role role,
                              @Nullable ResourceLocation lastRecipe, ItemStack stack) {
        AddressResolver resolver = role.resolver();

        Optional<AssemblyStep> next = StepReader.next(recipes, stack);
        if (next.isPresent()) {
            AssemblyStep step = next.get();
            String address = stepAddress(role, step);
            boolean stay = !role.exit() && doesHere(role, step);
            return new Route(stay ? Action.STAY : Action.SEND, address, step.recipeId(), AssemblyRouteEvent.Kind.STEP);
        }
        if (stack.has(AllDataComponents.SEQUENCED_ASSEMBLY)) {
            // Assembly data for a recipe that no longer exists (a removed or changed recipe).
            return unknown(role);
        }

        if (!role.exit()) {
            for (AssemblyStep first : StepReader.firstSteps(recipes, stack)) {
                if (doesHere(role, first)) {
                    return new Route(Action.STAY, stepAddress(role, first), null, null);
                }
            }
        }

        if (lastRecipe != null) {
            Optional<SequencedAssemblyRecipe> recipe = recipes.byKey(lastRecipe)
                .map(holder -> holder.value() instanceof SequencedAssemblyRecipe sequenced ? sequenced : null);
            if (recipe.isPresent()) {
                String word = TokenIndex.item(BuiltInRegistries.ITEM.getKey(stack.getItem()));
                if (ItemStack.isSameItem(recipe.get().getResultItem(registries), stack)) {
                    return new Route(Action.SEND, resolver.outputAddress(word), null, AssemblyRouteEvent.Kind.OUTPUT);
                }
                for (ProcessingOutput output : recipe.get().resultPool) {
                    if (ItemStack.isSameItem(output.getStack(), stack)) {
                        return new Route(Action.SEND, resolver.scrapAddress(word), null, AssemblyRouteEvent.Kind.SCRAP);
                    }
                }
            }
        }

        for (RecipeHolder<SequencedAssemblyRecipe> holder : StepReader.all(recipes)) {
            SequencedAssemblyRecipe recipe = holder.value();
            if (recipe.getSequence().isEmpty() || !ItemStack.isSameItem(recipe.getResultItem(registries), stack)) {
                continue;
            }
            if (doesHere(role, holder.id(), recipe.getSequence().size() - 1, recipe.getSequence().getLast())) {
                String word = TokenIndex.item(BuiltInRegistries.ITEM.getKey(stack.getItem()));
                return new Route(Action.SEND, resolver.outputAddress(word), null, AssemblyRouteEvent.Kind.OUTPUT);
            }
        }
        return unknown(role);
    }

    /**
     * Routes an item on a packager that knows several recipes it may have come from (an exit catching items from a
     * belt), newest first: an incomplete item by its own progress, a finished one as output or scrap of the first of
     * these recipes it belongs to.
     */
    public static Route route(RecipeManager recipes, HolderLookup.Provider registries, Role role,
                              java.util.Collection<ResourceLocation> knownRecipes, ItemStack stack) {
        Route plain = route(recipes, registries, role, (ResourceLocation) null, stack);
        if (plain.action() == Action.STAY || plain.kind() == AssemblyRouteEvent.Kind.STEP) {
            return plain;
        }
        for (ResourceLocation known : knownRecipes) {
            Route route = route(recipes, registries, role, known, stack);
            if (route.kind() == AssemblyRouteEvent.Kind.OUTPUT || route.kind() == AssemblyRouteEvent.Kind.SCRAP) {
                return route;
            }
        }
        return plain;
    }

    /** Anything else goes to the Address Book's default address, if it names one; otherwise it blocks the station. */
    private static Route unknown(Role role) {
        String address = role.resolver().unknownAddress();
        return address.isEmpty() ? Route.IGNORE
            : new Route(Action.SEND, address, null, AssemblyRouteEvent.Kind.UNKNOWN);
    }

    /** The name a step has for this item: the choice picked for it (zinc nuggets), else the first choice. */
    public static StepKey pick(SequencedRecipe<?> step, List<String> choices) {
        for (StepNamers.Choice choice : StepNamers.choices(step)) {
            if (choice.pickedIn(choices)) {
                return choice.key();
            }
        }
        return StepNamers.name(step);
    }

    /** The address a step is sent to, for the item in front of this packager (with the recipe's own address, if any). */
    public static String stepAddress(Role role, AssemblyStep step) {
        return role.resolver().stepAddress(pick(step.next(), role.choices()), step.recipeId(), step.indexInLoop());
    }

    public static boolean doesHere(Role role, AssemblyStep step) {
        return doesHere(role, step.recipeId(), step.indexInLoop(), step.next());
    }

    /**
     * Whether this station does the step for the item in front of it: the choice picked for the item is done here,
     * or, when nothing was picked for this step, any of its choices is (a zinc-nugget station also takes a Track item
     * put down by hand).
     */
    public static boolean doesHere(Role role, ResourceLocation recipe, int index, SequencedRecipe<?> step) {
        List<StepNamers.Choice> all = StepNamers.choices(step);
        boolean picked = all.stream().anyMatch(choice -> choice.pickedIn(role.choices()));
        for (StepNamers.Choice choice : all) {
            if ((!picked || choice.pickedIn(role.choices()))
                && role.addresses().contains(role.resolver().stepAddress(choice.key(), recipe, index))) {
                return true;
            }
        }
        return false;
    }

    /**
     * The recipe an item arriving at one of these steps belongs to: the recipe of an incomplete item, or the recipe a
     * base item starts here. The station remembers it from the moment of unpacking, because a fast machine can finish
     * the item before the station looks at it again.
     */
    @Nullable
    public static ResourceLocation recipeOnArrival(RecipeManager recipes, Role role, ItemStack stack) {
        Optional<AssemblyStep> next = StepReader.next(recipes, stack);
        if (next.isPresent()) {
            return next.get().recipeId();
        }
        for (AssemblyStep first : StepReader.firstSteps(recipes, stack)) {
            if (doesHere(role, first)) {
                return first.recipeId();
            }
        }
        return null;
    }
}
