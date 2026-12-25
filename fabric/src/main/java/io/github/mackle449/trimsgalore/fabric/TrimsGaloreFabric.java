package io.github.mackle449.trimsgalore.fabric;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.config.ConfigFlagCondition;
import io.github.mackle449.trimsgalore.trim.RegistryView;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

/** The Fabric entrypoint: common init, then Fabric-only registrations. */
public class TrimsGaloreFabric implements ModInitializer {
	@Override
	public void onInitialize() {
		TrimsGalore.init();
		// Needs the config that init() loads; data packs use the condition later, at server start.
		ConfigFlagCondition.register();
		// Item NBT is read with the running server's registries, on its thread only.
		ServerLifecycleEvents.SERVER_STARTING.register(server ->
			RegistryView.server(() -> server.isSameThread() ? server.registryAccess() : null));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> RegistryView.serverStopped());
	}
}
