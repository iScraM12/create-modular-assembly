// Create: Modular Assembly - knows which registry paths are shared by several mods.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.naming;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

/**
 * Address words for items, fluids and recipe types. Registries are frozen once the game has loaded, so the index of
 * shared paths is built once per registry on first use.
 */
public final class TokenIndex {
    private static volatile Map<String, Set<String>> items;
    private static volatile Map<String, Set<String>> fluids;
    private static volatile Map<String, Set<String>> recipeTypes;

    private TokenIndex() {
    }

    public static String item(ResourceLocation id) {
        if (items == null) {
            items = index(BuiltInRegistries.ITEM);
        }
        return token(id, items);
    }

    public static String fluid(ResourceLocation id) {
        if (fluids == null) {
            fluids = index(BuiltInRegistries.FLUID);
        }
        return token(id, fluids);
    }

    public static String recipeType(ResourceLocation id) {
        if (recipeTypes == null) {
            recipeTypes = index(BuiltInRegistries.RECIPE_TYPE);
        }
        return Tokens.stepWord(id.getNamespace(), id.getPath(), recipeTypes.get(id.getPath()));
    }

    public static String tag(TagKey<?> tag) {
        return Tokens.tagToken(tag.location().getNamespace(), tag.location().getPath());
    }

    private static String token(ResourceLocation id, Map<String, Set<String>> index) {
        return Tokens.idToken(id.getNamespace(), id.getPath(), index.get(id.getPath()));
    }

    private static Map<String, Set<String>> index(Registry<?> registry) {
        return Tokens.namespacesByPath(registry.keySet().stream().map(ResourceLocation::toString).collect(Collectors.toList()));
    }
}
