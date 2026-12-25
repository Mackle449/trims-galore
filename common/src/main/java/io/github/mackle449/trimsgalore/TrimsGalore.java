package io.github.mackle449.trimsgalore;

import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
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

	/** Loader-independent initialization; each loader's entrypoint calls it. C1b and C1c add the rest back. */
	public static void init() {
		TrimsGaloreConfig.load();
		TrimStyles.register();
		LOGGER.info("Trims Galore initialized");
	}
}
