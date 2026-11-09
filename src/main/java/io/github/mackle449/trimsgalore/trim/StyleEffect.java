package io.github.mackle449.trimsgalore.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.TrimsGalore;
import java.util.Arrays;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

/**
 * What a trim style does. Effects are code; the numbers are data (see {@link TrimStyle}). Serialized as an object
 * with a {@code "type"} id plus the effect's own fields, all of which are optional and default as documented.
 * Phase 3 step 1 only defines and validates them; nothing renders them yet.
 */
public sealed interface StyleEffect {
	Kind kind();

	/**
	 * The trim's light breathes from the surrounding light up to full-bright ({@code peakGlow} = 1) and back over
	 * {@code periodTicks}. GUI icons are always full-bright, so there it is a color pulse between
	 * {@code guiMinBrightness} and 1 on the same clock.
	 */
	record Pulsing(int periodTicks, float peakGlow, float guiMinBrightness) implements StyleEffect {
		public static final int DEFAULT_PERIOD_TICKS = 40;
		public static final float DEFAULT_PEAK_GLOW = 1.0f;
		public static final float DEFAULT_GUI_MIN_BRIGHTNESS = 0.75f;

		public static final MapCodec<Pulsing> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			ExtraCodecs.POSITIVE_INT.optionalFieldOf("period_ticks", DEFAULT_PERIOD_TICKS).forGetter(Pulsing::periodTicks),
			range("peak_glow", false).optionalFieldOf("peak_glow", DEFAULT_PEAK_GLOW).forGetter(Pulsing::peakGlow),
			range("gui_min_brightness", true).optionalFieldOf("gui_min_brightness", DEFAULT_GUI_MIN_BRIGHTNESS).forGetter(Pulsing::guiMinBrightness)
		).apply(i, Pulsing::new));

		public Pulsing {
			require(periodTicks > 0, "period_ticks must be > 0, got " + periodTicks);
			require(inRange(peakGlow, false), "peak_glow must be in (0, 1], got " + peakGlow);
			require(inRange(guiMinBrightness, true), "gui_min_brightness must be in [0, 1], got " + guiMinBrightness);
		}

		@Override
		public Kind kind() {
			return Kind.PULSING;
		}
	}

	/** Full-bright. */
	record Glowing() implements StyleEffect {
		public static final MapCodec<Glowing> CODEC = MapCodec.unit(Glowing::new);

		@Override
		public Kind kind() {
			return Kind.GLOWING;
		}
	}

	/** Random pixels sparkle: {@code density} is the fraction of trim pixels lit, each for {@code durationTicks}. */
	record Twinkling(float density, int durationTicks) implements StyleEffect {
		public static final float DEFAULT_DENSITY = 0.08f;
		public static final int DEFAULT_DURATION_TICKS = 10;

		public static final MapCodec<Twinkling> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			range("density", false).optionalFieldOf("density", DEFAULT_DENSITY).forGetter(Twinkling::density),
			ExtraCodecs.POSITIVE_INT.optionalFieldOf("duration_ticks", DEFAULT_DURATION_TICKS).forGetter(Twinkling::durationTicks)
		).apply(i, Twinkling::new));

		public Twinkling {
			require(inRange(density, false), "density must be in (0, 1], got " + density);
			require(durationTicks > 0, "duration_ticks must be > 0, got " + durationTicks);
		}

		@Override
		public Kind kind() {
			return Kind.TWINKLING;
		}
	}

	/** A hot band (fraction {@code width} of the trim) flows across the trim every {@code periodTicks}. */
	record Magmatic(int periodTicks, float width) implements StyleEffect {
		public static final int DEFAULT_PERIOD_TICKS = 80;
		public static final float DEFAULT_WIDTH = 0.25f;

		public static final MapCodec<Magmatic> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			ExtraCodecs.POSITIVE_INT.optionalFieldOf("period_ticks", DEFAULT_PERIOD_TICKS).forGetter(Magmatic::periodTicks),
			range("width", false).optionalFieldOf("width", DEFAULT_WIDTH).forGetter(Magmatic::width)
		).apply(i, Magmatic::new));

		public Magmatic {
			require(periodTicks > 0, "period_ticks must be > 0, got " + periodTicks);
			require(inRange(width, false), "width must be in (0, 1], got " + width);
		}

		@Override
		public Kind kind() {
			return Kind.MAGMATIC;
		}
	}

	/** The effect types, with their ids. */
	enum Kind {
		PULSING("pulsing", Pulsing.CODEC),
		GLOWING("glowing", Glowing.CODEC),
		TWINKLING("twinkling", Twinkling.CODEC),
		MAGMATIC("magmatic", Magmatic.CODEC);

		private final Identifier id;
		private final MapCodec<? extends StyleEffect> codec;

		Kind(String path, MapCodec<? extends StyleEffect> codec) {
			this.id = TrimsGalore.id(path);
			this.codec = codec;
		}

		public Identifier id() {
			return id;
		}

		MapCodec<? extends StyleEffect> codec() {
			return codec;
		}

		static DataResult<Kind> byId(Identifier id) {
			return Arrays.stream(values()).filter(k -> k.id.equals(id)).findFirst()
				.map(DataResult::success)
				.orElseGet(() -> DataResult.error(() -> "Unknown style effect type " + id));
		}
	}

	/** Dispatches on {@code "type"} (e.g. {@code "trimsgalore:pulsing"}). */
	Codec<StyleEffect> CODEC = Identifier.CODEC.comapFlatMap(Kind::byId, Kind::id)
		.<StyleEffect>dispatch("type", StyleEffect::kind, Kind::codec);

	private static boolean inRange(float value, boolean lowerInclusive) {
		return (lowerInclusive ? value >= 0 : value > 0) && value <= 1;
	}

	private static Codec<Float> range(String name, boolean lowerInclusive) {
		return Codec.FLOAT.validate(value -> inRange(value, lowerInclusive)
			? DataResult.success(value)
			: DataResult.error(() -> name + " must be in " + (lowerInclusive ? "[0, 1]" : "(0, 1]") + ", got " + value));
	}

	private static void require(boolean ok, String message) {
		if (!ok) {
			throw new IllegalArgumentException(message);
		}
	}
}
