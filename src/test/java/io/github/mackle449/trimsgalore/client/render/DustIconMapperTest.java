package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import io.github.mackle449.trimsgalore.trim.TrimPalette;
import org.junit.jupiter.api.Test;

class DustIconMapperTest {
	private static final TrimPalette PALETTE = TrimPalette.of(new int[] {
		0xFF100000, 0xFF200000, 0xFF300000, 0xFF400000, 0xFF500000, 0xFF600000, 0xFF700000, 0xFF800000});

	private static int gray(int v) {
		return 0xFF000000 | v << 16 | v << 8 | v;
	}

	@Test
	void exactKeyGraysMapToIndicesZeroToSeven() {
		for (int i = 0; i < 8; i++) {
			assertEquals(i, DustIconMapper.indexForPixel(gray(DustIconMapper.KEY_GRAYS[i])), "gray " + DustIconMapper.KEY_GRAYS[i]);
		}
		int[] out = DustIconMapper.remap(new int[] {gray(235), gray(205), gray(175), gray(145), gray(115), gray(90), gray(65), gray(45)}, PALETTE);
		for (int i = 0; i < 8; i++) {
			assertEquals(PALETTE.color(i), out[i]);
		}
	}

	@Test
	void offGrayMapsToNearest() {
		assertEquals(0, DustIconMapper.indexForGray(255));
		assertEquals(0, DustIconMapper.indexForGray(221)); // 14 from 235, 16 from 205
		assertEquals(1, DustIconMapper.indexForGray(219)); // 16 from 235, 14 from 205
		assertEquals(3, DustIconMapper.indexForGray(140));
		assertEquals(5, DustIconMapper.indexForGray(100)); // 10 from 90, 15 from 115
		assertEquals(7, DustIconMapper.indexForGray(0));
	}

	@Test
	void tiesGoToTheBrighterIndex() {
		assertEquals(0, DustIconMapper.indexForGray(220)); // 15 from 235 and from 205
	}

	@Test
	void transparencyIsUntouched() {
		int clear = 0x00ABCDEF;
		int[] out = DustIconMapper.remap(new int[] {clear, gray(235), 0}, PALETTE);
		assertEquals(clear, out[0], "alpha 0 pixel unchanged, RGB included");
		assertEquals(PALETTE.color(0), out[1]);
		assertEquals(0, out[2]);
	}

	@Test
	void partialAlphaIsScaledByPaletteAlpha() {
		int[] colors = new int[8];
		java.util.Arrays.fill(colors, 0x80FF0000);
		int[] out = DustIconMapper.remap(new int[] {0x80EBEBEB, 0xFFEBEBEB}, TrimPalette.of(colors));
		assertEquals(0x40FF0000, out[0]);
		assertEquals(0x80FF0000, out[1]);
	}

	@Test
	void differentPalettesGiveDifferentImagesWithTheSameShape() {
		int[] pixels = {0, gray(235), gray(115), gray(45), 0};
		TrimPalette other = TrimPalette.of(new int[] {0xFF00FF00, 0xFF00EE00, 0xFF00DD00, 0xFF00CC00, 0xFF00BB00, 0xFF00AA00, 0xFF009900, 0xFF008800});
		int[] a = DustIconMapper.remap(pixels, PALETTE);
		int[] b = DustIconMapper.remap(pixels, other);
		assertNotEquals(a[1], b[1]);
		for (int i = 0; i < pixels.length; i++) {
			assertEquals(pixels[i] >>> 24, a[i] >>> 24);
			assertEquals(a[i] >>> 24, b[i] >>> 24);
		}
	}
}
