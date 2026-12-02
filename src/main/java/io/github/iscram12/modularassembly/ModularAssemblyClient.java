// Create: Modular Assembly - client-only setup.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly;

import io.github.iscram12.modularassembly.client.MAPartialModels;
import io.github.iscram12.modularassembly.client.ponder.MAPonderPlugin;
import net.createmod.ponder.foundation.PonderIndex;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/** Runs on the client only, after {@link ModularAssembly}. */
@Mod(value = ModularAssembly.MOD_ID, dist = Dist.CLIENT)
public final class ModularAssemblyClient {
    public ModularAssemblyClient() {
        MAPartialModels.init();
        PonderIndex.addPlugin(new MAPonderPlugin());
    }
}
