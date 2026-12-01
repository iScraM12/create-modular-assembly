// Create: Modular Assembly - items.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.registry;

import static io.github.iscram12.modularassembly.ModularAssembly.REGISTRATE;

import com.tterrag.registrate.util.entry.ItemEntry;
import io.github.iscram12.modularassembly.book.AddressBookItem;

public final class MAItems {
    public static final ItemEntry<AddressBookItem> ADDRESS_BOOK = REGISTRATE
        .item("address_book", AddressBookItem::new)
        .properties(p -> p.stacksTo(1))
        .register();

    private MAItems() {
    }

    /** Loads the class, so the entries are queued before the registry events fire. */
    public static void init() {
    }
}
