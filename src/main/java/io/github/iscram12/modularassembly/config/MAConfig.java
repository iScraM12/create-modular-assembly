// Create: Modular Assembly - server config.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config, {@code config/create_modular_assembly-server.toml}. */
public final class MAConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<String> ADDRESS_PREFIX;
    public static final ModConfigSpec.ConfigValue<String> OUTPUT_PATTERN;
    public static final ModConfigSpec.ConfigValue<String> SCRAP_PATTERN;
    public static final ModConfigSpec.BooleanValue REPAIR_PROGRESS;
    public static final ModConfigSpec.BooleanValue LOG_ROUTES;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("How packages of incomplete items are addressed").push("addresses");
        ADDRESS_PREFIX = builder
            .comment("Optional first part of every address, for example \"ma\" gives ma/deploy/cogwheel. Empty by default:",
                "Create's address fields hold only 25 characters, and longer addresses get shortened.",
                "Players rename addresses per factory with an Address Book instead.")
            .define("prefix", "");
        OUTPUT_PATTERN = builder
            .comment("Address of finished items, after the prefix. {item} is the item's address word. A Frogport set to output/* collects them all.")
            .define("output", "output/{item}");
        SCRAP_PATTERN = builder
            .comment("Address of scrap from a failed run, after the prefix. {item} is the item's address word. A Frogport set to scrap/* collects it all.")
            .define("scrap", "scrap/{item}");
        builder.pop();
        builder.comment("Working around other mods").push("compat");
        REPAIR_PROGRESS = builder
            .comment("Some machines from other mods (Create: Enchantment Industry 2.5.4b's Printer) drop Create's assembly",
                "progress when they do a step, so their in-between item belongs to no recipe. A station that knows what it",
                "left for its machine then adds the progress back, as Create's own machines would have.")
            .define("repairProgress", true);
        builder.pop();
        builder.comment("Help while the mod is being tested").push("debug");
        LOG_ROUTES = builder
            .comment("Write every package a station sends, and every item it leaves alone, to the log")
            .define("logRoutes", false);
        builder.pop();
        SPEC = builder.build();
    }

    private MAConfig() {
    }
}
