// Create: Modular Assembly - client-only entry points, called from common code only on the client.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.client;

import io.github.iscram12.modularassembly.station.AssemblyPackagerBlockEntity;
import net.createmod.catnip.gui.ScreenOpener;

public final class ClientHooks {
    private ClientHooks() {
    }

    public static void openScreen(AssemblyPackagerBlockEntity be) {
        ScreenOpener.open(new AssemblyPackagerScreen(be));
    }
}
