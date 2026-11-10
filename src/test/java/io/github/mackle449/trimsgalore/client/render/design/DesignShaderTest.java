package io.github.mackle449.trimsgalore.client.render.design;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.trim.Cells;
import org.junit.jupiter.api.Test;

class DesignShaderTest {
	private static Cells fill(Cells cells, int x, int y, int w, int h, int value) {
		for (int cy = y; cy < y + h; cy++) {
			for (int cx = x; cx < x + w; cx++) {
				cells = cells.with(cx, cy, value);
			}
		}
		return cells;
	}

	private static int gray(int[] px, int x, int y) {
		return px[y * Cells.WIDTH + x] & 0xFF;
	}

	private static int alpha(int[] px, int x, int y) {
		return px[y * Cells.WIDTH + x] >>> 24;
	}

	@Test
	void emptyCellsStayTransparent() {
		int[] px = DesignShader.shade(fill(Cells.empty(), 8, 8, 8, 8, Cells.DRAWN), 1);
		assertEquals(0, px[0]);
		assertEquals(0, alpha(px, 20, 3)); // empty cell inside a region
		assertEquals(0xFF, alpha(px, 10, 10));
		int[] none = DesignShader.shade(Cells.empty(), 1);
		for (int p : none) {
			assertEquals(0, p);
		}
	}

	@Test
	void pinnedCellsReadBackTheirShade() {
		Cells cells = fill(Cells.empty(), 8, 8, 8, 8, Cells.DRAWN);
		for (int shade = 0; shade < 8; shade++) {
			cells = cells.with(8 + shade, 12, Cells.pinned(shade));
		}
		int[] px = DesignShader.shade(cells, 1);
		for (int shade = 0; shade < 8; shade++) {
			assertEquals(DesignShader.argb(shade), px[12 * Cells.WIDTH + 8 + shade]);
			assertEquals(224 - 32 * shade, gray(px, 8 + shade, 12));
		}
	}

	private static int shade(int[] px, int x, int y) {
		return DesignShader.shadeOf(gray(px, x, y));
	}

	@Test
	void openAboveLighterThanOpenBelow() {
		// Head front face (8,8) 8x8 fully drawn: the top row is lit, the bottom row shadowed.
		int[] px = DesignShader.shade(fill(Cells.empty(), 8, 8, 8, 8, Cells.DRAWN), 1);
		int top = 0;
		int bottom = 0;
		for (int x = 9; x < 15; x++) {
			top += shade(px, x, 8);
			bottom += shade(px, x, 15);
		}
		assertTrue(top < bottom, "top " + top + " vs bottom " + bottom);
	}

	@Test
	void junctionDarkerThanTips() {
		// A plus on the chest front: centre (23,25), arms of 3.
		Cells cells = fill(fill(Cells.empty(), 20, 25, 7, 1, Cells.DRAWN), 23, 22, 1, 7, Cells.DRAWN);
		int[] px = DesignShader.shade(cells, 1);
		assertTrue(shade(px, 23, 25) > shade(px, 20, 25) && shade(px, 23, 25) > shade(px, 23, 22));
	}

	@Test
	void ringAroundTheBodyHasNoSeams() {
		// One row all the way around the body box's side ring (x 16..39 at y 26): no ends anywhere, so every cell
		// shades alike; per-face shading would darken or lighten the seams.
		int[] px = DesignShader.shade(fill(Cells.empty(), 16, 26, 24, 1, Cells.DRAWN), 1);
		int first = shade(px, 16, 26);
		for (int x = 16; x < 40; x++) {
			assertEquals(first, shade(px, x, 26), "x " + x);
		}
	}

	@Test
	void strokeOverAnEdgeShadesAsOneStroke() {
		// A row on the chest's right face (16..19) continuing onto the front (20..27): the cells next to the seam
		// shade like the stroke's middle, not like stroke ends.
		int[] px = DesignShader.shade(fill(Cells.empty(), 16, 24, 12, 1, Cells.DRAWN), 1);
		assertEquals(shade(px, 21, 24), shade(px, 20, 24));
		assertEquals(shade(px, 21, 24), shade(px, 19, 24));
	}

	@Test
	void disjointRegionsDoNotAffectEachOther() {
		// A stroke on the chest front, alone vs. with a blob elsewhere on the front and one on another chest face.
		Cells stroke = fill(Cells.empty(), 20, 24, 6, 1, Cells.DRAWN);
		Cells both = fill(fill(stroke, 21, 30, 4, 2, Cells.DRAWN), 32, 28, 4, 3, Cells.DRAWN);
		int[] alone = DesignShader.shade(stroke, 1);
		int[] withOthers = DesignShader.shade(both, 1);
		for (int x = 20; x < 26; x++) {
			assertEquals(alone[24 * Cells.WIDTH + x], withOthers[24 * Cells.WIDTH + x], "x " + x);
		}
	}

	@Test
	void shadeMixFollowsVanilla() {
		// A busy chest drawing (mostly straight lines): shades stay mostly light, like vanilla; the fixed thresholds
		// give no per-piece mean, so only the broad range is asserted.
		Cells cells = Cells.empty();
		for (int y = 20; y < 32; y += 2) {
			cells = fill(cells, 16, y, 40, 1, Cells.DRAWN);
		}
		cells = fill(cells, 22, 20, 1, 12, Cells.DRAWN);
		int[] px = DesignShader.shade(cells, 1);
		int sum = 0;
		int count = 0;
		for (int p : px) {
			if (p != 0) {
				sum += DesignShader.shadeOf(p & 0xFF);
				count++;
			}
		}
		double mean = (double) sum / count;
		assertTrue(mean > 0.8 && mean < 2.8, "mean shade " + mean);
	}

	@Test
	void outputsOnlyTheEightKeyGrays() {
		Cells cells = Cells.empty();
		cells = fill(cells, 8, 8, 8, 8, Cells.DRAWN);
		cells = fill(cells, 0, 20, 4, 4, Cells.DRAWN);
		cells = cells.with(10, 10, Cells.pinned(3)).with(9, 9, Cells.pinned(7));
		for (int layer = 1; layer <= 2; layer++) {
			for (int p : DesignShader.shade(cells, layer)) {
				if (p == 0) {
					continue;
				}
				assertEquals(0xFF, p >>> 24);
				int g = p & 0xFF;
				assertEquals(g, (p >> 8) & 0xFF);
				assertEquals(g, (p >> 16) & 0xFF);
				assertTrue(DesignShader.shadeOf(g) >= 0, "gray " + g);
			}
		}
	}

	@Test
	void layersAreIndependentAndCellsOutsideRegionsIgnored() {
		Cells cells = fill(Cells.empty(), 8, 8, 8, 8, Cells.DRAWN).with(60, 2, Cells.DRAWN); // (60,2) is in no region
		int[] l1 = DesignShader.shade(cells, 1);
		assertEquals(0, alpha(l1, 60, 2));
		// Leggings layer shares the body/legs regions but not the head, so the head cells give nothing on layer 2.
		for (int p : DesignShader.shade(cells, 2)) {
			assertEquals(0, p);
		}
	}
}
