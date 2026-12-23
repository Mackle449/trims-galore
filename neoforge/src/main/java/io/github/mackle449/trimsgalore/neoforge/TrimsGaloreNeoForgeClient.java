package io.github.mackle449.trimsgalore.neoforge;

import io.github.mackle449.trimsgalore.client.TrimsGaloreClient;
import io.github.mackle449.trimsgalore.client.config.ClientEffectsCommand;
import io.github.mackle449.trimsgalore.client.config.ConfigScreen;
import io.github.mackle449.trimsgalore.platform.neoforge.NeoForgeBus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** The NeoForge client entrypoint: the shared client init, then NeoForge-only client registrations, while the mod bus is open. */
@Mod(value = "trimsgalore", dist = Dist.CLIENT)
public class TrimsGaloreNeoForgeClient {
	public TrimsGaloreNeoForgeClient(IEventBus modBus, ModContainer container) {
		NeoForgeBus.MOD = modBus;
		try {
			TrimsGaloreClient.init();
			ClientEffectsCommand.register();
			container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new ConfigScreen(parent));
		} finally {
			NeoForgeBus.MOD = null;
		}
	}
}
