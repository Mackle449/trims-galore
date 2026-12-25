package io.github.mackle449.trimsgalore.platform;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import io.netty.handler.codec.DecoderException;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** 1.20.1's stand-in for a custom payload: its type says how to read and write it. */
public interface Payload {
	Type<?> type();

	/**
	 * @param read  must run where {@code RegistryView.current()} answers (the server thread, or the client in a world):
	 *              payloads that name a registry entry need it, and throw {@code DecoderException} without
	 * @param write the same, for those payloads
	 * @param payloadClass the record itself: Forge's channel finds a message's id by its class
	 */
	record Type<T extends Payload>(ResourceLocation id, Class<T> payloadClass, Function<FriendlyByteBuf, T> read,
			BiConsumer<FriendlyByteBuf, T> write) {
	}

	/**
	 * Reads a serverbound payload from {@code data} (a copy of its bytes, released here) and handles it; call on the
	 * server thread. Nothing for a player who has left. One that does not read, or leaves bytes over, applies nothing and
	 * disconnects its sender, as a malformed payload does on 1.21.1.
	 */
	static <T extends Payload> void receive(Type<T> type, FriendlyByteBuf data, ServerPlayer player, BiConsumer<T, ServerPlayer> handler) {
		T payload;
		try {
			if (!player.connection.isAcceptingMessages()) {
				return;
			}
			payload = type.read().apply(data);
			if (data.isReadable()) {
				throw new DecoderException(type.id() + " has " + data.readableBytes() + " bytes over");
			}
		} catch (RuntimeException e) {
			player.connection.disconnect(Component.translatable("disconnect.genericReason", "Internal Exception: " + e));
			return;
		} finally {
			data.release();
		}
		handler.accept(payload, player);
	}

	/** {@code writeWithCodec} for any codec: that takes compounds only, so the value goes under a key. */
	static <A> void writeCodec(FriendlyByteBuf buf, DynamicOps<Tag> ops, Codec<A> codec, A value) {
		buf.writeWithCodec(ops, codec.fieldOf("v").codec(), value);
	}

	/**
	 * Reads {@link #writeCodec}'s value. Not {@code readWithCodec}: that reads NBT without a size quota, and 1.21.1
	 * reads it under {@link FriendlyByteBuf#readNbt()}'s 2 MiB one.
	 */
	static <A> A readCodec(FriendlyByteBuf buf, DynamicOps<Tag> ops, Codec<A> codec) {
		CompoundTag tag = buf.readNbt();
		if (tag == null) {
			throw new DecoderException("Missing payload data");
		}
		return Util.getOrThrow(codec.fieldOf("v").codec().parse(ops, tag), DecoderException::new);
	}
}
