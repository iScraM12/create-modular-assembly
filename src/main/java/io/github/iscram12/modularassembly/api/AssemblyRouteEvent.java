// Create: Modular Assembly - fired right before an Assembly Packager addresses a package.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.api;

import io.github.iscram12.modularassembly.book.BookTable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * Fired on {@code NeoForge.EVENT_BUS}, on the server, right before an Assembly Packager packs an item and addresses
 * it. A listener can change the address with {@link #setAddress(String)}, or cancel the event to keep the item where
 * it is for now; the packager asks again a few ticks later. KubeJS can listen to it as a native event.
 */
public class AssemblyRouteEvent extends Event implements ICancellableEvent {
    /** Why the item is being sent. */
    public enum Kind {
        /** To the station of its next step. */
        STEP,
        /** A finished product, to the output address. */
        OUTPUT,
        /** Salvage from a failed run, to the scrap address. */
        SCRAP,
        /** A base item, from a start station to the recipe's first step. */
        START,
        /** An item that is not part of any assembly the station knows, to its Address Book's default address. */
        UNKNOWN
    }

    private final Level level;
    private final BlockPos pos;
    private final String station;
    private final ItemStack item;
    private final Kind kind;
    private String address;

    public AssemblyRouteEvent(Level level, BlockPos pos, String station, ItemStack item, Kind kind, String address) {
        this.level = level;
        this.pos = pos.immutable();
        this.station = station;
        this.item = item.copy();
        this.kind = kind;
        this.address = address;
    }

    public Level getLevel() {
        return level;
    }

    /** The packager's position. */
    public BlockPos getPos() {
        return pos;
    }

    /** The address of the step the packager serves; empty for a start station or the exit of a cutting station. */
    public String getStation() {
        return station;
    }

    /** A copy of the item about to be packed; changing it has no effect. */
    public ItemStack getItem() {
        return item;
    }

    public Kind getKind() {
        return kind;
    }

    public String getAddress() {
        return address;
    }

    /** Sends the item to another address. Wildcard characters are removed; an empty address is ignored. */
    public void setAddress(String address) {
        String clean = BookTable.clean(address, 128);
        if (!clean.isEmpty()) {
            this.address = clean;
        }
    }
}
