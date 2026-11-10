package io.github.mackle449.trimsgalore.client.render.design;

import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.PieceRegions;

/**
 * Procedural shading for drawn designs (pure: no Minecraft client classes). Turns one {@link Cells} layer into a
 * 64x32 ARGB grayscale base texture in the vanilla trim grayscale key, so palettes, dust and every style apply
 * to a design exactly as to a vanilla pattern texture.
 *
 * <p><b>Grayscale key</b> (vanilla {@code palettes/trim_base}, an 8x1 palette): shade 0..7 = gray 224, 192, ..., 0
 * (shade 0 is the lightest, {@code 224 - 32 * shade}). Internally this class works in <i>brightness</i> 0..7
 * (7 = lightest = shade 0), so "brighter" reads naturally; {@link #gray} and {@link #shadeOf} convert.
 *
 * <p><b>Algorithm</b> (per UV face, see below): a bevel/emboss.
 * <ol>
 * <li>Edge distance {@code d}: Manhattan distance to the nearest empty cell (1 = touching one). A neighbor outside
 *     the face counts as empty, so shading never crosses an unwrap seam: two faces side by side on the sheet shade
 *     as if separate.
 * <li>Base brightness from {@code d}: {@link #DISTANCE_BRIGHTNESS} (edges dark, interior bright, saturating at
 *     {@code d = 3}).
 * <li>Light from the top-left: each of the up and left neighbors that is empty adds {@link #LIGHT_STEP}; each empty
 *     down or right neighbor subtracts it (so a corner moves by up to two shades).
 * <li>Clamp to 0..7. A cell pinned to a shade ({@link Cells#pinned}) uses that shade exactly, and counts as filled
 *     for its neighbors.
 * </ol>
 * Faces are {@link PieceRegions#all()} rectangles of the layer (cells outside every piece region stay transparent).
 * Empty cells are alpha 0 (ARGB 0). All tuning constants live here, as constants, not player settings.
 */
public final class DesignShader {
	/** Base brightness by edge distance 1, 2, 3+ (saturates at the last entry; ~3 px as the spec asks). */
	public static final int[] DISTANCE_BRIGHTNESS = {2, 4, 5};
	/** Brightness change per empty neighbor on a lit (up, left: +) or shadowed (down, right: -) side. */
	public static final int LIGHT_STEP = 1;
	public static final int SHADES = 8;
	/** Gray of shade 0 and the step between shades (vanilla trim_base: 224, 192, ..., 0). */
	private static final int GRAY_TOP = 224;
	private static final int GRAY_STEP = 32;

	private DesignShader() {
	}

	/** The key gray of palette shade 0..7. */
	public static int gray(int shade) {
		return GRAY_TOP - GRAY_STEP * shade;
	}

	/** The palette shade 0..7 whose key gray is {@code gray}, or -1 if it is not one of the 8 keys. */
	public static int shadeOf(int gray) {
		int diff = GRAY_TOP - gray;
		return diff >= 0 && diff % GRAY_STEP == 0 && diff / GRAY_STEP < SHADES ? diff / GRAY_STEP : -1;
	}

	/** Opaque ARGB of palette shade 0..7 in the key grayscale. */
	public static int argb(int shade) {
		int g = gray(shade);
		return 0xFF000000 | (g << 16) | (g << 8) | g;
	}

	/**
	 * The shaded 64x32 base texture (row-major ARGB, {@link Cells#COUNT} entries) of one design layer (1 or 2);
	 * alpha 0 where the cell is empty or outside every piece region.
	 */
	public static int[] shade(Cells cells, int layer) {
		int[] out = new int[Cells.COUNT];
		for (PieceRegions.Region face : PieceRegions.all()) {
			if (face.layer() == layer) {
				shadeFace(cells, face, out);
			}
		}
		return out;
	}

	private static void shadeFace(Cells cells, PieceRegions.Region face, int[] out) {
		for (int y = face.y(); y < face.y() + face.h(); y++) {
			for (int x = face.x(); x < face.x() + face.w(); x++) {
				int v = cells.get(x, y);
				if (v == Cells.EMPTY) {
					continue;
				}
				int shade;
				if (v >= 2 && v <= Cells.MAX_VALUE) {
					shade = v - 2;
				} else {
					shade = SHADES - 1 - brightness(cells, face, x, y);
				}
				out[y * Cells.WIDTH + x] = argb(shade);
			}
		}
	}

	private static int brightness(Cells cells, PieceRegions.Region face, int x, int y) {
		int d = 1;
		int max = DISTANCE_BRIGHTNESS.length;
		while (d < max && !emptyWithin(cells, face, x, y, d)) {
			d++;
		}
		int b = DISTANCE_BRIGHTNESS[d - 1];
		if (isEmpty(cells, face, x, y - 1)) {
			b += LIGHT_STEP;
		}
		if (isEmpty(cells, face, x - 1, y)) {
			b += LIGHT_STEP;
		}
		if (isEmpty(cells, face, x, y + 1)) {
			b -= LIGHT_STEP;
		}
		if (isEmpty(cells, face, x + 1, y)) {
			b -= LIGHT_STEP;
		}
		return Math.clamp(b, 0, SHADES - 1);
	}

	/** True if an empty cell (or the face's outside) lies within Manhattan distance {@code r}. */
	private static boolean emptyWithin(Cells cells, PieceRegions.Region face, int x, int y, int r) {
		for (int dy = -r; dy <= r; dy++) {
			int rem = r - Math.abs(dy);
			for (int dx = -rem; dx <= rem; dx++) {
				if (isEmpty(cells, face, x + dx, y + dy)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean isEmpty(Cells cells, PieceRegions.Region face, int x, int y) {
		return x < face.x() || y < face.y() || x >= face.x() + face.w() || y >= face.y() + face.h()
			|| cells.get(x, y) == Cells.EMPTY;
	}
}
