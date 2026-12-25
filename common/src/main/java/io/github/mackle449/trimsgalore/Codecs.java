package io.github.mackle449.trimsgalore;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

/** What 1.20.1's DataFixerUpper 6 lacks, named as the newer methods are. */
public final class Codecs {
	private Codecs() {
	}

	public static <A> Codec<A> validate(Codec<A> codec, Function<A, DataResult<A>> check) {
		return codec.flatXmap(check, check);
	}

	/** A list of {@code min} to {@code max} entries. */
	public static <A> Codec<List<A>> listOf(Codec<A> codec, int min, int max) {
		return validate(codec.listOf(), list -> list.size() >= min && list.size() <= max ? DataResult.success(list)
			: DataResult.error(() -> "List needs " + min + " to " + max + " entries, got " + list.size()));
	}

	/** {@code primary}, else {@code alternative} on decode; always encodes with {@code primary}. */
	public static <A> Codec<A> withAlternative(Codec<A> primary, Codec<? extends A> alternative) {
		return Codec.either(primary, alternative).xmap(e -> e.map(a -> a, a -> a), com.mojang.datafixers.util.Either::left);
	}

	/**
	 * Missing = empty; present but bad = the decode fails. DFU 6's {@code optionalFieldOf} drops a bad value
	 * silently, newer versions fail: use this for every optional field.
	 */
	public static <A> MapCodec<Optional<A>> strictOptionalField(String name, Codec<A> codec) {
		return new MapCodec<>() {
			@Override
			public <T> Stream<T> keys(DynamicOps<T> ops) {
				return Stream.of(ops.createString(name));
			}

			@Override
			public <T> DataResult<Optional<A>> decode(DynamicOps<T> ops, MapLike<T> input) {
				T value = input.get(name);
				if (value == null) {
					return DataResult.success(Optional.empty());
				}
				DataResult<A> parsed = codec.parse(ops, value);
				// No partial result: DFU 6 range checks keep the bad value as one, and a record would be built from it.
				return parsed.error().<DataResult<Optional<A>>>map(e -> DataResult.error(() -> name + ": " + e.message()))
					.orElseGet(() -> parsed.map(Optional::of));
			}

			@Override
			public <T> RecordBuilder<T> encode(Optional<A> input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
				return input.isEmpty() ? prefix : prefix.add(name, codec.encodeStart(ops, input.get()));
			}
		};
	}

	/** {@link #strictOptionalField(String, Codec)} with a default, which is not written. */
	public static <A> MapCodec<A> strictOptionalField(String name, Codec<A> codec, A fallback) {
		return strictOptionalField(name, codec).xmap(o -> o.orElse(fallback),
			a -> Objects.equals(a, fallback) ? Optional.empty() : Optional.of(a));
	}
}
