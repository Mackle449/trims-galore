package io.github.mackle449.trimsgalore.client;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.render.CustomTrimTextures;
import io.github.mackle449.trimsgalore.config.ConfigSyncPayload;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.grindstone.ShardRules;
import io.github.mackle449.trimsgalore.grindstone.ShardRulesPayload;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevelsPayload;
import io.github.mackle449.trimsgalore.platform.ClientServices;
import io.github.mackle449.trimsgalore.pricing.DustTuning;
import io.github.mackle449.trimsgalore.pricing.PigmentTable;
import io.github.mackle449.trimsgalore.pricing.PricingDataPayload;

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
		// Not ported yet (docs/plans/backport-1.21.1.md, section 8): mortar renderer (B3), config, tuner and grindstone
		// hint screens (B4a), station and journal screens (B4b), Echoing (B5), Voided (B6).
		// Moves back into TunerClient.register with the screen (B4a).
		ClientServices.NETWORK.registerReceiver(PricingDataPayload.TYPE, payload -> {
			PigmentTable.setSynced(PigmentTable.of(payload.pigments()));
			DustTuning.setSynced(payload.tuning().withPerCraft(payload.easierRecipes()));
		});
		ClientServices.NETWORK.registerReceiver(KnowledgeLevelsPayload.TYPE, payload -> KnowledgeLevels.setSynced(payload.levels()));
		ClientServices.NETWORK.registerReceiver(ShardRulesPayload.TYPE, payload -> ShardRules.setSynced(payload.rules()));
		ClientServices.NETWORK.registerReceiver(ConfigSyncPayload.TYPE,
			payload -> TrimsGaloreConfig.setSynced(payload.useObsidian(), payload.requireKnowledge(),
				payload.allowGlow(), payload.grindstoneStripsTrims()));
		ClientServices.EVENTS.onDisconnect(client -> TrimsGaloreConfig.setSynced(false, true, true, true));
		// Dev only: -Dtrimsgalore.sceneShots=<dir> captures the loader match scene, then quits.
		DevSceneCapture.registerIfRequested();
		TrimsGalore.LOGGER.info("Trims Galore client initialized");
	}
}
