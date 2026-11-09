package io.github.mackle449.trimsgalore.client;

import io.github.mackle449.trimsgalore.TrimsGalore;
import net.fabricmc.api.ClientModInitializer;

public class TrimsGaloreClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		TrimsGalore.LOGGER.info("Trims Galore client initialized");
	}
}
