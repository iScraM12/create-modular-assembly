// Create: Modular Assembly - the name of one assembly step.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.naming;

import org.jetbrains.annotations.Nullable;

/**
 * What a step does, in address words: {@code deploying} + {@code cogwheel}, or {@code pressing} with no ingredient.
 * The resolver turns it into an address such as {@code assembly/deploying/cogwheel}.
 */
public record StepKey(String step, @Nullable String ingredient) {
    public StepKey {
        step = Tokens.sanitize(step);
        ingredient = ingredient == null || ingredient.isBlank() ? null : Tokens.sanitize(ingredient);
    }

    /** {@code deploying/cogwheel}, or {@code pressing} when the step uses no ingredient. */
    public String path() {
        return ingredient == null ? step : step + "/" + ingredient;
    }

    @Override
    public String toString() {
        return path();
    }
}
