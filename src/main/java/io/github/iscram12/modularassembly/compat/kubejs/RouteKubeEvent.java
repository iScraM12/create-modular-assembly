// Create: Modular Assembly - the route event as KubeJS scripts see it.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.compat.kubejs;

import dev.latvian.mods.kubejs.event.KubeEvent;
import io.github.iscram12.modularassembly.api.AssemblyRouteEvent;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * {@code ModularAssemblyEvents.route(event => ...)}, fired right before an Assembly Packager packs an item.
 * {@code event.kind} is {@code "step"}, {@code "output"}, {@code "scrap"}, {@code "start"} or {@code "unknown"};
 * {@code event.address = "..."} sends the item elsewhere; {@code event.cancel()} keeps it where it is (it is tried
 * again on the packager's next look).
 */
public class RouteKubeEvent implements KubeEvent {
    private final AssemblyRouteEvent event;

    public RouteKubeEvent(AssemblyRouteEvent event) {
        this.event = event;
    }

    /** A copy of the item; changing it has no effect. */
    public ItemStack getItem() {
        return event.getItem();
    }

    public String getKind() {
        return event.getKind().name().toLowerCase(Locale.ROOT);
    }

    public String getAddress() {
        return event.getAddress();
    }

    /** Wildcard characters are removed; an empty address is ignored. */
    public void setAddress(String address) {
        event.setAddress(address);
    }

    /** The address of the step the sending packager serves; empty for a start station or an exit. */
    public String getStation() {
        return event.getStation();
    }

    public Level getLevel() {
        return event.getLevel();
    }

    public BlockPos getPos() {
        return event.getPos();
    }
}
