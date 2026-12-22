package io.github.mackle449.trimsgalore.client;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.journal.JournalScreen;
import io.github.mackle449.trimsgalore.client.model.TrimmedArmorModels;
import io.github.mackle449.trimsgalore.item.TrimmingJournalItem;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevelsPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.client.render.CustomTrimTextures;
import io.github.mackle449.trimsgalore.client.render.echoing.EchoingSounds;
import net.fabricmc.api.ClientModInitializer;
import io.github.mackle449.trimsgalore.client.station.TrimmingStationScreen;
import io.github.mackle449.trimsgalore.station.TrimmingStations;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.server.packs.PackType;

public class TrimsGaloreClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		// Client options (config/trimsgalore-client.json): reduce trim effects, toggled by /trimsgalore_client effects.
		io.github.mackle449.trimsgalore.client.config.TrimsGaloreClientConfig.load();
		io.github.mackle449.trimsgalore.client.config.ClientEffectsCommand.register();
		ResourceLoader.get(PackType.CLIENT_RESOURCES)
			.registerReloadListener(TrimsGalore.id("custom_trim_textures"), CustomTrimTextures.reloadListener());
		// Blend palettes honor equipment trim_overrides; vanilla's equipment assets aren't reachable, so we load a copy.
		ResourceLoader.get(PackType.CLIENT_RESOURCES)
			.registerReloadListener(TrimsGalore.id("blend_equipment_assets"), BlendPaletteResolver.overrideAssets());
		// Runtime trim textures retired during a frame close between frames, once nothing submitted can still draw them.
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(
			client -> CustomTrimTextures.releaseRetired());
		TrimmedArmorModels.register();
		// Voided under shader packs: stars drawn offscreen by our shader before the world pass (Iris swaps programs only in it).
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents.END_EXTRACTION.register(
			context -> io.github.mackle449.trimsgalore.client.render.voided.VoidedRenderer.drawPackStars());
		// Enlarged GUI icons render at their drawn size (vanilla's item atlas would blow up Voided's stars).
		net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry.register(
			context -> new io.github.mackle449.trimsgalore.client.render.ScaledGuiItems.Renderer());
		io.github.mackle449.trimsgalore.client.mortar.MortarRenderer.registerModels();
		net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry.register(
			io.github.mackle449.trimsgalore.mortar.Mortars.BLOCK_ENTITY.get(), io.github.mackle449.trimsgalore.client.mortar.MortarRenderer::new);
		// Echoing blooms: client sound listener, local attack input, hits, per-tick pruning (looks only, no packets).
		EchoingSounds.register();
		MenuScreens.register(TrimmingStations.MENU.get(), TrimmingStationScreen::new);
		io.github.mackle449.trimsgalore.client.tuner.TunerClient.register();
		io.github.mackle449.trimsgalore.client.grindstone.GrindstoneHint.register();
		// The journal is only a view of player data: using the item opens the screen, no menu. Levels come from the server.
		TrimmingJournalItem.clientOpener = JournalScreen::open;
		ClientPlayNetworking.registerGlobalReceiver(KnowledgeLevelsPayload.TYPE, (payload, context) -> KnowledgeLevels.setSynced(payload.levels()));
		ClientPlayNetworking.registerGlobalReceiver(io.github.mackle449.trimsgalore.grindstone.ShardRulesPayload.TYPE,
			(payload, context) -> io.github.mackle449.trimsgalore.grindstone.ShardRules.setSynced(payload.rules()));
		ClientPlayNetworking.registerGlobalReceiver(io.github.mackle449.trimsgalore.config.ConfigSyncPayload.TYPE,
			(payload, context) -> io.github.mackle449.trimsgalore.config.TrimsGaloreConfig.setSynced(payload.useObsidian(), payload.requireKnowledge()));
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
			io.github.mackle449.trimsgalore.config.TrimsGaloreConfig.setSynced(false, true));
		// GUI memory is per session: forget it when the player leaves the world.
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> GuiMemory.clear());
		// A screen open at disconnect can re-fill the holder in removed() after the clear above, so clear on join too.
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> GuiMemory.clear());
		TrimsGalore.LOGGER.info("Trims Galore client initialized");
	}
}
