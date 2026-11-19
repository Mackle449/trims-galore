package io.github.mackle449.trimsgalore.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * The range of one advanced style parameter, declared in a {@code trim_style} JSON under {@code "params"}:
 * <ul>
 * <li>{@code {"type": "float", "min": 0, "max": 1, "default": 0.3}}: any number in the range;</li>
 * <li>{@code {"type": "int", ...}}: a whole number in the range (on/off switches are int 0..1);</li>
 * <li>{@code {"type": "enum", "values": ["tri", "sine"], "default": "tri"}}: one of the listed words.</li>
 * </ul>
 * See {@link StyleParams} for how stored values are checked against these.
 */
public record StyleParamSpec(Type type, double min, double max, double defaultNumber, List<String> values, String defaultText) {
	public enum Type {
		FLOAT("float"),
		INT("int"),
		ENUM("enum");

		public static final Codec<Type> CODEC = Codec.STRING.comapFlatMap(
			name -> java.util.Arrays.stream(values()).filter(t -> t.name.equals(name)).findFirst()
				.map(DataResult::success).orElseGet(() -> DataResult.error(() -> "Unknown param type " + name)),
			t -> t.name);

		private final String name;

		Type(String name) {
			this.name = name;
		}
	}

	/** A param name: lowercase letters, digits and underscores. */
	public static final Codec<String> NAME = Codec.STRING.validate(s -> s.matches("[a-z][a-z0-9_]*")
		? DataResult.success(s)
		: DataResult.error(() -> "Bad param name '" + s + "'"));

	private static MapCodec<StyleParamSpec> numberCodec(Type type) {
		return RecordCodecBuilder.mapCodec(i -> i.group(
			Codec.DOUBLE.fieldOf("min").forGetter(StyleParamSpec::min),
			Codec.DOUBLE.fieldOf("max").forGetter(StyleParamSpec::max),
			Codec.DOUBLE.fieldOf("default").forGetter(StyleParamSpec::defaultNumber)
		).apply(i, (min, max, def) -> number(type, min, max, def)));
	}

	private static final MapCodec<StyleParamSpec> ENUM_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		Codec.STRING.listOf().fieldOf("values").forGetter(StyleParamSpec::values),
		Codec.STRING.fieldOf("default").forGetter(StyleParamSpec::defaultText)
	).apply(i, StyleParamSpec::choice));

	public static final Codec<StyleParamSpec> CODEC = Type.CODEC
		.<StyleParamSpec>dispatch("type", StyleParamSpec::type, t -> t == Type.ENUM ? ENUM_CODEC : numberCodec(t))
		.flatXmap(StyleParamSpec::checked, StyleParamSpec::checked);

	/** The map form used in a style JSON: param name -> spec. */
	public static final Codec<Map<String, StyleParamSpec>> MAP = Codec.unboundedMap(NAME, CODEC);

	/** A number param. */
	public static StyleParamSpec number(Type type, double min, double max, double defaultNumber) {
		return new StyleParamSpec(type, min, max, defaultNumber, List.of(), "");
	}

	/** An enum param. */
	public static StyleParamSpec choice(List<String> values, String defaultText) {
		return new StyleParamSpec(Type.ENUM, 0, 0, 0, values, defaultText);
	}

	private static DataResult<StyleParamSpec> checked(StyleParamSpec spec) {
		if (spec.type == Type.ENUM) {
			if (spec.values.isEmpty() || new HashSet<>(spec.values).size() != spec.values.size()) {
				return DataResult.error(() -> "An enum param needs distinct values, got " + spec.values);
			}
			if (!spec.values.contains(spec.defaultText)) {
				return DataResult.error(() -> "Enum default '" + spec.defaultText + "' is not one of " + spec.values);
			}
			return DataResult.success(spec);
		}
		boolean finite = Double.isFinite(spec.min) && Double.isFinite(spec.max) && Double.isFinite(spec.defaultNumber);
		if (!finite || spec.min > spec.max || spec.defaultNumber < spec.min || spec.defaultNumber > spec.max) {
			return DataResult.error(() -> "A number param needs min <= default <= max, got " + spec.min + ", "
				+ spec.defaultNumber + ", " + spec.max);
		}
		if (spec.type == Type.INT && (spec.min != Math.rint(spec.min) || spec.max != Math.rint(spec.max)
				|| spec.defaultNumber != Math.rint(spec.defaultNumber))) {
			return DataResult.error(() -> "An int param needs whole min, max and default");
		}
		return DataResult.success(spec);
	}

	/** The value the spec allows closest to {@code value}: clamped, and rounded for an int; the default for NaN. */
	public double clampNumber(double value) {
		if (Double.isNaN(value)) {
			return defaultNumber;
		}
		double v = Math.max(min, Math.min(max, value));
		return type == Type.INT ? Math.rint(v) : v;
	}
}
