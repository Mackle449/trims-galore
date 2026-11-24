package io.github.mackle449.trimsgalore.client.render.design;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.trim.Cells;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import javax.imageio.ImageIO;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import org.junit.jupiter.api.Test;

class ArmorCoverageTest {
	/** Reads the real equipment textures from the client jar on the classpath. */
	private static Optional<int[]> read(Identifier id) {
		try (InputStream in = ArmorCoverageTest.class.getResourceAsStream("/assets/minecraft/" + id.getPath())) {
			if (in == null) {
				return Optional.empty();
			}
			var img = ImageIO.read(in);
			if (img.getWidth() != 64 || img.getHeight() != 32) {
				return Optional.empty();
			}
			int[] a = new int[Cells.COUNT];
			for (int i = 0; i < a.length; i++) {
				a[i] = img.getRGB(i % 64, i / 64) >>> 24;
			}
			return Optional.of(a);
		} catch (IOException e) {
			return Optional.empty();
		}
	}

	private final ArmorCoverage coverage = new ArmorCoverage(ArmorCoverageTest::read);

	private static int cell(int x, int y) {
		return y * 64 + x;
	}

	@Test
	void ironCoversTheHelmetFrontButNotUnusedSheet() {
		assertTrue(coverage.covers("iron", 1, cell(12, 12)), "helmet front");
		assertFalse(coverage.covers("iron", 1, cell(60, 28)), "unused corner");
		assertTrue(coverage.covers("iron", 2, cell(20, 28)), "leggings"); assertFalse(coverage.covers("iron", 2, cell(12, 12)), "leggings sheet has no head");
	}

	@Test
	void turtleIsHelmetOnly() {
		assertTrue(coverage.covers("turtle", 1, cell(10, 10)));
		assertFalse(coverage.covers("turtle", 1, cell(12, 12)), "scute gap");
		assertFalse(coverage.covers("turtle", 1, cell(20, 20)), "chest cell");
		assertFalse(coverage.covers("turtle", 2, cell(10, 10)), "leggings layer");
		assertFalse(ArmorCoverage.armorOk("turtle", EquipmentSlot.CHEST));
		assertTrue(ArmorCoverage.armorOk("turtle", EquipmentSlot.HEAD));
		assertTrue(ArmorCoverage.armorOk("iron", EquipmentSlot.FEET));
	}

	@Test
	void unreadableArmorClipsNothingAndClipZeroesUncovered() {
		ArmorCoverage none = new ArmorCoverage(id -> Optional.empty());
		assertTrue(none.covers("mystery", 1, cell(60, 28)));
		int[] px = new int[Cells.COUNT];
		java.util.Arrays.fill(px, 0xFFFFFFFF);
		int[] clipped = coverage.clip(px, "turtle", 1);
		assertEquals(0xFFFFFFFF, clipped[cell(10, 10)]);
		assertEquals(0, clipped[cell(20, 20)]);
		assertEquals(0xFFFFFFFF, px[cell(20, 20)], "input untouched");
	}

	@Test
	void armorNames() {
		assertEquals("turtle", ArmorCoverage.armorOf(Identifier.withDefaultNamespace("turtle_scute")));
		assertEquals("iron", ArmorCoverage.armorOf(Identifier.withDefaultNamespace("iron")));
		assertEquals("", ArmorCoverage.armorOf(Identifier.fromNamespaceAndPath("mod", "iron")));
	}

	@Test
	void hdTexturesDownsampleToTheCellGrid() {
		int[] hd = new int[128 * 64];
		hd[3 * 128 + 5] = 255; // one opaque pixel in the 2x2 block of cell (2, 1)
		int[] cells = ArmorCoverage.downsample(128, 64, hd).orElseThrow();
		assertEquals(255, cells[cell(2, 1)]);
		assertEquals(0, cells[cell(3, 1)]);
		assertTrue(ArmorCoverage.downsample(100, 50, new int[5000]).isEmpty());
		ArmorCoverage hdCoverage = new ArmorCoverage(id -> ArmorCoverage.downsample(128, 64, hd));
		assertTrue(hdCoverage.covers("iron", 1, cell(2, 1)));
		assertFalse(hdCoverage.covers("iron", 1, cell(3, 1)));
	}

	@Test
	void nothingIsBlockedWhenNoTextureCanBeRead() {
		ArmorCoverage none = new ArmorCoverage(id -> Optional.empty());
		for (int layer = 1; layer <= 2; layer++) {
			for (int i = 0; i < Cells.COUNT; i++) {
				assertTrue(none.coveredByAny(layer, i));
			}
		}
	}

	@Test
	void realTexturesBlockTheUnusedSheet() {
		assertFalse(coverage.coveredByAny(1, cell(60, 28)));
		assertTrue(coverage.coveredByAny(1, cell(12, 12)));
	}
}
