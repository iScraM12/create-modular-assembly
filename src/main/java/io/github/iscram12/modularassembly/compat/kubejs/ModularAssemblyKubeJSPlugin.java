// Create: Modular Assembly - KubeJS integration: events and helpers for scripts.
// Written with the help of Claude, an AI assistant by Anthropic.
package io.github.iscram12.modularassembly.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.event.EventHandler;
import dev.latvian.mods.kubejs.event.EventResult;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.latvian.mods.kubejs.script.ScriptType;
import io.github.iscram12.modularassembly.ModularAssembly;
import io.github.iscram12.modularassembly.api.AssemblyRouteEvent;
import io.github.iscram12.modularassembly.naming.StepTypes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Loaded by KubeJS only (listed in {@code kubejs.plugins.txt}), so KubeJS stays optional. Adds, for server scripts:
 * <ul>
 * <li>{@code ModularAssemblyEvents.route(event => ...)}: before every package leaves; read the item, kind, station
 * and address, change the address or {@code event.cancel()}.</li>
 * <li>{@code ModularAssemblyEvents.stepTypes(event => ...)}: on every datapack reload; name steps of a recipe type
 * like a datapack step type file does.</li>
 * <li>{@code ModularAssembly}: helpers to look up addresses ({@link ModularAssemblyScripts}).</li>
 * </ul>
 */
public class ModularAssemblyKubeJSPlugin implements KubeJSPlugin {
    public static final EventGroup GROUP = EventGroup.of("ModularAssemblyEvents");
    // hasResult: without it KubeJS treats event.cancel() as a plain exit and reports no result.
    public static final EventHandler ROUTE = GROUP.server("route", () -> RouteKubeEvent.class).hasResult();
    public static final EventHandler STEP_TYPES = GROUP.server("stepTypes", () -> StepTypesKubeEvent.class);

    @Override
    public void init() {
        // Lowest priority: scripts see the address other mods' listeners left, and have the last word.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, AssemblyRouteEvent.class,
            ModularAssemblyKubeJSPlugin::onRoute);
        StepTypes.setScriptHook(definitions -> {
            if (!STEP_TYPES.hasListeners()) {
                return definitions;
            }
            StepTypesKubeEvent event = new StepTypesKubeEvent(definitions);
            STEP_TYPES.post(ScriptType.SERVER, event);
            return event.result();
        });
        ModularAssembly.LOGGER.info("Create: Modular Assembly KubeJS integration enabled");
    }

    @Override
    public void registerEvents(EventGroupRegistry registry) {
        registry.register(GROUP);
    }

    @Override
    public void registerBindings(BindingRegistry bindings) {
        if (bindings.type() == ScriptType.SERVER) {
            bindings.add("ModularAssembly", ModularAssemblyScripts.class);
        }
    }

    private static void onRoute(AssemblyRouteEvent event) {
        if (event.isCanceled() || !ROUTE.hasListeners()) {
            return;
        }
        RouteKubeEvent kubeEvent = new RouteKubeEvent(event);
        EventResult result = ROUTE.post(ScriptType.SERVER, kubeEvent);
        if (result.interruptFalse()) {
            event.setCanceled(true);
        }
    }
}
