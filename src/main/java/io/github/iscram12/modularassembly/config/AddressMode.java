// Create: Modular Assembly - how addresses are chosen.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.config;

public enum AddressMode {
    /** Addresses are built from the step: assembly/deploying/cogwheel. */
    AUTOMATIC,
    /** Reserved: a manual table (the Address Book) renames steps. Not implemented yet; behaves like AUTOMATIC. */
    TABLE
}
