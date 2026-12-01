// Create: Modular Assembly - where an item stands in its sequenced assembly.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.step;

import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import net.minecraft.resources.ResourceLocation;

/**
 * The next step an item needs.
 *
 * @param recipeId the sequenced assembly recipe
 * @param counter  Create's step counter: steps already done, counted through all loops
 * @param next     the sub-recipe that comes next
 */
public record AssemblyStep(ResourceLocation recipeId, SequencedAssemblyRecipe recipe, int counter, SequencedRecipe<?> next) {
    /** Steps in one loop. */
    public int stepsPerLoop() {
        return recipe.getSequence().size();
    }

    /** All steps over all loops. */
    public int totalSteps() {
        return stepsPerLoop() * recipe.getLoops();
    }

    /** Position of the next step inside its loop, counted from 0. */
    public int indexInLoop() {
        return counter % stepsPerLoop();
    }

    /** The loop the next step belongs to, counted from 0. */
    public int loop() {
        return counter / stepsPerLoop();
    }

    /** True when the item has not started the recipe yet (a base item). */
    public boolean isFirst() {
        return counter == 0;
    }
}
