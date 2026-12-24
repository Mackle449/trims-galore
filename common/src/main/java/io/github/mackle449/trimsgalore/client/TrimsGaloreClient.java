package io.github.mackle449.trimsgalore.client;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.mortar.MortarRenderer;
import io.github.mackle449.trimsgalore.client.render.CustomTrimTextures;
import io.github.mackle449.trimsgalore.client.render.ItemTrimLayers;
import io.github.mackle449.trimsgalore.client.render.echoing.EchoingSounds;
import io.github.mackle449.trimsgalore.config.ConfigSyncPayload;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.grindstone.ShardRules;
import io.github.mackle449.trimsgalore.grindstone.ShardRulesPayload;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevelsPayload;
import io.github.mackle449.trimsgalore.mortar.Mortars;
import io.github.mackle449.trimsgalore.platform.ClientServices;

public final class TrimsGaloreClient {
	private TrimsGaloreClient() {
	}

	/** Shared client init; each loader's client entrypoint calls it, then its own loader-only registrations. */
	public static void init() {
		// Client options (config/trimsgalore-client.json): reduce trim effects, toggled by /trimsgalore_client effects.
		io.github.mackle449.trimsgalore.client.config.TrimsGaloreClientConfig.load();
		ClientServices.RENDER.registerReloadListener(TrimsGalore.id("custom_trim_textures"), CustomTrimTextures.reloadListener());
		// Runtime trim textures retired during a frame close between frames, once nothing submitted can still draw them.
		ClientServices.EVENTS.onClientTickEnd(client -> CustomTrimTextures.releaseRetired());
		// Item icons of our trims keep their untrimmed base; the item renderer mixin draws our layer over it.
		ClientServices.EVENTS.onClientStarted(client -> ItemTrimLayers.register());
		EchoingSounds.register();
		MortarRenderer.init();
		ClientServices.RENDER.registerBlockEntityRenderer(Mortars.BLOCK_ENTITY, MortarRenderer::new);
		// Not ported yet (docs/plans/backport-1.21.1.md, section 8): grindstone hint, station and journal screens (B4b),
		// Voided (B6).
		io.github.mackle449.trimsgalore.client.tuner.TunerClient.register();
		ClientServices.NETWORK.registerReceiver(KnowledgeLevelsPayload.TYPE, payload -> KnowledgeLevels.setSynced(payload.levels()));
		ClientServices.NETWORK.registerReceiver(ShardRulesPayload.TYPE, payload -> ShardRules.setSynced(payload.rules()));
		ClientServices.NETWORK.registerReceiver(ConfigSyncPayload.TYPE,
			payload -> TrimsGaloreConfig.setSynced(payload.useObsidian(), payload.requireKnowledge(),
				payload.allowGlow(), payload.grindstoneStripsTrims()));
		ClientServices.EVENTS.onDisconnect(client -> TrimsGaloreConfig.setSynced(false, true, true, true));
		// GUI memory is per session: forget it when the player leaves the world.
		ClientServices.EVENTS.onDisconnect(client -> GuiMemory.clear());
		// A screen open at disconnect can re-fill the holder in removed() after the clear above, so clear on join too.
		ClientServices.EVENTS.onJoin(client -> GuiMemory.clear());
		// Dev only: -Dtrimsgalore.sceneShots=<dir> captures the loader match scene, then quits.
		DevSceneCapture.registerIfRequested();
		TrimsGalore.LOGGER.info("Trims Galore client initialized");
	}
}
