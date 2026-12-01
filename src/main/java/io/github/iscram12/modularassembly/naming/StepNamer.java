// Create: Modular Assembly - names one kind of assembly step.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.naming;

import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import org.jetbrains.annotations.Nullable;

/**
 * Names a step of one recipe type. Mods register one in {@link StepNamers} when the automatic name is not good enough;
 * returning {@code null} falls back to the automatic name.
 */
@FunctionalInterface
public interface StepNamer {
    @Nullable
    StepKey name(SequencedRecipe<?> step);
}
