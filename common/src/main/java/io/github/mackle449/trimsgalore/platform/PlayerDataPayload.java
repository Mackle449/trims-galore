package io.github.mackle449.trimsgalore.platform;

import com.mojang.serialization.Codec;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.netty.handler.codec.DecoderException;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/**
 * One of a player's data values, for their own client: 1.20.1 has no attachment sync on either loader.
 *
 * @param id    the data's id ({@link PlayerDataHooks#create})
 * @param value the value as its codec wrote it
 */
public record PlayerDataPayload(ResourceLocation id, Tag value) implements Payload {
	public static final Type<PlayerDataPayload> TYPE = new Type<>(TrimsGalore.id("player_data"), PlayerDataPayload.class,
		PlayerDataPayload::read, PlayerDataPayload::write);

	public static <T> PlayerDataPayload of(ResourceLocation id, Codec<T> codec, T value) {
		return new PlayerDataPayload(id, Util.getOrThrow(codec.encodeStart(NbtOps.INSTANCE, value), IllegalStateException::new));
	}

	private static PlayerDataPayload read(FriendlyByteBuf buf) {
		ResourceLocation id = buf.readResourceLocation();
		CompoundTag tag = buf.readNbt(); // the value may be a list, so it travels under a key
		if (tag == null || !tag.contains("v")) {
			throw new DecoderException("Missing player data");
		}
		return new PlayerDataPayload(id, tag.get("v"));
	}

	private static void write(FriendlyByteBuf buf, PlayerDataPayload payload) {
		buf.writeResourceLocation(payload.id);
		CompoundTag tag = new CompoundTag();
		tag.put("v", payload.value);
		buf.writeNbt(tag);
	}

	@Override
	public Type<?> type() {
		return TYPE;
	}
}
