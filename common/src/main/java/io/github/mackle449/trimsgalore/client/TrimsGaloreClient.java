package io.github.mackle449.trimsgalore.client;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.grindstone.GrindstoneHint;
import io.github.mackle449.trimsgalore.client.journal.JournalScreen;
import io.github.mackle449.trimsgalore.client.mortar.MortarRenderer;
import io.github.mackle449.trimsgalore.client.station.TrimmingStationScreen;
import io.github.mackle449.trimsgalore.client.tuner.TunerClient;
import io.github.mackle449.trimsgalore.client.render.CustomTrimTextures;
import io.github.mackle449.trimsgalore.client.render.ItemTrimLayers;
import io.github.mackle449.trimsgalore.client.render.WornTrims;
import io.github.mackle449.trimsgalore.client.render.echoing.EchoingSounds;
import io.github.mackle449.trimsgalore.config.ConfigSyncPayload;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.grindstone.ShardRules;
import io.github.mackle449.trimsgalore.grindstone.ShardRulesPayload;
import io.github.mackle449.trimsgalore.item.TrimmingJournalItem;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevelsPayload;
import io.github.mackle449.trimsgalore.client.render.voided.VoidedRenderer;
import io.github.mackle449.trimsgalore.mortar.Mortars;
import io.github.mackle449.trimsgalore.platform.ClientServices;
import io.github.mackle449.trimsgalore.platform.PlayerDataPayload;
import io.github.mackle449.trimsgalore.platform.SyncedPlayerData;
import io.github.mackle449.trimsgalore.station.TrimmingStations;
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
		EchoingSounds.register();
		// Voided under shader packs: its stars are drawn offscreen before the world (Iris won't run our shader inside it).
		ClientServices.EVENTS.onLevelExtractionEnd(VoidedRenderer::drawPackStars);
		// Item icons of our trims keep their untrimmed base; the item renderer mixin draws our layer over it.
		ClientServices.EVENTS.onClientStarted(client -> ItemTrimLayers.register());
		MortarRenderer.init();
		ClientServices.RENDER.registerBlockEntityRenderer(Mortars.BLOCK_ENTITY, MortarRenderer::new);
		TooltipClient.register();
		ClientServices.NETWORK.registerReceiver(KnowledgeLevelsPayload.TYPE, payload -> KnowledgeLevels.setSynced(payload.levels()));
		ClientServices.NETWORK.registerReceiver(ShardRulesPayload.TYPE, payload -> ShardRules.setSynced(payload.rules()));
		ClientServices.NETWORK.registerReceiver(ConfigSyncPayload.TYPE,
			payload -> TrimsGaloreConfig.setSynced(payload.useObsidian(), payload.requireKnowledge(),
				payload.allowGlow(), payload.grindstoneStripsTrims(), payload.allowDrawnTrims()));
		TunerClient.register();
		ClientServices.RENDER.registerMenuScreen(TrimmingStations.MENU, TrimmingStationScreen::new);
		GrindstoneHint.register();
		// The journal is only a view of player data: using the item opens the screen, no menu. Levels come from the server.
		TrimmingJournalItem.clientOpener = JournalScreen::open;
		ClientServices.NETWORK.registerReceiver(PlayerDataPayload.TYPE, SyncedPlayerData::accept);
		// Fabric may call this on the network thread.
		ClientServices.EVENTS.onDisconnect(client -> client.execute(() -> {
			TrimsGaloreConfig.setSynced(false, true, true, true, true);
			SyncedPlayerData.clear();
			WornTrims.forget();
			RegistryView.clientLeft();
		}));
		// GUI memory is per session: forget it when the player leaves the world.
		ClientServices.EVENTS.onDisconnect(client -> client.execute(GuiMemory::clear));
		// A screen open at disconnect can re-fill the holder in removed() after the clear above, so clear on join too.
		ClientServices.EVENTS.onJoin(client -> GuiMemory.clear());
		DevSceneCapture.registerIfRequested();
		TrimsGalore.LOGGER.info("Trims Galore client initialized");
	}
}
