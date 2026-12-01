// Create: Modular Assembly - where Address Book tables are kept.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.book;

import com.mojang.serialization.Codec;
import io.github.iscram12.modularassembly.ModularAssembly;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * Every Address Book has an id, and its table lives here, saved with the world. Packagers link to a book by id, so
 * editing the book changes every packager that uses it, and the book itself is never used up. Clients keep a copy
 * of all tables (sent at login and on every change) for the screens.
 */
public final class AddressBooks extends SavedData {
    private static final String NAME = ModularAssembly.MOD_ID + "_address_books";
    private static final Codec<Map<UUID, BookTable>> TABLES_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, BookTable.CODEC);

    /** The client's copy, filled by the server. */
    private static volatile Map<UUID, BookTable> clientTables = Map.of();

    private final Map<UUID, BookTable> tables = new HashMap<>();

    public static AddressBooks get(MinecraftServer server) {
        return server.overworld().getDataStorage()
            .computeIfAbsent(new SavedData.Factory<>(AddressBooks::new, AddressBooks::load, null), NAME);
    }

    /** The table of a book, on either side; null for no book or an unknown id. */
    @Nullable
    public static BookTable lookup(@Nullable Level level, @Nullable UUID id) {
        if (id == null || level == null) {
            return null;
        }
        if (level.isClientSide()) {
            return clientTables.get(id);
        }
        MinecraftServer server = level.getServer();
        return server == null ? null : get(server).tables.get(id);
    }

    /** The client's copy of a book's table, for tooltips and screens. */
    @Nullable
    public static BookTable clientTable(UUID id) {
        return clientTables.get(id);
    }

    public static void setClientTables(Map<UUID, BookTable> tables, boolean replaceAll) {
        Map<UUID, BookTable> updated = replaceAll ? new HashMap<>() : new HashMap<>(clientTables);
        updated.putAll(tables);
        clientTables = Map.copyOf(updated);
    }

    public Map<UUID, BookTable> tables() {
        return Map.copyOf(tables);
    }

    @Nullable
    public BookTable table(UUID id) {
        return tables.get(id);
    }

    public void put(UUID id, BookTable table) {
        tables.put(id, table);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        TABLES_CODEC.encodeStart(NbtOps.INSTANCE, tables)
            .resultOrPartial(error -> ModularAssembly.LOGGER.error("Could not save Address Books: {}", error))
            .ifPresent(encoded -> tag.put("Books", encoded));
        return tag;
    }

    private static AddressBooks load(CompoundTag tag, HolderLookup.Provider registries) {
        AddressBooks books = new AddressBooks();
        if (tag.contains("Books", Tag.TAG_COMPOUND)) {
            TABLES_CODEC.parse(NbtOps.INSTANCE, tag.get("Books"))
                .resultOrPartial(error -> ModularAssembly.LOGGER.error("Could not load Address Books: {}", error))
                .ifPresent(books.tables::putAll);
        }
        return books;
    }
}
