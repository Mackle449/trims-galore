package io.github.mackle449.trimsgalore.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.trim.Oklab;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DustPricingTest {
	private static PigmentTable vanilla;
	private static Holder<TrimStyle> style;

	@BeforeAll
	static void load() throws IOException {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		List<Pigment> pigments = new ArrayList<>();
		for (String material : PigmentGeneratorTest.MATERIALS) {
			try (InputStream in = DustPricingTest.class.getResourceAsStream(PigmentGeneratorTest.RESOURCE_DIR + material + ".json")) {
				pigments.add(Pigment.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(new InputStreamReader(in))).getOrThrow());
			}
		}
		vanilla = PigmentTable.of(pigments);
		style = Holder.direct(new TrimStyle(Ingredient.of(Items.SLIME_BALL), new StyleEffect.Slime(), Component.literal("Slime")));
	}

	private static Identifier id(String path) {
		return Identifier.withDefaultNamespace(path);
	}

	private static DustDesign design(List<Integer> shades) {
		return new DustDesign(shades, Optional.empty(), false);
	}

	/** Eight copies of one shade. */
	private static List<Integer> flat(int argb) {
		return Collections.nCopies(8, argb);
	}

	private static List<Integer> palette(String material) throws IOException {
		return Arrays.stream(PigmentGeneratorTest.vanillaPalette(material)).boxed().toList();
	}

	private static DustBill price(DustDesign design, int count) {
		return DustPricing.price(design, count, vanilla, DustTuning.DEFAULT);
	}

	private static Pigment pigment(String material, int argb) {
		double[] lab = Oklab.fromArgb(argb);
		return new Pigment(Identifier.parse(material), Collections.nCopies(8, new Pigment.Lab(lab[0], lab[1], lab[2])));
	}

	// ---- reachable colors ---------------------------------------------------------------------------------

	@Test
	void aPureVanillaPaletteCostsOnlyThatMaterial() throws IOException {
		List<Integer> gold = palette("gold");
		DustBill bill = price(design(gold), 1);
		assertEquals(Map.of(id("gold"), 8), bill.materials());
		assertEquals(gold, bill.approximated());
		assertEquals(0, bill.additive());
		assertEquals(0, bill.glowInk());
		assertEquals(1, bill.essence());
	}

	@Test
	void everyVanillaPaletteCostsOnlyItself() throws IOException {
		for (String material : PigmentGeneratorTest.MATERIALS) {
			DustBill bill = price(design(palette(material)), 1);
			assertEquals(Map.of(id(material), 8), bill.materials(), material);
			assertEquals(palette(material), bill.approximated(), material);
		}
	}

	@Test
	void aColorBetweenTwoOfOneMaterialsShadesStaysThatMaterial() throws IOException {
		List<Integer> gold = palette("gold");
		double[] a = Oklab.fromArgb(gold.get(3));
		double[] b = Oklab.fromArgb(gold.get(5));
		int between = Oklab.toArgb(0.6, (a[1] + b[1]) / 2, (a[2] + b[2]) / 2);
		DustBill bill = price(design(flat(between)), 1);
		assertEquals(Map.of(id("gold"), 8), bill.materials());
	}

	@Test
	void aMixOfTwoMaterialsSplitsTheWeightAndRoundsUpPerMaterial() {
		int red = 0xFFC02020;
		int blue = 0xFF2040C0;
		PigmentTable two = PigmentTable.of(List.of(pigment("t:red", red), pigment("t:blue", blue)));
		double[] r = Oklab.fromArgb(red);
		double[] b = Oklab.fromArgb(blue);
		// a color 30% of the way from red to blue in chroma, at any lightness
		int target = Oklab.toArgb(0.6, r[1] + 0.3 * (b[1] - r[1]), r[2] + 0.3 * (b[2] - r[2]));
		double[] t = Oklab.fromArgb(target);
		double wBlue = ((t[1] - r[1]) * (b[1] - r[1]) + (t[2] - r[2]) * (b[2] - r[2]))
			/ (Math.pow(b[1] - r[1], 2) + Math.pow(b[2] - r[2], 2));
		DustBill bill = DustPricing.price(design(flat(target)), 1, two, DustTuning.DEFAULT);
		assertEquals((int) Math.ceil(8 * wBlue - 1e-3), bill.materials().get(Identifier.parse("t:blue")));
		assertEquals((int) Math.ceil(8 * (1 - wBlue) - 1e-3), bill.materials().get(Identifier.parse("t:red")));
		assertEquals(flat(target), bill.approximated(), "reachable: kept as designed");
	}

	@Test
	void aThreeWayMixIsPricedFromThreeMaterials() {
		PigmentTable three = PigmentTable.of(List.of(pigment("t:red", 0xFFD02020), pigment("t:green", 0xFF20A030), pigment("t:blue", 0xFF2030D0)));
		double[] r = Oklab.fromArgb(0xFFD02020);
		double[] g = Oklab.fromArgb(0xFF20A030);
		double[] b = Oklab.fromArgb(0xFF2030D0);
		int center = Oklab.toArgb(0.6, (r[1] + g[1] + b[1]) / 3, (r[2] + g[2] + b[2]) / 3);
		DustBill bill = DustPricing.price(design(flat(center)), 1, three, DustTuning.DEFAULT);
		assertEquals(3, bill.materials().size());
		// a third of 8 shades is 2.67 items each (give or take the rounding of the center), rounded up
		for (int items : bill.materials().values()) {
			assertEquals(3, items);
		}
		assertEquals(flat(center), bill.approximated());
	}

	// ---- unreachable colors -------------------------------------------------------------------------------

	@Test
	void aNeonColorIsApproximatedByItsNearestReachableColor() {
		int neon = 0xFF00FF40;
		DustBill bill = price(design(flat(neon)), 1);
		int approx = bill.approximated().get(0);
		assertNotEquals(neon, approx);
		assertEquals(flat(approx), bill.approximated(), "same shade, same answer");

		double[] want = Oklab.fromArgb(neon);
		double[] got = Oklab.fromArgb(approx);
		assertEquals(want[0], got[0], 0.02, "keeps its lightness");
		double distance = Math.hypot(got[1] - want[1], got[2] - want[2]);
		assertTrue(distance > 0.01, "moved");
		// no pigment color is nearer in chroma (the approximation is the nearest reachable point)
		for (Pigment pigment : vanilla.pigments().values()) {
			for (Pigment.Lab lab : pigment.shades()) {
				assertTrue(distance <= Math.hypot(lab.a() - want[1], lab.b() - want[2]) + 0.01);
			}
		}
		// and it is reachable: pricing the approximation keeps it, at the same price
		DustBill again = price(design(flat(approx)), 1);
		assertEquals(flat(approx), again.approximated());
		assertEquals(bill.materials(), again.materials());
	}

	@Test
	void oneColorPerShadeModeSnapsToTheNearestPigmentColor() throws IOException {
		DustTuning one = new DustTuning(1, 1, 8, 1, DustTuning.DEFAULT.glowItem(), 1, DustTuning.DEFAULT.essenceItem(), 1);
		List<Integer> gold = palette("gold");
		double[] a = Oklab.fromArgb(gold.get(3));
		double[] b = Oklab.fromArgb(gold.get(5));
		int between = Oklab.toArgb(0.6, (a[1] + b[1]) / 2, (a[2] + b[2]) / 2);
		DustBill bill = DustPricing.price(design(flat(between)), 1, vanilla, one);
		assertEquals(Map.of(id("gold"), 8), bill.materials());
		assertNotEquals(between, bill.approximated().get(0), "no mixing: crafted as the nearest single pigment color");
	}

	@Test
	void pricingIsDeterministic() {
		DustDesign d = design(Arrays.asList(0xFF00FF40, 0xFFFF00FF, 0xFF112233, 0xFFFFFFFF, 0xFF000000, 0xFF808080, 0xFFFF8000, 0xFF0080FF));
		assertEquals(price(d, 3), price(d, 3));
	}

	// ---- count, style, glow, essence ---------------------------------------------------------------------

	@Test
	void theBillIsLinearInTheCount() {
		DustDesign d = new DustDesign(Arrays.asList(0xFF00FF40, 0xFFFF00FF, 0xFF112233, 0xFFFFFFFF, 0xFF000000, 0xFF808080, 0xFFFF8000, 0xFF0080FF),
			Optional.of(style), true);
		DustBill one = price(d, 1);
		for (int count = 1; count <= 8; count++) {
			DustBill bill = price(d, count);
			final int n = count;
			assertEquals(one.materials().keySet(), bill.materials().keySet());
			one.materials().forEach((m, items) -> assertEquals(items * n, bill.materials().get(m), m + " x" + n));
			assertEquals(one.additive() * n, bill.additive());
			assertEquals(one.glowInk() * n, bill.glowInk());
			assertEquals(one.essence() * n, bill.essence());
			assertEquals(one.approximated(), bill.approximated());
		}
		assertThrows(IllegalArgumentException.class, () -> price(d, 0));
		assertThrows(IllegalArgumentException.class, () -> price(d, 9));
	}

	@Test
	void aStyleAddsItsAdditiveGlowAddsAnInkSacAndEveryCraftNeedsEssence() throws IOException {
		List<Integer> gold = palette("gold");
		DustBill plain = price(new DustDesign(gold, Optional.empty(), false), 2);
		DustBill styled = price(new DustDesign(gold, Optional.of(style), false), 2);
		DustBill glowing = price(new DustDesign(gold, Optional.empty(), true), 2);
		DustBill both = price(new DustDesign(gold, Optional.of(style), true), 2);
		assertEquals(0, plain.additive());
		assertEquals(2, styled.additive());
		assertEquals(0, styled.glowInk());
		assertEquals(0, glowing.additive());
		assertEquals(2, glowing.glowInk());
		assertEquals(2, both.additive());
		assertEquals(2, both.glowInk());
		for (DustBill bill : List.of(plain, styled, glowing, both)) {
			assertEquals(2, bill.essence());
			assertEquals(Map.of(id("gold"), 16), bill.materials());
		}
	}

	@Test
	void everyNumberComesFromTheTuning() throws IOException {
		DustTuning tuned = new DustTuning(2, 3, 4, 3, id("ink_sac"), 5, Identifier.parse("t:essence"), 7);
		DustDesign d = new DustDesign(palette("gold"), Optional.of(style), true);
		DustBill bill = DustPricing.price(d, 4, vanilla, tuned);
		assertEquals(Map.of(id("gold"), 8 * 2 * 4), bill.materials());
		assertEquals(3 * 4, bill.additive());
		assertEquals(5 * 4, bill.glowInk());
		assertEquals(7 * 4, bill.essence());
		assertThrows(IllegalArgumentException.class, () -> DustPricing.price(d, 5, vanilla, tuned));
	}

	// ---- validation --------------------------------------------------------------------------------------

	@Test
	void shadesMustBeOpaqueAndEight() {
		assertThrows(IllegalArgumentException.class, () -> design(flat(0x80FF0000)));
		assertThrows(IllegalArgumentException.class, () -> design(flat(0x00FF0000)));
		assertThrows(IllegalArgumentException.class, () -> design(List.of(0xFFFF0000)));
	}

	@Test
	void anEmptyPigmentTableCannotPrice() {
		assertThrows(IllegalStateException.class, () -> DustPricing.price(design(flat(0xFF123456)), 1, PigmentTable.EMPTY, DustTuning.DEFAULT));
	}
}
