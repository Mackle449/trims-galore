package io.github.mackle449.trimsgalore.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.tuner.TunerPresets;
import io.github.mackle449.trimsgalore.journal.ShareCode.Read;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleParamSpec;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.StyleParams.Value;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.armortrim.TrimMaterial;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Dust share codes: every kind of dust round-trips, the v1 sample codes stay readable, hostile text is refused. */
class ShareCodeTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static final TrimPalette GOLD = TrimPalette.of(0xFFDEB12D, 0xFFD5A42A, 0xFFB98F22, 0xFFA77E1B, 0xFF936F17, 0xFF846311, 0xFF6F520E, 0xFF5C430A);
	private static final TrimPalette SUNSET = TrimPalette.of(0xFFFFF3B0, 0xFFFFD166, 0xFFF4A259, 0xFFE76F51, 0xFFC44536, 0xFF8E2C48, 0xFF5B1F4F, 0xFF32133F);

	private static ResourceLocation mc(String path) {
		return new ResourceLocation(path);
	}

	private static ResourceLocation tg(String path) {
		return TrimsGalore.id(path);
	}

	/** {@code materials} in equal parts (the last takes the remainder). */
	private static PaletteSource blend(ResourceLocation... materials) {
		Map<ResourceKey<TrimMaterial>, Integer> weights = new LinkedHashMap<>();
		int part = DustComposition.TOTAL / materials.length;
		for (int i = 0; i < materials.length; i++) {
			weights.put(ResourceKey.create(Registries.TRIM_MATERIAL, materials[i]),
				i == materials.length - 1 ? DustComposition.TOTAL - part * i : part);
		}
		return new PaletteSource.Blend(DustComposition.create(weights).result().orElseThrow());
	}

	private static JournalEntry entry(String name, PaletteSource palette, ResourceLocation style, boolean glow, Map<String, Value> params) {
		return new JournalEntry(name, palette, Optional.ofNullable(style), glow, List.of(), Optional.empty(),
			params.isEmpty() ? Optional.empty() : Optional.of(new StyleParams(params)));
	}

	private static Value num(double v) {
		return new Value.Num(v);
	}

	private static Value word(String v) {
		return new Value.Text(v);
	}

	/** A Pulsing dust as the Advanced page leaves it: every declared param, the timeline given. */
	private static Map<String, Value> pulsing(List<Value.Pair> stops, List<Value.Pair> curve) {
		return Map.of("period_ticks", num(320), "mode", word("fade"), "past_darkest", word("hold"), "smooth", num(1),
			"color_fade", word("smooth"), "stops", new Value.Pairs(stops), "curve", new Value.Pairs(curve));
	}

	private static JournalEntry plain() {
		return entry("Dust 1", blend(mc("gold")), null, false, Map.of());
	}

	private static JournalEntry mixed() {
		return entry("Sunset mix", blend(mc("gold"), mc("redstone"), mc("amethyst")), tg("slime"), true, Map.of());
	}

	private static JournalEntry tuned() {
		return entry("Shared dust", new PaletteSource.Colors(SUNSET), tg("pulsing"), true, pulsing(List.of(), List.of()));
	}

	/** The timeline the "fade between colors" switch lays out: 8 stops, 16 curve points. */
	private static JournalEntry fade() {
		Map<String, Value> layout = TunerPresets.fadeLayout();
		return entry("Shared dust", new PaletteSource.Colors(SUNSET), tg("pulsing"), true,
			pulsing(((Value.Pairs) layout.get("stops")).pairs(), ((Value.Pairs) layout.get("curve")).pairs()));
	}

	/** The most a tuner dust can carry: 32-character name, 16 stops and 16 curve points of doubles with no short form. */
	private static JournalEntry longest() {
		Random random = new Random(1);
		List<Value.Pair> stops = new ArrayList<>();
		List<Value.Pair> curve = new ArrayList<>();
		for (int i = 0; i < 16; i++) {
			stops.add(new Value.Pair((i + random.nextDouble()) / 16, i % 8, -20, 20));
			curve.add(new Value.Pair((i + random.nextDouble()) / 16, -random.nextDouble()));
		}
		return entry("W".repeat(32), new PaletteSource.Colors(SUNSET), tg("pulsing"), true, pulsing(stops, curve));
	}

	/** One tuned dust per built-in style, each with every param its Advanced page shows. */
	private static List<JournalEntry> everyStyle() {
		return List.of(
			style("pulsing", pulsing(List.of(new Value.Pair(0, 1, -2, 3), new Value.Pair(0.5, 6, 0, 0)),
				List.of(new Value.Pair(0, 0), new Value.Pair(0.25, -1)))),
			style("twinkling", Map.of("sparkles_per_tick", num(7.5), "sparkle_ticks", num(9), "shape", word("blink"), "size", word("cross"),
				"color", word("palette"), "color_shade", num(2), "peak", num(0.85), "glow", num(0))),
			style("magmatic", Map.of("source", word("still"), "speed", num(1.75), "lightest_shade", num(1), "darkest_shade", num(6))),
			style("gateway", Map.of("speed", num(2.5), "lightest_shade", num(7), "darkest_shade", num(2), "light", num(9), "smoothing", num(0))),
			style("voided", Map.ofEntries(Map.entry("brightness", num(3.25)), Map.entry("star_speed", num(2)), Map.entry("nearest_shade", num(0)),
				Map.entry("farthest_shade", num(5)), Map.entry("layer_min", num(3)), Map.entry("layer_max", num(12)), Map.entry("star_scale", num(1.5)),
				Map.entry("anchor", word("armor")), Map.entry("star_blend", word("darken")), Map.entry("blend_strength", num(0.65)),
				Map.entry("background", word("sky")))),
			style("echoing", Map.of("breathing_speed", num(1.5), "bloom_speed", num(0.85), "bloom_life", num(120), "bloom_color", word("palette"),
				"bloom_shade", num(3), "idle_pulse_ticks", num(100), "bloom_footsteps", num(0), "bloom_sounds", num(1), "bloom_attacks", num(0),
				"bloom_hurt", num(1))),
			style("slime", Map.of("period_ticks", num(120), "direction", word("up"), "band_px", num(24), "shape", word("saw"), "mix", num(0.4),
				"trim_brightness", num(0.7))));
	}

	private static JournalEntry style(String id, Map<String, Value> params) {
		return entry("Dust " + id, new PaletteSource.Colors(SUNSET), tg(id), false, params);
	}

	private static List<JournalEntry> everyKind() {
		List<Value.Pair> odd = List.of(new Value.Pair(1.0 / 3, 2), new Value.Pair(-0.0, 7, 0, -3), new Value.Pair(101.0 / 576, -23.0 / 45),
			new Value.Pair(Double.MAX_VALUE, Double.MIN_VALUE), new Value.Pair(-1e18, 0.1 + 0.2));
		ResourceLocation[] sixteen = new ResourceLocation[16];
		for (int i = 0; i < sixteen.length; i++) {
			sixteen[i] = new ResourceLocation("some_mod", "material_" + i);
		}
		return List.of(plain(), mixed(), tuned(), fade(), longest(),
			entry("Sixteen", blend(sixteen), null, false, Map.of()),
			entry("Tuned, no style", new PaletteSource.Colors(GOLD), null, false, Map.of()),
			entry("See-through", new PaletteSource.Colors(TrimPalette.of(1, 2, 3, 4, 5, 6, 7, 8)), null, true, Map.of()),
			entry("Gem, tuned \u00e9\ud83d\ude00", new PaletteSource.Colors(GOLD), tg("twinkling"), true,
				Map.of("sparkles_per_tick", num(10.666666666666666), "shape", word("blink"), "unknown_param", num(-7))),
			entry("Odd numbers", new PaletteSource.Colors(GOLD), new ResourceLocation("pack", "my_style"), false,
				Map.of("curve", new Value.Pairs(odd), "speed", num(Double.NaN), "mix", num(0.3))),
			new JournalEntry("Mortar made", blend(mc("gold")), Optional.of(tg("slime")), false,
				List.of(mc("gold_ingot"), mc("gold_ingot")), Optional.of(mc("slime_ball"))));
	}

	private static Read.Ok ok(String text) {
		Read read = ShareCode.read(text);
		assertTrue(read instanceof Read.Ok, () -> read + " for " + text);
		return (Read.Ok) read;
	}

	@Test
	void everyKindOfDustRoundTripsExactly() {
		for (JournalEntry entry : everyKind()) {
			String code = ShareCode.encode(entry, GOLD);
			assertTrue(code.matches("tgd1:[A-Za-z0-9+-]+"), code);
			Read.Ok read = ok(code);
			assertEquals(entry, read.entry(), entry.name());
			assertEquals(entry.palette() instanceof PaletteSource.Colors c ? c.palette() : GOLD, read.colors(), entry.name());
			assertEquals(code, ShareCode.encode(read.entry(), read.colors()), "not canonical: " + entry.name());
		}
	}

	@Test
	void commonCodesFitASocialComment() {
		for (var e : Map.of("plain", plain(), "mixed", mixed(), "tuned", tuned(), "fade", fade(), "longest", longest()).entrySet()) {
			String code = ShareCode.encode(e.getValue(), GOLD);
			System.out.println("share code " + e.getKey() + " (" + code.length() + " chars): " + code);
			if (!e.getKey().equals("fade") && !e.getKey().equals("longest")) {
				assertTrue(code.length() < 200, e.getKey() + " is " + code.length() + " characters");
			}
		}
	}

	/** Version 1 codes as first released. They must read as these dusts forever: never edit them to make this pass. */
	@Test
	void sampleCodesStayReadable() {
		List<String> codes = List.of(
			"tgd1:ePnnjVYmY2ADeVnB8N5G3atLtHb2Ky2vk56cL96SLJgfxBfjzMXIwAJSdoKNAQBFfw4D",
			"tgd1:ePnnjVYm4-EKLs0rTi1RAMb8vY26V5do7exXWl4nPTlfvCVZMD-IL8aZi5mBA2bZDCYGFpA2IM0BM38GEyMr2BsMADTdGhc",
			"tgd1:ePnnjVYm0-VG8un+zxv-X0z7sijyeX7gEVezPh2PaHl+I2F7RnaozxjYuRAhysgGCWdWcMgxMTCxgMKVkQUkx4Mc3IwsoFjjQQ5xBoYGVqh2BgYmVnAEAE0AANvzMNQ",
			"tgd1:ePnnjVYm0-VG8un+zxv-X0z7sijyeX7gEVezPh2PaHl+I2F7RnaozxjYuRAhysgGCWdWcMgxCTAxMDAwsjziZGBg+sUIZC2TZWBgMgIyXhkAhd6xAlnrXIBKuICMT-FAIaBSRpZt2UBV00Dqf9UBxa7xAln7JjEyMLCAYomRBWQTD3LkMbKA0gAPcvwxMDSwQh0DNIwVHJ1MHExgt4CcwQRyAgvIdjaQzRwgS7lA9vGAreIDAMskR-Y",
			"tgd1:ePnnjVYm0xV0T83VUSgB-Vnh8MoP82c03Nuoe3WJ1s5-peV10pPzxVuSBfOD-GKcuRg54R5lYGYFJ2JGVnAsCmIkfwb2hgMFvKV52XnA6IgHyibmMjDwAgD33SgQ");
		List<JournalEntry> dusts = List.of(plain(), mixed(), tuned(), fade(), everyKind().get(8));
		for (int i = 0; i < codes.size(); i++) {
			assertEquals(dusts.get(i), ok(codes.get(i)).entry(), codes.get(i));
		}
	}

	/**
	 * {@link #everyStyle} as the 1.21.1 line encodes it. Both directions: a code made there reads as the same dust here,
	 * and this version writes the very same text, so 1.21.1 reads it back the same way.
	 */
	@Test
	void everyStylesCodeIsTheSameOn1211() {
		List<String> codes = List.of(
			"tgd1:ePnnjVYmU-UBeVkB6vL+nzf8v5j2ZVHk8+zAI65mfToe0fL-RsL2jOxQBQzsXIggZWSDBDQrOOiYmJgYgIDJiIGRBRTAjCwgNTzI4c7IAoo-HuSgZ2BoYIUaA9TLCo4JJiYWkEEMzAxsjFwMPCBTATRJMbU",
			"tgd1:ePnnjVYmU-UDeVkB7oX+nzf8v5j2ZVHk8+zAI65mfToe0fL-RsL2jJxwJQwcrOBgZWSHxhc3UvpmYGBhATmXAcgApXUGplWMrOAEz8gKjnEWUMJnZAXHNy9KLmFgEBLEyEcMjNMYAWafONM",
			"tgd1:ePnnjVYmU-UFeVkB5pX+nzf8v5j2ZVHk8+zAI65mfToe0fL-RsL2jBwwFQwsvChpgoGBhw81yTAwMLFBkgUjKzhRsIJTCgPTPSYARcsngg",
			"tgd1:ePnnjVYmU-UBeVkB6qP+nzf8v5j2ZVHk8+zAI65mfToe0fL-RsL2jOxQBQysvCgpgoGBhRUcXQwMQnyoKYeBgY8TnmAYGBhYwemFgdEIAPCmJ38",
			"tgd1:ePnnjVYmU-UGeVkB4q++nzf8v5j2ZVHk8+zAI65mfToe0fL-RsL2jGwQeQZuNkiKY2QFRzEXIuUxMgPjmg811TEwNTFyIdIaA1MXKx9qKmdg4OKEJ2YGBglOeBJnYGDjRckeDEC1iOTNyAZJSlyI3MHAKMeFyDUMDCwA2s9KdA",
			"tgd1:ePnnjVYmU-UBeVkB6sf+nzf8v5j2ZVHk8+zAI65mfToe0fL-RsL2jOxQBQxcvCiZhYGBgRspGzCyQ6OQHy23AdVxITIWAwMTFyJzMTB8YORGylYMDGw8yLkTqJobKQMyMK1i5E9CzesMjHIC6PmdgeEEIwAaR01K",
			"tgd1:ePnnjVYmU-UCeVkB7Iz+nzf8v5j2ZVHk8+zAI65mfToe0fL-RsL2jKxgaQY2dmhyYWAw4IQnGUam0gJmYLphYOTgQQ5UBoYPQI2gpM7IDIwXfrSUx8DIBwA+Sisf");
		List<JournalEntry> dusts = everyStyle();
		assertEquals(dusts.size(), codes.size());
		for (int i = 0; i < codes.size(); i++) {
			assertEquals(dusts.get(i), ok(codes.get(i)).entry(), codes.get(i));
			assertEquals(codes.get(i), ShareCode.encode(dusts.get(i), GOLD), dusts.get(i).name());
		}
	}

	@Test
	void theCodeIsFoundInsideAComment() {
		String code = ShareCode.encode(mixed(), GOLD);
		for (String comment : List.of("Try this one!\n" + code + "\nIt glows.", "\"" + code + "\".", "tgd1:oops then " + code, "(" + code + ")  ")) {
			assertEquals(mixed(), ok(comment).entry());
		}
		for (String none : new String[] {null, "", "no code here", "tg1:abcd", "tgd1: spaced"}) {
			assertEquals(Read.Failure.NO_CODE, ShareCode.read(none), String.valueOf(none));
		}
		assertEquals(Read.Failure.NEWER, ShareCode.read("tgd2:abcd"));
		assertEquals(Read.Failure.BAD, ShareCode.read("tgd0:abcd"));
	}

	/** A pasted comment is Markdown: {@code _ * ~ `} and the like would eat characters of a code. */
	@Test
	void noCodeHoldsAMarkdownCharacter() {
		Random random = new Random(3);
		StringBuilder seen = new StringBuilder();
		for (int i = 0; i < 500; i++) {
			int[] colors = random.ints(TrimPalette.SIZE).map(c -> c | 0xFF000000).toArray();
			String code = ShareCode.encode(entry("Dust " + random.nextInt(), new PaletteSource.Colors(TrimPalette.of(colors)), tg("pulsing"),
				random.nextBoolean(), Map.of("mix", num(random.nextDouble()))), GOLD);
			assertTrue(code.matches("tgd1:[A-Za-z0-9+-]+"), code);
			seen.append(code);
		}
		assertTrue(seen.indexOf("+") >= 0 && seen.indexOf("-") >= 0, "both extra characters occur");
		String both = ShareCode.encode(fade(), GOLD);
		assertTrue(both.contains("+") && both.contains("-"), both);
		assertEquals(fade(), ok("**look** at _this_: " + both + " - nice + glowing").entry());
	}

	@Test
	void damagedRandomHugeAndBombInputIsRefused() {
		String code = ShareCode.encode(fade(), GOLD);
		for (int length = ShareCode.PREFIX.length() + 1; length < code.length(); length++) {
			assertEquals(Read.Failure.BAD, ShareCode.read(code.substring(0, length)), "truncated to " + length);
		}
		assertEquals(Read.Failure.BAD, ShareCode.read(code + "AAAA"), "trailing bytes");
		Random random = new Random(7);
		byte[] body = Base64.getUrlDecoder().decode(code.substring(ShareCode.PREFIX.length()).replace('+', '_'));
		for (int i = 0; i < 3000; i++) {
			byte[] noise = new byte[1 + random.nextInt(200)];
			random.nextBytes(noise);
			assertEquals(Read.Failure.BAD, ShareCode.read(code(noise)), "random bytes");
			// a well-formed stream around random payload bytes reaches the parser
			assertTrue(ShareCode.read(code(ShareCode.deflate(noise))) instanceof Read.Failure, "random payload");
			byte[] flipped = body.clone();
			flipped[random.nextInt(flipped.length)] ^= (byte) (1 << random.nextInt(8));
			Read read = ShareCode.read(code(flipped)); // the zlib checksum catches it (or the flip changed nothing)
			assertTrue(read == Read.Failure.BAD || ((Read.Ok) read).entry().equals(fade()), "bit flip gave another dust");
		}
		assertEquals(Read.Failure.BAD, ShareCode.read(ShareCode.PREFIX + "A".repeat(1_000_000)), "huge");
		byte[] bomb = ShareCode.deflate(new byte[10_000_000]);
		assertTrue(code(bomb).length() < ShareCode.MAX_TEXT, "the bomb must get as far as inflating");
		assertEquals(Read.Failure.BAD, ShareCode.read(code(bomb)), "zip bomb");
		assertEquals(Read.Failure.NO_CODE, ShareCode.read("x".repeat(ShareCode.MAX_TEXT) + code), "beyond the searched length");
	}

	private static String code(byte[] compressed) {
		return ShareCode.PREFIX + ShareCode.text(compressed);
	}

	private static final Map<String, StyleParamSpec> SPECS = Map.of("period_ticks", StyleParamSpec.number(StyleParamSpec.Type.INT, 4, 2400, 40));

	private static ShareCode.Adapted adapt(JournalEntry entry, List<ResourceLocation> missing) {
		return ShareCode.adapt(new Read.Ok(entry, SUNSET), id -> !missing.contains(id),
			id -> missing.contains(id) ? Optional.empty() : Optional.of(SPECS), id -> !missing.contains(id));
	}

	@Test
	void unknownMaterialsAndStylesFallBack() {
		JournalEntry dust = entry("D", blend(mc("gold"), tg("gone")), tg("pulsing"), true, Map.of("period_ticks", num(99999), "bogus", num(1)));
		ShareCode.Adapted known = adapt(dust, List.of());
		assertEquals(entry("D", dust.palette(), tg("pulsing"), true, Map.of("period_ticks", num(2400))), known.entry(), "params are clamped");
		assertTrue(!known.unknownMaterial() && !known.unknownStyle());

		ShareCode.Adapted noMaterial = adapt(dust, List.of(tg("gone")));
		assertEquals(new PaletteSource.Colors(SUNSET), noMaterial.entry().palette());
		assertTrue(noMaterial.unknownMaterial() && !noMaterial.unknownStyle());

		ShareCode.Adapted noStyle = adapt(dust, List.of(tg("pulsing")));
		assertEquals(entry("D", dust.palette(), null, true, Map.of()), noStyle.entry(), "no style, no params, glow kept");
		assertTrue(!noStyle.unknownMaterial() && noStyle.unknownStyle());

		JournalEntry made = everyKind().get(everyKind().size() - 1);
		assertEquals(made, adapt(made, List.of()).entry());
		ShareCode.Adapted noItem = adapt(made, List.of(mc("slime_ball")));
		assertTrue(noItem.entry().parts().isEmpty() && noItem.entry().additive().isEmpty(), "a recipe with a missing item is dropped");
	}
}
