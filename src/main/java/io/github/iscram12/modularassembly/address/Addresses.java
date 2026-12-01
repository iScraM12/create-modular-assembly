// Create: Modular Assembly - the automatic address scheme and the resolver in use.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.address;

import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.config.AddressMode;
import io.github.iscram12.modularassembly.config.MAConfig;
import io.github.iscram12.modularassembly.naming.StepKey;
import io.github.iscram12.modularassembly.naming.Tokens;
import java.util.concurrent.atomic.AtomicBoolean;

public final class Addresses {
    private static final AtomicBoolean TABLE_WARNED = new AtomicBoolean();

    /** {@code <prefix>/<step>/<ingredient>}, {@code <prefix>/output/<item>} and {@code <prefix>/scrap/<item>}. */
    public static final AddressResolver AUTOMATIC = new AddressResolver() {
        @Override
        public String stepAddress(StepKey key) {
            return Tokens.join(prefix(), key.step(), key.ingredient());
        }

        @Override
        public String outputAddress(String itemWord) {
            return Tokens.join(prefix(), MAConfig.OUTPUT_PATTERN.get().replace("{item}", itemWord));
        }

        @Override
        public String scrapAddress(String itemWord) {
            return Tokens.join(prefix(), MAConfig.SCRAP_PATTERN.get().replace("{item}", itemWord));
        }
    };

    private Addresses() {
    }

    /** The resolver the config asks for. The table mode is reserved and falls back to automatic for now. */
    public static AddressResolver current() {
        if (MAConfig.ADDRESS_MODE.get() == AddressMode.TABLE && TABLE_WARNED.compareAndSet(false, true)) {
            ModularAssembly.LOGGER.warn("Address mode TABLE is not implemented yet; using automatic addresses");
        }
        return AUTOMATIC;
    }

    private static String prefix() {
        String raw = MAConfig.ADDRESS_PREFIX.get().strip();
        StringBuilder out = new StringBuilder();
        for (String part : raw.split("/")) {
            if (!part.isBlank()) {
                if (!out.isEmpty()) {
                    out.append('/');
                }
                out.append(Tokens.sanitize(part));
            }
        }
        return out.toString();
    }
}
