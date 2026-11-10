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
	void rectangleHasDarkEdgesAndTopLeftLight() {
		// Head front face: (8,8) 8x8; the whole face drawn.
		int[] px = DesignShader.shade(fill(Cells.empty(), 8, 8, 8, 8, Cells.DRAWN), 1);
		int interior = gray(px, 11, 11);
		int topEdge = gray(px, 11, 8);
		int leftEdge = gray(px, 8, 11);
		int bottomEdge = gray(px, 11, 15);
		int rightEdge = gray(px, 15, 11);
		assertTrue(topEdge < interior && bottomEdge < interior && leftEdge < interior && rightEdge < interior);
		assertTrue(topEdge > bottomEdge, "top edge lit, bottom shadowed");
		assertTrue(leftEdge > rightEdge, "left edge lit, right shadowed");
		assertTrue(gray(px, 8, 8) > gray(px, 15, 15), "top-left corner brighter than bottom-right");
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

	@Test
	void facesShadeIndependentlyAcrossASeam() {
		// Head top (8,0 8x8) and bottom (16,0 8x8) touch at x=15|16 on the sheet.
		Cells top = fill(Cells.empty(), 8, 0, 8, 8, Cells.DRAWN);
		Cells both = fill(top, 16, 0, 8, 8, Cells.DRAWN);
		int[] alone = DesignShader.shade(top, 1);
		int[] together = DesignShader.shade(both, 1);
		for (int y = 0; y < 8; y++) {
			for (int x = 8; x < 16; x++) {
				assertEquals(alone[y * Cells.WIDTH + x], together[y * Cells.WIDTH + x], "top face unchanged by its neighbor at " + x + "," + y);
			}
		}
		// The seam pixels read as edges (a neighbor on the other face counts as empty), mirror-symmetric in distance.
		assertTrue(gray(together, 15, 4) < gray(together, 12, 4));
		assertTrue(gray(together, 16, 4) < gray(together, 19, 4));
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
