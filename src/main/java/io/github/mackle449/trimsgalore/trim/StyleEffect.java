package io.github.mackle449.trimsgalore.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.TrimsGalore;
import java.util.Arrays;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;

/**
 * What a trim style does. Effects are code; the numbers are data (see {@link TrimStyle}). Serialized as an object
 * with a {@code "type"} id plus the effect's own fields, all of which are optional and default as documented.
 * Phase 3 step 1 only defines and validates them; nothing renders them yet.
 */
public sealed interface StyleEffect {
	Kind kind();

	/**
	 * True if the effect has an uncolored preset (client {@code UncoloredPresets}: a palette reproducing the style's own
	 * look plus its settings) to draw a trim with no palette ({@link PaletteSource.None}); a style may set
	 * {@code "uncolored": true} only on such an effect.
	 */
	default boolean supportsUncolored() {
		return false;
	}

	/**
	 * An effect that recolors the trim texture every frame from a vanilla animated texture (read at runtime, never
	 * copied): value = the texture's luminance, shade from the trim's palette. Magmatic and animated_texture (gateway) share all of the
	 * machinery ({@code LavaAnimations}, {@code LavaTrims}, {@code LavaShading}); they differ in these four answers.
	 */
	sealed interface Animated extends StyleEffect {
		/** The animated texture id ({@code assets/<ns>/textures/<path>.png} plus its {@code .mcmeta}). */
		Identifier texture();

		/** Time multiplier (1 = the texture's own pace). */
		float speed();

		/** How far the light is raised toward 15 (1 = full-bright, 11/15 = block light 11). */
		float glow();

		@Override
		default boolean supportsUncolored() {
			return true;
		}
	}

	/**
	 * Pulsing never touches light: the trim's palette slides. Brighter shades move down toward the darkest color
	 * (index 7) by up to {@code depth} palette steps and back up over {@code periodTicks}.
	 */
	record Pulsing(int periodTicks, float depth) implements StyleEffect {
		public static final int DEFAULT_PERIOD_TICKS = 40;
		public static final float DEFAULT_DEPTH = 7.0f;
		public static final float MAX_DEPTH = 7.0f;

		public static final MapCodec<Pulsing> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			ExtraCodecs.POSITIVE_INT.optionalFieldOf("period_ticks", DEFAULT_PERIOD_TICKS).forGetter(Pulsing::periodTicks),
			Codec.FLOAT.validate(v -> validDepth(v)
				? DataResult.success(v)
				: DataResult.error(() -> "depth must be in (0, " + MAX_DEPTH + "], got " + v))
				.optionalFieldOf("depth", DEFAULT_DEPTH).forGetter(Pulsing::depth)
		).apply(i, Pulsing::new));

		public Pulsing {
			require(periodTicks > 0, "period_ticks must be > 0, got " + periodTicks);
			require(validDepth(depth), "depth must be in (0, " + MAX_DEPTH + "], got " + depth);
		}

		private static boolean validDepth(float depth) {
			return depth > 0 && depth <= MAX_DEPTH;
		}

		/** Uncolored = a preset: the rainbow pulse (client {@code RainbowPulse}), each pulse coming back as the next color. */
		@Override
		public boolean supportsUncolored() {
			return true;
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

	/**
	 * Random pixels sparkle, computed at runtime and never repeating: every sparkle lands on a new random spot
	 * (seeded by position and cycle number). {@code sparklesPerTick} is how many new sparkle centres start per tick
	 * per 16x16 texels, {@code sparkleTicks} how long one sparkle lasts. Both are optional in JSON. A sparkle is drawn
	 * in the palette's lightest shade.
	 */
	record Twinkling(float sparklesPerTick, int sparkleTicks) implements StyleEffect {
		/**
		 * The old committed loop's rate: per texel and 8-tick slot a sparkle fired with chance 0.25 x 4 / 3 = 1/3, so
		 * 1/24 per texel per tick = 256/24 = 32/3 per 16x16 texels per tick.
		 */
		public static final float DEFAULT_SPARKLES_PER_TICK = 32f / 3f;
		/** 4 frames x 2 ticks, the length of the sparkle in the old committed loop. */
		public static final int DEFAULT_SPARKLE_TICKS = 8;
		public static final float MAX_SPARKLES_PER_TICK = 256f;
		public static final int MAX_SPARKLE_TICKS = 200;

		public static final MapCodec<Twinkling> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Codec.FLOAT.validate(v -> validRate(v)
				? DataResult.success(v)
				: DataResult.error(() -> "sparkles_per_tick must be in (0, " + MAX_SPARKLES_PER_TICK + "], got " + v))
				.optionalFieldOf("sparkles_per_tick", DEFAULT_SPARKLES_PER_TICK).forGetter(Twinkling::sparklesPerTick),
			Codec.INT.validate(v -> validSparkleTicks(v)
				? DataResult.success(v)
				: DataResult.error(() -> "sparkle_ticks must be in [1, " + MAX_SPARKLE_TICKS + "], got " + v))
				.optionalFieldOf("sparkle_ticks", DEFAULT_SPARKLE_TICKS).forGetter(Twinkling::sparkleTicks)
		).apply(i, Twinkling::new));

		public Twinkling {
			require(validRate(sparklesPerTick), "sparkles_per_tick must be in (0, " + MAX_SPARKLES_PER_TICK + "], got " + sparklesPerTick);
			require(validSparkleTicks(sparkleTicks), "sparkle_ticks must be in [1, " + MAX_SPARKLE_TICKS + "], got " + sparkleTicks);
		}

		/** The defaults. */
		public Twinkling() {
			this(DEFAULT_SPARKLES_PER_TICK, DEFAULT_SPARKLE_TICKS);
		}

		private static boolean validRate(float rate) {
			return rate > 0 && rate <= MAX_SPARKLES_PER_TICK;
		}

		private static boolean validSparkleTicks(int ticks) {
			return ticks >= 1 && ticks <= MAX_SPARKLE_TICKS;
		}

		@Override
		public Kind kind() {
			return Kind.TWINKLING;
		}
	}

	/**
	 * The trim itself becomes flowing lava: vanilla's animated lava texture, read at runtime, drives the trim's
	 * shading (a glowing crack): bright lava = palette shade 0, dark lava = shade 5. {@code source} picks the texture,
	 * {@code speed} multiplies time (1 = vanilla pace). Uncolored = a preset palette taken from the lava's own colors by
	 * brightness, shaded over the whole palette (0 to 7).
	 */
	record Magmatic(Source source, float speed) implements Animated {
		public static final Source DEFAULT_SOURCE = Source.FLOW;
		public static final float DEFAULT_SPEED = 1.0f;
		public static final float MAX_SPEED = 16.0f;

		/** The lava texture: {@code flow} = {@code minecraft:block/lava_flow}, {@code still} = {@code lava_still}. */
		public enum Source implements StringRepresentable {
			FLOW("flow", Identifier.withDefaultNamespace("block/lava_flow")),
			STILL("still", Identifier.withDefaultNamespace("block/lava_still"));

			public static final Codec<Source> CODEC = StringRepresentable.fromEnum(Source::values);

			private final String name;
			private final Identifier texture;

			Source(String name, Identifier texture) {
				this.name = name;
				this.texture = texture;
			}

			@Override
			public String getSerializedName() {
				return name;
			}

			/** The animated texture id ({@code assets/<ns>/textures/<path>.png} plus its {@code .mcmeta}). */
			public Identifier texture() {
				return texture;
			}
		}

		public static final MapCodec<Magmatic> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Source.CODEC.optionalFieldOf("source", DEFAULT_SOURCE).forGetter(Magmatic::source),
			Codec.FLOAT.validate(v -> validSpeed(v)
				? DataResult.success(v)
				: DataResult.error(() -> "speed must be in (0, " + MAX_SPEED + "], got " + v))
				.optionalFieldOf("speed", DEFAULT_SPEED).forGetter(Magmatic::speed)
		).apply(i, Magmatic::new));

		public Magmatic {
			require(source != null, "source must be set");
			require(validSpeed(speed), "speed must be in (0, " + MAX_SPEED + "], got " + speed);
		}

		/** The defaults: {@code lava_flow} at vanilla speed. */
		public Magmatic() {
			this(DEFAULT_SOURCE, DEFAULT_SPEED);
		}

		static boolean validSpeed(float speed) {
			return speed > 0 && speed <= MAX_SPEED;
		}

		@Override
		public Identifier texture() {
			return source.texture();
		}

		@Override
		public float glow() {
			return 1f;
		}

		@Override
		public Kind kind() {
			return Kind.MAGMATIC;
		}
	}

	/**
	 * The general animated-texture effect: the trim texture is recolored every frame from any animated texture
	 * ({@code source}, read at runtime, never copied): value = the texture's luminance, shade from the trim's palette
	 * in OKLab, the trim's own shades ignored. {@code light} is the block light the trim glows at (0-15, default 15);
	 * {@code speed} multiplies time. Gateway (the nether portal) is this effect as data: {@code block/nether_portal},
	 * light 11, shading over the whole palette (lightest 0, darkest 7). Uncolored = a preset palette taken from the
	 * texture's own colors by brightness. Like {@link Magmatic} it is palette shades only.
	 */
	record AnimatedTexture(Identifier source, float speed, int light) implements Animated {
		public static final int DEFAULT_LIGHT = 15;

		public static final MapCodec<AnimatedTexture> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Identifier.CODEC.fieldOf("source").forGetter(AnimatedTexture::source),
			Codec.FLOAT.validate(v -> Magmatic.validSpeed(v)
				? DataResult.success(v)
				: DataResult.error(() -> "speed must be in (0, " + Magmatic.MAX_SPEED + "], got " + v))
				.optionalFieldOf("speed", Magmatic.DEFAULT_SPEED).forGetter(AnimatedTexture::speed),
			Codec.intRange(0, 15).optionalFieldOf("light", DEFAULT_LIGHT).forGetter(AnimatedTexture::light)
		).apply(i, AnimatedTexture::new));

		public AnimatedTexture {
			require(source != null, "source must be set");
			require(Magmatic.validSpeed(speed), "speed must be in (0, " + Magmatic.MAX_SPEED + "], got " + speed);
			require(light >= 0 && light <= 15, "light must be 0-15, got " + light);
		}

		@Override
		public Identifier texture() {
			return source;
		}

		@Override
		public float glow() {
			return light / 15f;
		}

		@Override
		public Kind kind() {
			return Kind.ANIMATED_TEXTURE;
		}
	}

	/**
	 * The end portal's starry sky (Voided): every trim texel shows vanilla's {@code end_portal} shader (read at
	 * runtime), its 16 layer colors replaced by palette shades scaled to vanilla's peak channel per layer, times
	 * {@code brightness} (default 2, up to 8). Uncolored = a preset palette of vanilla's own layer colors at brightness 2
	 * (client {@code UncoloredPresets}). Screen-fixed, ignores world light, the trim's own shades ignored.
	 */
	record EndPortal(float brightness) implements StyleEffect {
		public static final float DEFAULT_BRIGHTNESS = 2.0f;
		public static final float MAX_BRIGHTNESS = 8.0f;

		public static final MapCodec<EndPortal> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Codec.FLOAT.validate(v -> validBrightness(v)
				? DataResult.success(v)
				: DataResult.error(() -> "brightness must be in (0, " + MAX_BRIGHTNESS + "], got " + v))
				.optionalFieldOf("brightness", DEFAULT_BRIGHTNESS).forGetter(EndPortal::brightness)
		).apply(i, EndPortal::new));

		public EndPortal {
			require(validBrightness(brightness), "brightness must be in (0, " + MAX_BRIGHTNESS + "], got " + brightness);
		}

		/** The default brightness (2, user 2026-11-14). */
		public EndPortal() {
			this(DEFAULT_BRIGHTNESS);
		}

		private static boolean validBrightness(float brightness) {
			return brightness > 0 && brightness <= MAX_BRIGHTNESS;
		}

		@Override
		public boolean supportsUncolored() {
			return true;
		}

		@Override
		public Kind kind() {
			return Kind.END_PORTAL;
		}
	}

	/**
	 * Living sculk (Echoing): the trim shows a vanilla animated texture ({@code source}, default {@code block/sculk},
	 * read at runtime, never copied) whose distinct colors, ranked by luminance (lightest first), map one for one onto
	 * the palette's shades; the trim's own shades are ignored. Light specks glow full-bright and nearby sounds set off
	 * client-side blooms (looks only). Uncolored = a preset palette of the texture's own 8 colors.
	 */
	record Echoing(Identifier source) implements StyleEffect {
		public static final Identifier DEFAULT_SOURCE = Identifier.withDefaultNamespace("block/sculk");

		public static final MapCodec<Echoing> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Identifier.CODEC.optionalFieldOf("source", DEFAULT_SOURCE).forGetter(Echoing::source)
		).apply(i, Echoing::new));

		public Echoing {
			require(source != null, "source must be set");
		}

		/** The default: {@code block/sculk}. */
		public Echoing() {
			this(DEFAULT_SOURCE);
		}

		@Override
		public boolean supportsUncolored() {
			return true;
		}

		@Override
		public Kind kind() {
			return Kind.ECHOING;
		}
	}

	/**
	 * Slime: a gradient through the palette scrolls down the wearer's body, head to boots. Shade =
	 * {@code shape(bodyY / band_px - t / period_ticks) * 7} over the palette, mixed with the texel's own shade by
	 * {@code mix} (0 = only the gradient, 1 = no gradient). {@code shape} is the wave ({@code tri} 0..1..0, {@code sine},
	 * {@code saw} 1..0 dark to light). {@code trim_brightness} (0..1) moves each color's OKLab lightness toward the texel's
	 * own shade lightness, so flat palettes still show the trim's shading. No lighting change. Standard style: period 60
	 * ticks (one step per tick), band 24 px, tri, mix 0.3, trim brightness 0. Uncolored = a preset (rainbow, saw, mix 0,
	 * trim brightness 1; client {@code UncoloredPresets}).
	 */
	record Slime(int periodTicks, float bandPx, float mix, Shape shape, float trimBrightness) implements StyleEffect {
		public static final int DEFAULT_PERIOD_TICKS = 60;
		public static final float DEFAULT_BAND_PX = 24f;
		public static final float DEFAULT_MIX = 0.3f;
		public static final Shape DEFAULT_SHAPE = Shape.TRI;
		public static final float DEFAULT_TRIM_BRIGHTNESS = 0f;

		/** The wave over one band: {@code tri} 1 - |2p - 1|, {@code sine} 0.5 - 0.5 cos 2 pi p, {@code saw} 1 - p. */
		public enum Shape implements StringRepresentable {
			TRI("tri"),
			SINE("sine"),
			SAW("saw");

			public static final Codec<Shape> CODEC = StringRepresentable.fromEnum(Shape::values);

			private final String name;

			Shape(String name) {
				this.name = name;
			}

			@Override
			public String getSerializedName() {
				return name;
			}

			/** The wave at phase {@code p} in [0, 1): 0..1. */
			public double at(double p) {
				return switch (this) {
					case TRI -> 1 - Math.abs(2 * p - 1);
					case SINE -> 0.5 - 0.5 * Math.cos(2 * Math.PI * p);
					case SAW -> 1 - p;
				};
			}
		}

		public static final MapCodec<Slime> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			ExtraCodecs.POSITIVE_INT.optionalFieldOf("period_ticks", DEFAULT_PERIOD_TICKS).forGetter(Slime::periodTicks),
			ExtraCodecs.POSITIVE_FLOAT.optionalFieldOf("band_px", DEFAULT_BAND_PX).forGetter(Slime::bandPx),
			Codec.FLOAT.optionalFieldOf("mix", DEFAULT_MIX).forGetter(Slime::mix),
			Shape.CODEC.optionalFieldOf("shape", DEFAULT_SHAPE).forGetter(Slime::shape),
			Codec.floatRange(0f, 1f).optionalFieldOf("trim_brightness", DEFAULT_TRIM_BRIGHTNESS).forGetter(Slime::trimBrightness)
		).apply(i, Slime::new));

		public Slime {
			require(periodTicks > 0, "period_ticks must be > 0, got " + periodTicks);
			require(bandPx > 0, "band_px must be > 0, got " + bandPx);
			require(mix >= 0 && mix <= 1, "mix must be in [0, 1], got " + mix);
			require(shape != null, "shape must be set");
			require(trimBrightness >= 0 && trimBrightness <= 1, "trim_brightness must be in [0, 1], got " + trimBrightness);
		}

		/** Triangle wave, no trim brightness blend. */
		public Slime(int periodTicks, float bandPx, float mix) {
			this(periodTicks, bandPx, mix, DEFAULT_SHAPE, DEFAULT_TRIM_BRIGHTNESS);
		}

		/** The defaults: period 60 ticks, band 24 px, mix 0.3, tri, trim brightness 0. */
		public Slime() {
			this(DEFAULT_PERIOD_TICKS, DEFAULT_BAND_PX, DEFAULT_MIX);
		}

		@Override
		public boolean supportsUncolored() {
			return true;
		}

		@Override
		public Kind kind() {
			return Kind.SLIME;
		}
	}

	/** The effect types, with their ids. */
	enum Kind {
		PULSING("pulsing", Pulsing.CODEC),
		GLOWING("glowing", Glowing.CODEC),
		TWINKLING("twinkling", Twinkling.CODEC),
		MAGMATIC("magmatic", Magmatic.CODEC),
		ANIMATED_TEXTURE("animated_texture", AnimatedTexture.CODEC),
		END_PORTAL("end_portal", EndPortal.CODEC),
		ECHOING("echoing", Echoing.CODEC),
		SLIME("slime", Slime.CODEC);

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

	private static void require(boolean ok, String message) {
		if (!ok) {
			throw new IllegalArgumentException(message);
		}
	}
}
