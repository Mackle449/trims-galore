package io.github.mackle449.trimsgalore;

import io.github.mackle449.trimsgalore.config.ConfigSyncPayload;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.platform.Services;
import io.github.mackle449.trimsgalore.trim.TrimStyles;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TrimsGalore {
	public static final String MOD_ID = "trimsgalore";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static ResourceLocation id(String path) {
		return new ResourceLocation(MOD_ID, path);
	}

	/** Loader-independent initialization; each loader's entrypoint calls it. */
	public static void init() {
		TrimsGaloreConfig.load();
		Services.NETWORK.registerClientbound(ConfigSyncPayload.TYPE);
		Services.SERVER_EVENTS.onPlayerJoin(player ->
			Services.NETWORK.send(player, new ConfigSyncPayload(TrimsGaloreConfig.useObsidian(), TrimsGaloreConfig.requireKnowledge(),
				TrimsGaloreConfig.allowGlow(), TrimsGaloreConfig.grindstoneStripsTrims(), TrimsGaloreConfig.allowDrawnTrims())));
		TrimStyles.register();
		LOGGER.info("Trims Galore initialized");
	}
}
