// Create: Modular Assembly - step type definitions from KubeJS scripts.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.compat.kubejs;

import dev.latvian.mods.kubejs.event.KubeEvent;
import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.naming.StepTypes;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code ModularAssemblyEvents.stepTypes(event => ...)}, fired on every datapack reload, after the datapack step type
 * files are read. Each call sets one field of a recipe type's definition, keeping the others (from a datapack file,
 * or the defaults):
 * <pre>{@code
 * ModularAssemblyEvents.stepTypes(event => {
 *   event.word('createaddition:rolling', 'roll')        // step word in addresses: roll/<ingredient>
 *   event.machine('createaddition:rolling', 'createaddition:rolling_mill') // the item that sets a station
 *   event.ingredient('createaddition:rolling', false)    // address without ingredient: roll
 *   event.remove('createaddition:rolling')               // back to the automatic name
 * })
 * }</pre>
 */
public class StepTypesKubeEvent implements KubeEvent {
    private final Map<ResourceLocation, StepTypes.Definition> definitions;

    public StepTypesKubeEvent(Map<ResourceLocation, StepTypes.Definition> fromFiles) {
        this.definitions = new HashMap<>(fromFiles);
    }

    public void word(String recipeType, String word) {
        update(recipeType, definition -> new StepTypes.Definition(definition.recipeType(),
            Optional.ofNullable(word).filter(text -> !text.isBlank()), definition.ingredient(), definition.machine()));
    }

    public void machine(String recipeType, String item) {
        ResourceLocation machine = ResourceLocation.tryParse(item);
        if (machine == null) {
            ModularAssembly.LOGGER.warn("Step type script: '{}' is not an item id", item);
            return;
        }
        update(recipeType, definition -> new StepTypes.Definition(definition.recipeType(), definition.word(),
            definition.ingredient(), Optional.of(machine)));
    }

    public void ingredient(String recipeType, boolean ingredient) {
        update(recipeType, definition -> new StepTypes.Definition(definition.recipeType(), definition.word(),
            ingredient, definition.machine()));
    }

    public void remove(String recipeType) {
        ResourceLocation type = ResourceLocation.tryParse(recipeType);
        if (type != null) {
            definitions.remove(type);
        }
    }

    Map<ResourceLocation, StepTypes.Definition> result() {
        return definitions;
    }

    private void update(String recipeType, java.util.function.UnaryOperator<StepTypes.Definition> change) {
        ResourceLocation type = ResourceLocation.tryParse(recipeType);
        if (type == null) {
            ModularAssembly.LOGGER.warn("Step type script: '{}' is not a recipe type id", recipeType);
            return;
        }
        StepTypes.Definition current = definitions.getOrDefault(type,
            new StepTypes.Definition(type, Optional.empty(), true, Optional.empty()));
        definitions.put(type, change.apply(current));
    }
}
