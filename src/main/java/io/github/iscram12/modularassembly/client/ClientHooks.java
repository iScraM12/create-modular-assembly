// Create: Modular Assembly - client-only entry points, called from common code only on the client.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.client;

import io.github.iscram12.modularassembly.book.BookTable;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlockEntity;
import java.util.UUID;
import net.createmod.catnip.gui.ScreenOpener;

public final class ClientHooks {
    private ClientHooks() {
    }

    public static void openScreen(AssemblyPackagerBlockEntity be) {
        ScreenOpener.open(new AssemblyPackagerScreen(be));
    }

    public static void openBookEditor(UUID id, BookTable table) {
        ScreenOpener.open(new AddressBookScreen(id, table));
    }
}
