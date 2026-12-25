package io.github.mackle449.trimsgalore.platform.forge;

import com.google.common.collect.MapMaker;
import com.mojang.serialization.Codec;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.PlayerData;
import io.github.mackle449.trimsgalore.platform.PlayerDataHooks;
import io.github.mackle449.trimsgalore.platform.PlayerDataPayload;
import io.github.mackle449.trimsgalore.platform.SaveCarryOver;
import io.github.mackle449.trimsgalore.platform.Services;
import io.github.mackle449.trimsgalore.platform.SyncedPlayerData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;

/**
 * Values in {@code getPersistentData()} under {@code PlayerPersisted}, which Forge saves and copies to the new player
 * object on death and End return; our own packet takes them to their owner.
 */
public final class ForgePlayerDataHooks implements PlayerDataHooks {
	private final List<ForgePlayerData<?>> datas = new ArrayList<>();

	public ForgePlayerDataHooks() {
		// On join, and wherever the client gets a new player object.
		MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> syncAll(event.getEntity()));
		MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> syncAll(event.getEntity()));
		MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> syncAll(event.getEntity()));
	}

	@Override
	public <T> PlayerData<T> create(ResourceLocation id, Codec<T> codec, T empty) {
		ForgePlayerData<T> data = new ForgePlayerData<>(id, codec, empty);
		datas.add(data);
		return data;
	}

	@Override
	public SaveCarryOver.SaveLayout saveLayout() {
		return SaveCarryOver.FORGE;
	}

	private void syncAll(Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			datas.forEach(data -> data.sync(serverPlayer));
		}
	}

	private static final class ForgePlayerData<T> implements PlayerData<T> {
		private final ResourceLocation id;
		private final Codec<T> codec;
		private final T empty;
		/** The last decode per player object (by identity); stale as soon as the player holds another tag instance. */
		private final Map<Player, Decoded<T>> decoded = new MapMaker().weakKeys().makeMap();

		private record Decoded<T>(Tag tag, T value) {
		}

		ForgePlayerData(ResourceLocation id, Codec<T> codec, T empty) {
			this.id = id;
			this.codec = codec;
			this.empty = empty;
		}

		@Override
		public T get(Player player) {
			if (SyncedPlayerData.isFor(player)) {
				return SyncedPlayerData.get(id, codec, empty);
			}
			Tag tag = stored(player);
			if (tag == null) {
				return empty;
			}
			Decoded<T> last = decoded.get(player);
			if (last == null || last.tag() != tag) {
				Optional<T> value = codec.parse(NbtOps.INSTANCE, tag).result();
				if (value.isEmpty()) {
					// The tag stays as it is until the next set.
					TrimsGalore.LOGGER.warn("Unreadable {} on a player, ignored", id);
				}
				last = new Decoded<>(tag, value.orElse(empty));
				decoded.put(player, last);
			}
			return last.value();
		}

		@Override
		public void set(Player player, T value) {
			Tag tag = Util.getOrThrow(codec.encodeStart(NbtOps.INSTANCE, value), IllegalStateException::new);
			CompoundTag data = player.getPersistentData();
			if (!data.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) {
				data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
			}
			data.getCompound(Player.PERSISTED_NBT_TAG).put(id.toString(), tag);
			decoded.put(player, new Decoded<>(tag, value));
			if (player instanceof ServerPlayer serverPlayer) {
				sync(serverPlayer);
			}
		}

		private Tag stored(Player player) {
			return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).get(id.toString());
		}

		/** Sends a stored value; without one the client's own {@code empty} is right already. */
		void sync(ServerPlayer player) {
			if (stored(player) != null && player.connection != null) {
				Services.NETWORK.send(player, PlayerDataPayload.of(id, codec, get(player)));
			}
		}
	}
}
