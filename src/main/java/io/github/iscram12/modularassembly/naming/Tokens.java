// Create: Modular Assembly - turns registry names into address words.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.naming;

import java.util.Collection;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Plain Java rules for the words in an address, kept free of Minecraft classes so they can be unit tested.
 *
 * <ul>
 *   <li>An id keeps only its path ({@code create:cogwheel} becomes {@code cogwheel}) unless another namespace uses the
 *       same path. Then Minecraft's own id keeps the plain path, Create's comes next, and every other namespace gets its
 *       name in front ({@code othermod_cogwheel}).</li>
 *   <li>A tag becomes its path with {@code /} replaced by {@code _}; tags outside the common namespaces get their
 *       namespace in front.</li>
 *   <li>Everything is lowercase and limited to {@code a-z 0-9 _ - .}.</li>
 * </ul>
 */
public final class Tokens {
    /** Namespaces whose ids keep their plain path, in order of precedence when two of them share a path. */
    private static final String[] PLAIN_OWNERS = {"minecraft", "create"};

    /** Tag namespaces that are shared by everyone, so their tags never need a prefix. */
    private static final Set<String> COMMON_TAG_NAMESPACES = Set.of("c", "minecraft", "create", "neoforge", "forge");

    private Tokens() {
    }

    /**
     * The address word for a registry id.
     *
     * @param namespaces every namespace that has an entry with this same path (including {@code namespace} itself)
     */
    public static String idToken(String namespace, String path, Collection<String> namespaces) {
        String plain = sanitize(path);
        if (namespaces == null || namespaces.size() <= 1) {
            return plain;
        }
        for (String owner : PLAIN_OWNERS) {
            if (namespaces.contains(owner)) {
                return owner.equals(namespace) ? plain : sanitize(namespace + "_" + path);
            }
        }
        return sanitize(namespace + "_" + path);
    }

    /** The address word for a tag, for example {@code c:nuggets/iron} becomes {@code nuggets_iron}. */
    public static String tagToken(String namespace, String path) {
        String word = path.replace('/', '_');
        return sanitize(COMMON_TAG_NAMESPACES.contains(namespace) ? word : namespace + "_" + word);
    }

    /** Lowercase, and every character outside {@code a-z 0-9 _ - .} becomes {@code _}. */
    public static String sanitize(String raw) {
        String lower = raw.toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder(lower.length());
        for (int i = 0; i < lower.length(); i++) {
            char ch = lower.charAt(i);
            boolean ok = (ch >= 'a' && ch <= 'z') || (ch >= '0' && ch <= '9') || ch == '_' || ch == '-' || ch == '.';
            out.append(ok ? ch : '_');
        }
        return out.toString();
    }

    /** Joins the prefix and the address parts with {@code /}, skipping empty parts. */
    public static String join(String prefix, String... parts) {
        StringBuilder out = new StringBuilder();
        if (prefix != null && !prefix.isBlank()) {
            out.append(prefix.strip());
        }
        for (String part : parts) {
            if (part == null || part.isBlank()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append('/');
            }
            out.append(part);
        }
        return out.toString();
    }

    /**
     * Groups ids by path: for every path, the namespaces that use it.
     *
     * @param ids ids written as {@code namespace:path}
     */
    public static Map<String, Set<String>> namespacesByPath(Iterable<String> ids) {
        Map<String, Set<String>> byPath = new HashMap<>();
        for (String id : ids) {
            int colon = id.indexOf(':');
            String namespace = colon < 0 ? "minecraft" : id.substring(0, colon);
            String path = colon < 0 ? id : id.substring(colon + 1);
            byPath.computeIfAbsent(path, p -> new TreeSet<>()).add(namespace);
        }
        return byPath;
    }
}
