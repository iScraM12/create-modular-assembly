// Create: Modular Assembly - client-only entry points, called from common code only on the client.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.client;

import io.github.iscram12.modularassembly.book.BookTable;
import io.github.iscram12.modularassembly.station.AssemblyPackagerBlockEntity;
import java.util.List;
import java.util.UUID;
import net.createmod.catnip.gui.ScreenOpener;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

public final class ClientHooks {
    private ClientHooks() {
    }

    public static void openScreen(AssemblyPackagerBlockEntity be) {
        ScreenOpener.open(new AssemblyPackagerScreen(be));
    }

    public static void openBookEditor(UUID id, BookTable table) {
        ScreenOpener.open(new AddressBookScreen(id, table));
    }

    /** The server's answer to an item dropped on a station's screen: the steps it stands for. */
    public static void stepsForItem(ItemStack item, List<String> addresses) {
        if (Minecraft.getInstance().screen instanceof AssemblyPackagerScreen screen) {
            screen.onStepsForItem(item, addresses);
        }
    }
}
