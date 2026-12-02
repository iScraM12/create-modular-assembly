// Create: Modular Assembly - registers the Ponder scenes (client only).
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.client.ponder;

import com.tterrag.registrate.util.entry.ItemProviderEntry;
import com.tterrag.registrate.util.entry.RegistryEntry;
import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.registry.MABlocks;
import io.github.iscram12.modularassembly.registry.MAItems;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

/**
 * Two scenes for the Assembly Packager (a station, a start station) and one for the Address Book. Their structures are
 * in {@code assets/create_modular_assembly/ponder/}, built by {@code tools/ponder/build_scenes.py}; their texts are in
 * the lang file under {@code create_modular_assembly.ponder.<scene>.*}. Both items also join Create's High Logistics
 * tag, next to the Packager and the Frogport.
 */
public class MAPonderPlugin implements PonderPlugin {
    private static final ResourceLocation HIGH_LOGISTICS = ResourceLocation.fromNamespaceAndPath("create", "high_logistics");

    @Override
    public String getModId() {
        return ModularAssembly.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        PonderSceneRegistrationHelper<ItemProviderEntry<?, ?>> entries = helper.withKeyFunction(RegistryEntry::getId);
        entries.forComponents(MABlocks.ASSEMBLY_PACKAGER)
            .addStoryBoard("station", MAPonderScenes::station)
            .addStoryBoard("start_station", MAPonderScenes::startStation)
            .addStoryBoard("cutting", MAPonderScenes::cutting)
            .addStoryBoard("line", MAPonderScenes::line);
        entries.forComponents(MAItems.ADDRESS_BOOK)
            .addStoryBoard("address_book", MAPonderScenes::addressBook)
            .addStoryBoard("line", MAPonderScenes::line);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.addToTag(HIGH_LOGISTICS)
            .add(MABlocks.ASSEMBLY_PACKAGER.getId())
            .add(MAItems.ADDRESS_BOOK.getId());
    }
}
