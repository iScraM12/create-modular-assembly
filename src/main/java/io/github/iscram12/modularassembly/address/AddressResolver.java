// Create: Modular Assembly - turns a step key into a package address.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.address;

import io.github.iscram12.modularassembly.naming.StepKey;

/**
 * Every address lookup goes through a resolver, so the automatic scheme can later be replaced or overridden by the
 * manual table (the Address Book) without touching the rest of the mod.
 */
public interface AddressResolver {
    String stepAddress(StepKey key);

    String outputAddress(String itemWord);

    String scrapAddress(String itemWord);
}
