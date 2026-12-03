// Create: Modular Assembly - step types defined in datapacks.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.naming;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.iscram12.modularassembly.ModularAssembly;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

/**
 * Lets a pack maker describe a step type without code: one JSON file per recipe type under
 * {@code data/<namespace>/modular_assembly/step_types/}, for example
 * <pre>{@code
 * { "recipe_type": "create_enchantment_industry:printing", "word": "print", "ingredient": false,
 *   "machine": "create_enchantment_industry:printer" }
 * }</pre>
 * {@code word} replaces the step word, {@code ingredient: false} leaves the ingredient out of the address, and
 * {@code machine} is the item that stands for the step when a player sets a station by clicking. Every field but
 * {@code recipe_type} is optional. The server sends the definitions to clients, so screens show the same addresses.
 */
public final class StepTypes {
    public record Definition(ResourceLocation recipeType, Optional<String> word, boolean ingredient,
                             Optional<ResourceLocation> machine) {
        public static final Codec<Definition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("recipe_type").forGetter(Definition::recipeType),
            Codec.STRING.optionalFieldOf("word").forGetter(Definition::word),
            Codec.BOOL.optionalFieldOf("ingredient", true).forGetter(Definition::ingredient),
            ResourceLocation.CODEC.optionalFieldOf("machine").forGetter(Definition::machine)
        ).apply(instance, Definition::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, Definition> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Definition::recipeType,
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), Definition::word,
            ByteBufCodecs.BOOL, Definition::ingredient,
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Definition::machine,
            Definition::new);
    }

    public static final String DIRECTORY = "modular_assembly/step_types";

    private static volatile Map<ResourceLocation, Definition> definitions = Map.of();
    /**
     * Extra definitions from scripts (the KubeJS integration sets this): given the datapack definitions after a reload,
     * returns the definitions to use. Scripts win over datapack files.
     */
    @Nullable
    private static volatile java.util.function.UnaryOperator<Map<ResourceLocation, Definition>> scriptHook;

    public static void setScriptHook(@Nullable java.util.function.UnaryOperator<Map<ResourceLocation, Definition>> hook) {
        scriptHook = hook;
    }

    private StepTypes() {
    }

    @Nullable
    public static Definition get(@Nullable ResourceLocation recipeType) {
        return recipeType == null ? null : definitions.get(recipeType);
    }

    public static Map<ResourceLocation, Definition> all() {
        return definitions;
    }

    /** Replaces all definitions, on the server after a reload and on a client when the server sends them. */
    public static void set(Map<ResourceLocation, Definition> loaded) {
        definitions = Map.copyOf(loaded);
    }

    /** Loads the JSON files on every datapack reload. */
    public static final class Loader extends SimpleJsonResourceReloadListener {
        public Loader() {
            super(new com.google.gson.Gson(), DIRECTORY);
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<ResourceLocation, Definition> loaded = new HashMap<>();
            files.forEach((file, json) -> Definition.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(error -> ModularAssembly.LOGGER.error("Step type {} is invalid: {}", file, error))
                .ifPresent(definition -> loaded.put(definition.recipeType(), definition)));
            Map<ResourceLocation, Definition> result = loaded;
            java.util.function.UnaryOperator<Map<ResourceLocation, Definition>> hook = scriptHook;
            if (hook != null) {
                try {
                    result = hook.apply(Map.copyOf(loaded));
                } catch (RuntimeException e) {
                    ModularAssembly.LOGGER.error("Step types from scripts failed", e);
                }
            }
            set(result);
            ModularAssembly.LOGGER.info("Create: Modular Assembly loaded {} step type definitions ({} from files)",
                result.size(), loaded.size());
        }
    }
}
