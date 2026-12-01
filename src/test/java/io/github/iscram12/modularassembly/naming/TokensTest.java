// Create: Modular Assembly - tests for the address word rules.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.naming;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TokensTest {
    @Test
    void uniquePathStaysPlain() {
        assertEquals("cogwheel", Tokens.idToken("create", "cogwheel", Set.of("create")));
        assertEquals("klaxium_nugget", Tokens.idToken("let_it_walk", "klaxium_nugget", Set.of("let_it_walk")));
        assertEquals("lava", Tokens.idToken("minecraft", "lava", null));
    }

    @Test
    void sharedPathKeepsMinecraftAndCreatePlain() {
        Set<String> owners = Set.of("create", "othermod");
        assertEquals("cogwheel", Tokens.idToken("create", "cogwheel", owners));
        assertEquals("othermod_cogwheel", Tokens.idToken("othermod", "cogwheel", owners));

        Set<String> withVanilla = Set.of("minecraft", "create");
        assertEquals("paper", Tokens.idToken("minecraft", "paper", withVanilla));
        assertEquals("create_paper", Tokens.idToken("create", "paper", withVanilla));
    }

    @Test
    void sharedPathBetweenOtherModsPrefixesBoth() {
        Set<String> owners = Set.of("moda", "modb");
        assertEquals("moda_gear", Tokens.idToken("moda", "gear", owners));
        assertEquals("modb_gear", Tokens.idToken("modb", "gear", owners));
    }

    @Test
    void tagsUseTheirPath() {
        assertEquals("nuggets_iron", Tokens.tagToken("c", "nuggets/iron"));
        assertEquals("lava", Tokens.tagToken("minecraft", "lava"));
        assertEquals("create_enchantment_industry_infusing_ingredients",
            Tokens.tagToken("create_enchantment_industry", "infusing/ingredients"));
    }

    @Test
    void sanitizeKeepsAddressCharacters() {
        assertEquals("abc_def-1.2", Tokens.sanitize("ABC def-1.2"));
        assertEquals("a_b", Tokens.sanitize("a/b"));
        assertEquals("a__", Tokens.sanitize("a*?"));
    }

    @Test
    void joinSkipsEmptyParts() {
        assertEquals("assembly/deploying/cogwheel", Tokens.join("assembly", "deploying", "cogwheel"));
        assertEquals("assembly/pressing", Tokens.join("assembly", "pressing", null));
        assertEquals("pressing", Tokens.join("", "pressing"));
    }

    @Test
    void createStepTypesGetShortWords() {
        assertEquals("deploy", Tokens.stepWord("create", "deploying", Set.of("create")));
        assertEquals("press", Tokens.stepWord("create", "pressing", Set.of("create")));
        assertEquals("fill", Tokens.stepWord("create", "filling", Set.of("create")));
        assertEquals("cut", Tokens.stepWord("create", "cutting", Set.of("create")));
        // Other mods' step types keep their name.
        assertEquals("printing", Tokens.stepWord("create_enchantment_industry", "printing", Set.of("create_enchantment_industry")));
        assertEquals("sliceanddice_cutting", Tokens.stepWord("sliceanddice", "cutting", Set.of("create", "sliceanddice")));
    }

    @Test
    void stepAddressesInThePackFitUnchanged() {
        for (String address : List.of("deploy/cogwheel", "deploy/large_cogwheel", "deploy/nuggets_klaxium", "fill/lava",
            "press", "cut", "deploy/andesite_alloy", "deploy/nuggets_copper")) {
            assertEquals(address, Tokens.fit(address));
        }
    }

    @Test
    void longAddressesAreShortenedAndStayApart() {
        String first = Tokens.fit("output/loconautics_industrial_iron_sheet");
        String second = Tokens.fit("output/loconautics_industrial_iron_plate");
        assertEquals(Tokens.MAX_ADDRESS_LENGTH, first.length());
        assertEquals("output/loconautics_ind~", first.substring(0, 23));
        assertNotEquals(first, second);
        assertEquals(first, Tokens.fit("output/loconautics_industrial_iron_sheet"));
        assertEquals("output/precision_mecha", Tokens.fit("output/precision_mechanism").substring(0, 22));
    }

    @Test
    void namespacesByPathGroupsIds() {
        Map<String, Set<String>> byPath = Tokens.namespacesByPath(List.of("create:cogwheel", "othermod:cogwheel", "minecraft:paper"));
        assertEquals(Set.of("create", "othermod"), byPath.get("cogwheel"));
        assertEquals(Set.of("minecraft"), byPath.get("paper"));
    }

    @Test
    void stepKeyPath() {
        assertEquals("deploying/cogwheel", new StepKey("deploying", "cogwheel").path());
        assertEquals("pressing", new StepKey("pressing", null).path());
        assertEquals("pressing", new StepKey("pressing", " ").path());
    }
}
