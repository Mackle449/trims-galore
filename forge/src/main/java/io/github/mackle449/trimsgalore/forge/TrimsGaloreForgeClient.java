package io.github.mackle449.trimsgalore.forge;

import io.github.mackle449.trimsgalore.client.TrimsGaloreClient;
import io.github.mackle449.trimsgalore.client.config.ClientEffectsCommand;
import io.github.mackle449.trimsgalore.client.config.ConfigScreen;
import net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory;
import net.minecraftforge.fml.ModLoadingContext;

/** The Forge client entrypoint: the shared client init, then Forge-only client registrations, while the mod bus is open. */
public final class TrimsGaloreForgeClient {
	private TrimsGaloreForgeClient() {
	}

	/** Called by {@link TrimsGaloreForge}'s constructor on the client. */
	static void init() {
		TrimsGaloreClient.init();
		ClientEffectsCommand.register();
		// The Mods list's "Config" button.
		ModLoadingContext.get().registerExtensionPoint(ConfigScreenFactory.class,
			() -> new ConfigScreenFactory((minecraft, parent) -> new ConfigScreen(parent)));
	}
}
