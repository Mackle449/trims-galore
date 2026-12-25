package io.github.mackle449.trimsgalore.client;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.mortar.MortarRenderer;
import io.github.mackle449.trimsgalore.client.render.CustomTrimTextures;
import io.github.mackle449.trimsgalore.client.render.ItemTrimLayers;
import io.github.mackle449.trimsgalore.client.render.WornTrims;
import io.github.mackle449.trimsgalore.config.ConfigSyncPayload;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.grindstone.ShardRules;
import io.github.mackle449.trimsgalore.grindstone.ShardRulesPayload;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevelsPayload;
import io.github.mackle449.trimsgalore.mortar.Mortars;
import io.github.mackle449.trimsgalore.platform.ClientServices;
import io.github.mackle449.trimsgalore.platform.PlayerDataPayload;
import io.github.mackle449.trimsgalore.platform.SyncedPlayerData;
import io.github.mackle449.trimsgalore.pricing.DustTuning;
import io.github.mackle449.trimsgalore.pricing.PigmentTable;
import io.github.mackle449.trimsgalore.pricing.PricingDataPayload;
import io.github.mackle449.trimsgalore.trim.RegistryView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

public final class TrimsGaloreClient {
	private TrimsGaloreClient() {
	}

	/** Shared client init; each loader's client entrypoint calls it, then its own loader-only registrations. */
	public static void init() {
		// Client options (config/trimsgalore-client.json): reduce trim effects, toggled by /trimsgalore_client effects.
		io.github.mackle449.trimsgalore.client.config.TrimsGaloreClientConfig.load();
		// Item NBT is read with the server's registries as the client got them.
		RegistryView.client(() -> {
			ClientPacketListener connection = Minecraft.getInstance().getConnection();
			return connection == null ? null : connection.registryAccess();
		});
		ClientServices.RENDER.registerReloadListener(TrimsGalore.id("custom_trim_textures"), CustomTrimTextures.reloadListener());
		ClientServices.EVENTS.onClientTickEnd(client -> {
			// Runtime trim textures retired during a frame close between frames, once nothing submitted can still draw them.
			CustomTrimTextures.releaseRetired();
			WornTrims.tick();
		});
		// Item icons of our trims keep their untrimmed base; the item renderer mixin draws our layer over it.
		ClientServices.EVENTS.onClientStarted(client -> ItemTrimLayers.register());
		MortarRenderer.init();
		ClientServices.RENDER.registerBlockEntityRenderer(Mortars.BLOCK_ENTITY, MortarRenderer::new);
		ClientServices.NETWORK.registerReceiver(KnowledgeLevelsPayload.TYPE, payload -> KnowledgeLevels.setSynced(payload.levels()));
		ClientServices.NETWORK.registerReceiver(ShardRulesPayload.TYPE, payload -> ShardRules.setSynced(payload.rules()));
		ClientServices.NETWORK.registerReceiver(ConfigSyncPayload.TYPE,
			payload -> TrimsGaloreConfig.setSynced(payload.useObsidian(), payload.requireKnowledge(),
				payload.allowGlow(), payload.grindstoneStripsTrims(), payload.allowDrawnTrims()));
		// C4a moves this back into TunerClient.register(): the server sends the prices on every join.
		ClientServices.NETWORK.registerReceiver(PricingDataPayload.TYPE, payload -> {
			PigmentTable.setSynced(PigmentTable.of(payload.pigments()));
			DustTuning.setSynced(payload.tuning().withPerCraft(payload.easierRecipes()));
		});
		ClientServices.NETWORK.registerReceiver(PlayerDataPayload.TYPE, SyncedPlayerData::accept);
		// Fabric may call this on the network thread.
		ClientServices.EVENTS.onDisconnect(client -> client.execute(() -> {
			TrimsGaloreConfig.setSynced(false, true, true, true, true);
			SyncedPlayerData.clear();
			WornTrims.forget();
			RegistryView.clientLeft();
		}));
		DevSceneCapture.registerIfRequested();
		TrimsGalore.LOGGER.info("Trims Galore client initialized");
	}
}
