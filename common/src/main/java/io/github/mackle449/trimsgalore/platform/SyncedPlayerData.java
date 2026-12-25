package io.github.mackle449.trimsgalore.platform;

import com.mojang.serialization.Codec;
import io.github.mackle449.trimsgalore.TrimsGalore;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * The client's own player data as the server last sent it ({@link PlayerDataPayload}). Kept per id, not per player, so
 * a respawn or dimension change needs nothing. No client classes: the loaders' player data reads it.
 */
public final class SyncedPlayerData {
	private static final class Value {
		private final Tag tag;
		private Object decoded;

		private Value(Tag tag) {
			this.tag = tag;
		}
	}

	private static final Map<ResourceLocation, Value> VALUES = new ConcurrentHashMap<>();

	private SyncedPlayerData() {
	}

	/** True if {@code player} reads what was sent: the client's own player. */
	public static boolean isFor(Player player) {
		return player.level().isClientSide() && player.isLocalPlayer();
	}

	public static void accept(PlayerDataPayload payload) {
		VALUES.put(payload.id(), new Value(payload.value()));
	}

	/** The sent value under {@code id}, or {@code empty}: none sent, or unreadable. */
	@SuppressWarnings("unchecked")
	public static <T> T get(ResourceLocation id, Codec<T> codec, T empty) {
		Value value = VALUES.get(id);
		if (value == null) {
			return empty;
		}
		if (value.decoded == null) {
			value.decoded = codec.parse(NbtOps.INSTANCE, value.tag).result().orElseGet(() -> {
				TrimsGalore.LOGGER.warn("Unreadable {} from the server, ignored", id);
				return empty;
			});
		}
		return (T) value.decoded;
	}

	/** The client left its server. */
	public static void clear() {
		VALUES.clear();
	}
}
