package io.github.mackle449.trimsgalore.client;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.config.ConfigSyncPayload;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.grindstone.ShardRules;
import io.github.mackle449.trimsgalore.grindstone.ShardRulesPayload;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevelsPayload;
import io.github.mackle449.trimsgalore.platform.ClientServices;
import io.github.mackle449.trimsgalore.platform.PlayerDataPayload;
import io.github.mackle449.trimsgalore.platform.SyncedPlayerData;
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
		ClientServices.NETWORK.registerReceiver(KnowledgeLevelsPayload.TYPE, payload -> KnowledgeLevels.setSynced(payload.levels()));
		ClientServices.NETWORK.registerReceiver(ShardRulesPayload.TYPE, payload -> ShardRules.setSynced(payload.rules()));
		ClientServices.NETWORK.registerReceiver(ConfigSyncPayload.TYPE,
			payload -> TrimsGaloreConfig.setSynced(payload.useObsidian(), payload.requireKnowledge(),
				payload.allowGlow(), payload.grindstoneStripsTrims(), payload.allowDrawnTrims()));
		ClientServices.NETWORK.registerReceiver(PlayerDataPayload.TYPE, SyncedPlayerData::accept);
		// Fabric may call this on the network thread.
		ClientServices.EVENTS.onDisconnect(client -> client.execute(() -> {
			TrimsGaloreConfig.setSynced(false, true, true, true, true);
			SyncedPlayerData.clear();
			RegistryView.clientLeft();
		}));
		TrimsGalore.LOGGER.info("Trims Galore client initialized");
	}
}
