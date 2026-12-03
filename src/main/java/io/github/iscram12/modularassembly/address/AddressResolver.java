// Create: Modular Assembly - turns a step key into a package address.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.address;

import io.github.iscram12.modularassembly.naming.StepKey;

/**
 * Every address lookup goes through a resolver: the automatic scheme, or an Address Book's version of it.
 */
public interface AddressResolver {
    String stepAddress(StepKey key);

    /**
     * The address of one step of one recipe ({@code index} counted from 0 in the recipe's sequence). An Address Book
     * can give a single recipe's step its own address ({@link RecipeKeys}); otherwise the step's normal address.
     */
    default String stepAddress(StepKey key, @org.jetbrains.annotations.Nullable net.minecraft.resources.ResourceLocation recipe,
                               int index) {
        return stepAddress(key);
    }

    String outputAddress(String itemWord);

    String scrapAddress(String itemWord);

    /**
     * Where a station sends an item that is not part of any assembly it knows; empty means the item stays and blocks
     * the station (the automatic scheme). Set by an Address Book.
     */
    default String unknownAddress() {
        return "";
    }

    /** A step's address here, given its automatic address. Stations store the automatic one and ask this. */
    default String fromAutomatic(String automaticStepAddress) {
        return automaticStepAddress;
    }
}
