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
import net.minecraft.resources.ResourceLocation;

/** 1.20.1's stand-in for a custom payload: its type says how to read and write it. */
public interface Payload {
	Type<?> type();

	/**
	 * @param read  must run where {@code RegistryView.current()} answers (the server thread, or the client in a world):
	 *              payloads that name a registry entry need it, and throw {@code DecoderException} without
	 * @param write the same, for those payloads
	 */
	record Type<T extends Payload>(ResourceLocation id, Function<FriendlyByteBuf, T> read, BiConsumer<FriendlyByteBuf, T> write) {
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
