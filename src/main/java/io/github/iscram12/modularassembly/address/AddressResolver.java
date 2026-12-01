// Create: Modular Assembly - turns a step key into a package address.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.address;

import io.github.iscram12.modularassembly.naming.StepKey;

/**
 * Every address lookup goes through a resolver: the automatic scheme, or an Address Book's version of it.
 */
public interface AddressResolver {
    String stepAddress(StepKey key);

    String outputAddress(String itemWord);

    String scrapAddress(String itemWord);

    /** A step's address here, given its automatic address. Stations store the automatic one and ask this. */
    default String fromAutomatic(String automaticStepAddress) {
        return automaticStepAddress;
    }
}
