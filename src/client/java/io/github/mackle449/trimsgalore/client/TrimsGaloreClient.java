package io.github.mackle449.trimsgalore.client;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.model.TrimmedArmorModels;
import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.client.render.CustomTrimTextures;
import net.fabricmc.api.ClientModInitializer;
import io.github.mackle449.trimsgalore.client.station.TrimmingStationScreen;
import io.github.mackle449.trimsgalore.station.TrimmingStations;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.server.packs.PackType;

public class TrimsGaloreClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ResourceLoader.get(PackType.CLIENT_RESOURCES)
			.registerReloadListener(TrimsGalore.id("custom_trim_textures"), CustomTrimTextures.reloadListener());
		// Blend palettes honor equipment trim_overrides; vanilla's equipment assets aren't reachable, so we load a copy.
		ResourceLoader.get(PackType.CLIENT_RESOURCES)
			.registerReloadListener(TrimsGalore.id("blend_equipment_assets"), BlendPaletteResolver.overrideAssets());
		TrimmedArmorModels.register();
		MenuScreens.register(TrimmingStations.MENU, TrimmingStationScreen::new);
		TrimsGalore.LOGGER.info("Trims Galore client initialized");
	}
}
