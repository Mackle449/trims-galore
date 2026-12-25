package io.github.mackle449.trimsgalore.platform.fabric;

import com.mojang.serialization.Codec;
import io.github.mackle449.trimsgalore.platform.PlayerData;
import io.github.mackle449.trimsgalore.platform.PlayerDataHooks;
import io.github.mackle449.trimsgalore.platform.PlayerDataPayload;
import io.github.mackle449.trimsgalore.platform.SaveCarryOver;
import io.github.mackle449.trimsgalore.platform.Services;
import io.github.mackle449.trimsgalore.platform.SyncedPlayerData;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Data attachments; 1.20.1's do not sync, so ours go to their owner by packet. */
public final class FabricPlayerDataHooks implements PlayerDataHooks {
	private final List<FabricPlayerData<?>> datas = new ArrayList<>();

	public FabricPlayerDataHooks() {
		// On join, and wherever the client gets a new player object.
		ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> syncAll(listener.getPlayer()));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> syncAll(newPlayer));
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> syncAll(player));
	}

	@Override
	public <T> PlayerData<T> create(ResourceLocation id, Codec<T> codec, T empty) {
		AttachmentType<T> type = AttachmentRegistry.<T>builder().persistent(codec).copyOnDeath().buildAndRegister(id);
		FabricPlayerData<T> data = new FabricPlayerData<>(type, codec, empty);
		datas.add(data);
		return data;
	}

	@Override
	public SaveCarryOver.SaveLayout saveLayout() {
		return SaveCarryOver.FABRIC;
	}

	private void syncAll(ServerPlayer player) {
		datas.forEach(data -> data.sync(player));
	}

	private record FabricPlayerData<T>(AttachmentType<T> type, Codec<T> codec, T empty) implements PlayerData<T> {
		@Override
		public T get(Player player) {
			return SyncedPlayerData.isFor(player) ? SyncedPlayerData.get(type.identifier(), codec, empty)
				: player.getAttachedOrElse(type, empty);
		}

		@Override
		public void set(Player player, T value) {
			player.setAttached(type, value);
			if (player instanceof ServerPlayer serverPlayer) {
				sync(serverPlayer);
			}
		}

		/** Sends a stored value; without one the client's own {@code empty} is right already. */
		private void sync(ServerPlayer player) {
			T value = player.getAttached(type);
			if (value != null && player.connection != null) {
				Services.NETWORK.send(player, PlayerDataPayload.of(type.identifier(), codec, value));
			}
		}
	}
}
