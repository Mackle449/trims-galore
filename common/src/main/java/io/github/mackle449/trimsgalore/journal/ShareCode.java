package io.github.mackle449.trimsgalore.journal;

import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleParamSpec;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.StyleParams.Value;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.equipment.trim.TrimMaterial;

/**
 * Dust share codes (user, 2026-12-23): {@code tgd1:} + base64 (no padding; {@code -} and {@code +} for 62 and 63, since
 * Markdown eats a {@code _}) of a zlib stream (preset dictionary
 * {@link #DICTIONARY}) holding one {@link JournalEntry} and the 8 colors it showed for the sharer. A public format,
 * the same bytes on every Minecraft version: ids are strings, never registry numbers or NBT. Pure and registry-free;
 * what is missing on the reader's side is {@link #adapt}'s job. {@code tg1:} is the drawn designs' prefix, not this.
 *
 * <p>Version 1 payload ({@code str} = varint byte length + UTF-8; {@code id} = u8 namespace (0 minecraft, 1
 * trimsgalore, 2 = a str follows) + str path; {@code varint} = unsigned LEB128):
 * <pre>
 * u8 flags: bits 0-1 palette kind (0 blend, 1 colors, 2 none), 4 style, 8 glow, 16 additive, 32 params, 64 alpha
 * str name
 * 8 colors: RGB, or ARGB with the alpha flag (kind colors: these are the palette)
 * blend only: u8 n, n x (id material, varint weight)
 * [id style]
 * u8 n, n x id (mortar parts)
 * [id additive]
 * [u8 n, n x (str name, u8 type: 0 number | 1 str word | 2 pairs: u8 count, u8 width 2|4, count x width numbers)]
 * number: u8 tag; 0-6: zigzag varint m = m / 10^tag; 7: zigzag varint m = m / 86400; 8: the 8 IEEE bytes
 * </pre>
 * Anything else (another flag, byte or length) is a bad code. {@link #DICTIONARY} and this layout never change within
 * version 1: the fixed sample codes in {@code ShareCodeTest} must stay readable.
 */
public final class ShareCode {
	public static final String PREFIX = "tgd1:";
	/** How much pasted text is searched for a code. */
	static final int MAX_TEXT = 1 << 16;
	/** Longest base64 body that is decoded, and most bytes it may inflate to: well above any real dust. */
	static final int MAX_CHARS = 11_000;
	static final int MAX_BYTES = 8192;
	private static final int MAX_ID_CHARS = 256;

	/** Words most codes hold, so deflate starts out knowing them (rarest first). Frozen for version 1. */
	private static final byte[] DICTIONARY = ("breathing_speedidle_pulse_ticksbloom_footstepsbloom_soundsbloom_attacksbloom_hurtbloom_lifebloom_speed"
		+ "bloom_shadebloom_colorsparkles_per_ticksparkle_tickscolor_shadepeakshapesizenearest_shadefarthest_shadestar_speed"
		+ "star_scalelayer_minlayer_maxanchorbackgroundstar_blendblend_strengthbrightnesstrim_brightnessband_pxdirectionmix"
		+ "lightest_shadedarkest_shadesmoothinglightspeedsourceflowstillscreenarmorend_skyshade_lightendarkensmoothblinkpixel"
		+ "halocrosspalettelightestrandomunderwhitestepholdloopslidefadelineartrisinesawdownsmoothglowcolor_fade"
		+ "past_darkestmodeperiod_ticksstopscurveDustTunedShared dustechoingslimevoidedgatewaymagmatictwinklingpulsing"
		+ "echo_shardnether_starmagma_creamblaze_powderslime_ballglowstone_dustdragon_breathglow_ink_sac"
		+ "coalresinamethystlapisdiamondemeraldcopperredstonenetheriteironquartz_ingotgold").getBytes(StandardCharsets.UTF_8);

	private static final double[] SCALES = {1, 10, 100, 1_000, 10_000, 100_000, 1_000_000, 86_400};
	private static final int RAW_NUMBER = 8;
	private static final Pattern CODE = Pattern.compile("tgd(\\d{1,4}):([A-Za-z0-9+-]+)");

	private static final int KIND_BLEND = 0;
	private static final int KIND_COLORS = 1;
	private static final int KIND_NONE = 2;
	private static final int STYLE = 4;
	private static final int GLOW = 8;
	private static final int ADDITIVE = 16;
	private static final int PARAMS = 32;
	private static final int ALPHA = 64;

	/** What {@link #read} found. */
	public sealed interface Read {
		/** The dust in the code and the 8 colors its sharer saw. */
		record Ok(JournalEntry entry, TrimPalette colors) implements Read {
		}

		enum Failure implements Read {
			/** No code in the text. */
			NO_CODE,
			/** A code that is damaged or not ours. */
			BAD,
			/** A code of a later format version. */
			NEWER
		}
	}

	/** A shared dust as this game can use it; the flags say what it had to do without. */
	public record Adapted(JournalEntry entry, boolean unknownMaterial, boolean unknownStyle) {
	}

	private ShareCode() {
	}

	/** The code for {@code entry}, which shows as {@code shown} (ignored for a tuned palette, which is its own colors). */
	public static String encode(JournalEntry entry, TrimPalette shown) {
		List<Integer> colors = (entry.palette() instanceof PaletteSource.Colors c ? c.palette() : shown).colors();
		boolean alpha = colors.stream().anyMatch(c -> c >>> 24 != 0xFF);
		int kind = switch (entry.palette()) {
			case PaletteSource.Blend b -> KIND_BLEND;
			case PaletteSource.Colors c -> KIND_COLORS;
			case PaletteSource.None n -> KIND_NONE;
			case PaletteSource.Ref r -> throw new IllegalArgumentException("a journal entry has no palette reference");
		};
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(kind | (entry.style().isPresent() ? STYLE : 0) | (entry.glow() ? GLOW : 0) | (entry.additive().isPresent() ? ADDITIVE : 0)
			| (entry.params().isPresent() ? PARAMS : 0) | (alpha ? ALPHA : 0));
		string(out, entry.name());
		for (int color : colors) {
			for (int shift = alpha ? 24 : 16; shift >= 0; shift -= 8) {
				out.write(color >>> shift);
			}
		}
		if (entry.palette() instanceof PaletteSource.Blend blend) {
			var weights = blend.composition().weights();
			out.write(weights.size());
			weights.forEach((key, weight) -> {
				id(out, key.identifier());
				varint(out, weight);
			});
		}
		entry.style().ifPresent(id -> id(out, id));
		out.write(entry.parts().size());
		entry.parts().forEach(id -> id(out, id));
		entry.additive().ifPresent(id -> id(out, id));
		entry.params().ifPresent(params -> params(out, params));
		return PREFIX + text(deflate(out.toByteArray()));
	}

	/** Base64url with {@code +} where it has {@code _}. */
	static String text(byte[] bytes) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes).replace('_', '+');
	}

	/** The first readable code in {@code text} (a whole comment may be pasted); never throws. */
	public static Read read(String text) {
		if (text == null) {
			return Read.Failure.NO_CODE;
		}
		Matcher m = CODE.matcher(text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text);
		Read first = Read.Failure.NO_CODE;
		while (m.find()) {
			Read read = read(m.group(1), m.group(2));
			if (read instanceof Read.Ok) {
				return read;
			}
			if (first == Read.Failure.NO_CODE) {
				first = read;
			}
		}
		return first;
	}

	private static Read read(String version, String body) {
		int v = Integer.parseInt(version);
		if (v != 1) {
			return v > 1 ? Read.Failure.NEWER : Read.Failure.BAD;
		}
		if (body.length() > MAX_CHARS) {
			return Read.Failure.BAD;
		}
		try {
			return parse(ByteBuffer.wrap(inflate(Base64.getUrlDecoder().decode(body.replace('+', '_')))));
		} catch (DataFormatException | RuntimeException e) {
			return Read.Failure.BAD;
		}
	}

	/**
	 * {@code read} made usable here. A material this game lacks: the sharer's 8 colors as a tuned palette. A style it
	 * lacks (or a special dust whose style is not special here): no style and no params, glow kept, a special dust as
	 * its colors. Params are clamped to the style's ranges; mortar parts and additive are dropped if any item is missing.
	 *
	 * @param specs the known style's param ranges, empty for an unknown style
	 */
	public static Adapted adapt(Read.Ok read, Predicate<Identifier> material,
			Function<Identifier, Optional<Map<String, StyleParamSpec>>> specs,
			Predicate<Identifier> specialStyle, Predicate<Identifier> item) {
		JournalEntry in = read.entry();
		PaletteSource palette = in.palette();
		boolean unknownStyle = in.style().isPresent() && (specs.apply(in.style().get()).isEmpty()
			|| in.special() && !specialStyle.test(in.style().get()));
		Optional<Identifier> style = unknownStyle ? Optional.empty() : in.style();
		boolean unknownMaterial = palette instanceof PaletteSource.Blend b
			&& !b.composition().weights().keySet().stream().allMatch(k -> material.test(k.identifier()));
		if (unknownMaterial || in.special() && unknownStyle) {
			palette = new PaletteSource.Colors(read.colors());
		}
		boolean recipe = !unknownMaterial && in.parts().stream().allMatch(item) && in.additive().map(item::test).orElse(true);
		Optional<StyleParams> params = style.flatMap(id -> StyleParams.sanitize(in.params(), specs.apply(id).orElseThrow()));
		return new Adapted(new JournalEntry(in.name(), palette, style, in.glow(), recipe ? in.parts() : List.of(),
			recipe && style.isPresent() ? in.additive() : Optional.empty(), params), unknownMaterial, unknownStyle);
	}

	// ---- payload ----------------------------------------------------------------------------------------------

	private static Read.Ok parse(ByteBuffer in) {
		int flags = in.get() & 0xFF;
		int kind = flags & 3;
		require(flags < 128 && kind <= KIND_NONE);
		String name = TrimDesign.cleanName(string(in)).orElseThrow(IllegalArgumentException::new);
		List<Integer> colors = new ArrayList<>(TrimPalette.SIZE);
		for (int i = 0; i < TrimPalette.SIZE; i++) {
			int color = (flags & ALPHA) != 0 ? in.getInt() : 0xFF000000 | (in.get() & 0xFF) << 16 | (in.get() & 0xFF) << 8 | in.get() & 0xFF;
			colors.add(color);
		}
		TrimPalette shown = new TrimPalette(colors);
		PaletteSource palette = switch (kind) {
			case KIND_BLEND -> new PaletteSource.Blend(composition(in));
			case KIND_COLORS -> new PaletteSource.Colors(shown);
			default -> new PaletteSource.None();
		};
		Optional<Identifier> style = (flags & STYLE) != 0 ? Optional.of(id(in)) : Optional.empty();
		int count = in.get() & 0xFF;
		require(count <= JournalEntry.MAX_PARTS);
		List<Identifier> parts = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			parts.add(id(in));
		}
		Optional<Identifier> additive = (flags & ADDITIVE) != 0 ? Optional.of(id(in)) : Optional.empty();
		Optional<StyleParams> params = (flags & PARAMS) != 0 ? Optional.of(params(in)) : Optional.empty();
		require(!in.hasRemaining());
		JournalEntry entry = new JournalEntry(name, palette, style, (flags & GLOW) != 0, parts, additive, params);
		return new Read.Ok(JournalEntry.check(entry).getOrThrow(), shown);
	}

	private static DustComposition composition(ByteBuffer in) {
		int n = in.get() & 0xFF;
		require(n <= DustComposition.MAX_MATERIALS);
		Map<ResourceKey<TrimMaterial>, Integer> weights = new LinkedHashMap<>();
		for (int i = 0; i < n; i++) {
			ResourceKey<TrimMaterial> key = ResourceKey.create(Registries.TRIM_MATERIAL, id(in));
			require(weights.put(key, Math.toIntExact(varint(in))) == null);
		}
		return DustComposition.create(weights).getOrThrow();
	}

	private static void params(ByteArrayOutputStream out, StyleParams params) {
		out.write(params.values().size());
		params.values().forEach((name, value) -> {
			string(out, name);
			switch (value) {
				case Value.Num n -> {
					out.write(0);
					number(out, n.value());
				}
				case Value.Text t -> {
					out.write(1);
					string(out, t.value());
				}
				case Value.Pairs p -> {
					out.write(2);
					out.write(p.pairs().size());
					int width = p.pairs().stream().anyMatch(q -> Double.doubleToLongBits(q.c()) != 0 || Double.doubleToLongBits(q.d()) != 0) ? 4 : 2;
					out.write(width);
					for (Value.Pair q : p.pairs()) {
						number(out, q.a());
						number(out, q.b());
						if (width == 4) {
							number(out, q.c());
							number(out, q.d());
						}
					}
				}
			}
		});
	}

	private static StyleParams params(ByteBuffer in) {
		int n = in.get() & 0xFF;
		require(n >= 1 && n <= 64);
		Map<String, Value> values = new TreeMap<>();
		Set<String> seen = new HashSet<>();
		for (int i = 0; i < n; i++) {
			String name = string(in);
			require(name.length() <= 64 && seen.add(name));
			values.put(name, switch (in.get()) {
				case 0 -> new Value.Num(number(in));
				case 1 -> new Value.Text(string(in));
				case 2 -> pairs(in);
				default -> throw new IllegalArgumentException();
			});
		}
		return new StyleParams(values).lenient();
	}

	private static Value.Pairs pairs(ByteBuffer in) {
		int count = in.get() & 0xFF;
		int width = in.get();
		require(count <= Value.MAX_PAIRS && (width == 2 || width == 4));
		Value.Pair[] pairs = new Value.Pair[count];
		for (int i = 0; i < count; i++) {
			double a = number(in);
			double b = number(in);
			pairs[i] = width == 2 ? new Value.Pair(a, b) : new Value.Pair(a, b, number(in), number(in));
		}
		return new Value.Pairs(Arrays.asList(pairs));
	}

	/** The shortest form that reads back bit for bit: a decimal, a 86400th (dragged timeline points) or the raw bytes. */
	private static void number(ByteArrayOutputStream out, double v) {
		for (int tag = 0; tag < SCALES.length; tag++) {
			double m = Math.rint(v * SCALES[tag]);
			if (Math.abs(m) < 1e15 && Double.doubleToLongBits((long) m / SCALES[tag]) == Double.doubleToLongBits(v)) {
				out.write(tag);
				varint(out, ((long) m << 1) ^ ((long) m >> 63));
				return;
			}
		}
		out.write(RAW_NUMBER);
		out.writeBytes(ByteBuffer.allocate(8).putDouble(v).array());
	}

	private static double number(ByteBuffer in) {
		int tag = in.get() & 0xFF;
		if (tag == RAW_NUMBER) {
			return in.getDouble();
		}
		require(tag < SCALES.length);
		long z = varint(in);
		return ((z >>> 1) ^ -(z & 1)) / SCALES[tag];
	}

	private static void varint(ByteArrayOutputStream out, long v) {
		while ((v & ~0x7FL) != 0) {
			out.write((int) (v & 0x7F) | 0x80);
			v >>>= 7;
		}
		out.write((int) v);
	}

	private static long varint(ByteBuffer in) {
		long v = 0;
		for (int shift = 0; shift < 64; shift += 7) {
			byte b = in.get();
			v |= (long) (b & 0x7F) << shift;
			if (b >= 0) {
				return v;
			}
		}
		throw new IllegalArgumentException();
	}

	private static void string(ByteArrayOutputStream out, String s) {
		byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
		varint(out, bytes.length);
		out.writeBytes(bytes);
	}

	private static String string(ByteBuffer in) {
		long length = varint(in);
		require(length >= 0 && length <= Math.min(in.remaining(), MAX_ID_CHARS));
		byte[] bytes = new byte[(int) length];
		in.get(bytes);
		return new String(bytes, StandardCharsets.UTF_8);
	}

	private static void id(ByteArrayOutputStream out, Identifier id) {
		int namespace = switch (id.getNamespace()) {
			case "minecraft" -> 0;
			case "trimsgalore" -> 1;
			default -> 2;
		};
		out.write(namespace);
		if (namespace == 2) {
			string(out, id.getNamespace());
		}
		string(out, id.getPath());
	}

	private static Identifier id(ByteBuffer in) {
		String namespace = switch (in.get()) {
			case 0 -> "minecraft";
			case 1 -> "trimsgalore";
			case 2 -> string(in);
			default -> throw new IllegalArgumentException();
		};
		return Identifier.fromNamespaceAndPath(namespace, string(in));
	}

	private static void require(boolean ok) {
		if (!ok) {
			throw new IllegalArgumentException();
		}
	}

	// ---- compression ------------------------------------------------------------------------------------------

	static byte[] deflate(byte[] raw) {
		Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
		try {
			deflater.setDictionary(DICTIONARY);
			deflater.setInput(raw);
			deflater.finish();
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buffer = new byte[512];
			while (!deflater.finished()) {
				out.write(buffer, 0, deflater.deflate(buffer));
			}
			return out.toByteArray();
		} finally {
			deflater.end();
		}
	}

	/** The whole stream (checksum verified) if it is at most {@link #MAX_BYTES} and nothing follows it. */
	private static byte[] inflate(byte[] compressed) throws DataFormatException {
		Inflater inflater = new Inflater();
		try {
			inflater.setInput(compressed);
			byte[] out = new byte[MAX_BYTES + 1];
			int size = 0;
			while (!inflater.finished() && size <= MAX_BYTES) {
				int n = inflater.inflate(out, size, out.length - size);
				size += n;
				if (n == 0 && inflater.needsDictionary()) {
					inflater.setDictionary(DICTIONARY);
				} else if (n == 0 && !inflater.finished()) {
					break; // truncated
				}
			}
			require(inflater.finished() && size <= MAX_BYTES && inflater.getRemaining() == 0);
			return Arrays.copyOf(out, size);
		} finally {
			inflater.end();
		}
	}
}
