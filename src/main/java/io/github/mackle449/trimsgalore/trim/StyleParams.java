package io.github.mackle449.trimsgalore.trim;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A trim's own settings for its style's advanced options ({@code style_params} on {@code trimsgalore:trim}): param
 * name -> a number or an enum word. Absent = the style's defaults. The allowed ranges are declared per style
 * ({@link TrimStyle#params()}); stored values are always run through {@link #sanitize}, which <b>clamps</b> (never
 * rejects), so a trim whose style was retuned or whose data was tampered with still loads and renders.
 * Speed and offset are not params (tune armor edits the style's advanced page only).
 */
public record StyleParams(Map<String, Value> values) {
	/** A number or an enum word. */
	public sealed interface Value {
		record Num(double value) implements Value {
		}

		record Text(String value) implements Value {
		}

		Codec<Value> CODEC = Codec.either(Codec.DOUBLE, Codec.STRING).xmap(
			e -> e.map(Num::new, Text::new),
			v -> switch (v) {
				case Num n -> Either.left(n.value());
				case Text t -> Either.right(t.value());
			});

		StreamCodec<ByteBuf, Value> STREAM_CODEC = ByteBufCodecs.either(ByteBufCodecs.DOUBLE, ByteBufCodecs.STRING_UTF8).map(
			e -> e.map(Num::new, Text::new),
			v -> switch (v) {
				case Num n -> Either.left(n.value());
				case Text t -> Either.right(t.value());
			});
	}

	public static final Codec<StyleParams> CODEC = Codec.unboundedMap(StyleParamSpec.NAME, Value.CODEC).xmap(StyleParams::new, StyleParams::values);

	public static final StreamCodec<ByteBuf, StyleParams> STREAM_CODEC =
		ByteBufCodecs.<ByteBuf, String, Value, Map<String, Value>>map(java.util.HashMap::new, ByteBufCodecs.stringUtf8(64), Value.STREAM_CODEC, 64)
			.map(StyleParams::new, StyleParams::values);

	public StyleParams {
		values = Collections.unmodifiableMap(new TreeMap<>(values));
	}

	/** The number stored for {@code name}, if any. */
	public Optional<Double> number(String name) {
		return values.get(name) instanceof Value.Num n ? Optional.of(n.value()) : Optional.empty();
	}

	/** The enum word stored for {@code name}, if any. */
	public Optional<String> text(String name) {
		return values.get(name) instanceof Value.Text t ? Optional.of(t.value()) : Optional.empty();
	}

	/**
	 * These params as {@code specs} allow them: a name the style does not declare is dropped; a number is clamped to
	 * its range (rounded for an int; NaN becomes the default); a number for an enum, a word for a number, or a word
	 * the enum does not list is dropped (= the default). Empty = {@link Optional#empty()}.
	 */
	public static Optional<StyleParams> sanitize(Optional<StyleParams> params, Map<String, StyleParamSpec> specs) {
		if (params.isEmpty()) {
			return params;
		}
		Map<String, Value> out = new TreeMap<>();
		for (Map.Entry<String, Value> e : params.get().values().entrySet()) {
			StyleParamSpec spec = specs.get(e.getKey());
			if (spec == null) {
				continue;
			}
			switch (e.getValue()) {
				case Value.Num n when spec.type() != StyleParamSpec.Type.ENUM -> out.put(e.getKey(), new Value.Num(spec.clampNumber(n.value())));
				case Value.Text t when spec.type() == StyleParamSpec.Type.ENUM && spec.values().contains(t.value()) -> out.put(e.getKey(), t);
				default -> {
				}
			}
		}
		return out.isEmpty() ? Optional.empty() : Optional.of(new StyleParams(out));
	}
}
