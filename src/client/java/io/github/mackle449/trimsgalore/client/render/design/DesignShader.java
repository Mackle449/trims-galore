package io.github.mackle449.trimsgalore.client.render.design;

import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.PieceSurface;
import java.util.Arrays;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Procedural shading for drawn designs (pure: no Minecraft client classes). Turns one {@link Cells} layer into a
 * 64x32 ARGB grayscale base texture in the vanilla trim grayscale key, so palettes, dust and every style apply
 * to a design exactly as to a vanilla pattern texture.
 *
 * <p><b>Grayscale key</b> (vanilla {@code palettes/trim_base}): shade 0..7 = gray 224, 192, ..., 0 (0 lightest).
 *
 * <p><b>Why this scheme</b> (measured on the 18 vanilla patterns, both sheets): vanilla trims are mostly 1 px lines;
 * shades sit in 0..4 (mean ~2, see {@link #SHADE_SHARE}); neighbors differ by at most one shade 90% of the time,
 * so shade ramps along a stroke; strokes run on across face seams (71% of seam neighbors are drawn); cells with
 * more drawn neighbors (junctions, blob interiors) are darker; cells open above are lighter and cells open below
 * darker. Hand shading can't be predicted pixel by pixel (no local rule beats a flat shade 2 by much), so the
 * shader matches the <i>look</i>: it orders cells by a shape field and hands out shades in vanilla's proportions.
 *
 * <p><b>Algorithm</b>, per armor piece on its folded surface ({@link PieceSurface}: neighbors cross face seams, so
 * a stroke over an edge shades as one stroke):
 * <ol>
 * <li>Field per drawn cell (higher = darker): {@link #K_NEIGHBORS} per drawn neighbor beyond two; a corner (two
 *     neighbors, not opposite) adds {@link #K_CORNER}; a tip (one neighbor) subtracts {@link #K_TIP}; open above
 *     subtracts {@link #K_OPEN_UP}; open below adds {@link #K_OPEN_DOWN} (not for tips, which stay light).
 * <li>{@link #SMOOTHING} passes average each cell with its drawn neighbors (self weight {@link #SELF_WEIGHT}), so
 *     shades ramp along strokes and across seams.
 * <li>The piece's generated cells are ranked by field (ties share a rank) and each gets the shade whose share of
 *     {@link #SHADE_SHARE} its rank falls in, so every piece uses vanilla's shade mix whatever its shape.
 * </ol>
 * A pinned cell ({@link Cells#pinned}) keeps its shade exactly; it counts as drawn for the field but takes no rank.
 * Cells on no piece surface stay transparent (ARGB 0). All tuning constants live here, not in player settings.
 */
public final class DesignShader {
	public static final int SHADES = 8;
	/** Share of each shade 0..7 among vanilla trim pixels (counts over all humanoid + leggings patterns). */
	public static final double[] SHADE_SHARE = {0.165, 0.256, 0.244, 0.168, 0.087, 0.061, 0.011, 0.008};
	static final double K_NEIGHBORS = 0.6;
	static final double K_CORNER = 0.5;
	static final double K_TIP = 0.5;
	static final double K_OPEN_UP = 0.5;
	static final double K_OPEN_DOWN = 0.7;
	static final int SMOOTHING = 2;
	static final double SELF_WEIGHT = 2;
	private static final double TIE = 1e-9;
	private static final EquipmentSlot[] PIECES = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final double[] CUMULATIVE = new double[SHADES];

	static {
		double sum = 0;
		for (double s : SHADE_SHARE) {
			sum += s;
		}
		double acc = 0;
		for (int i = 0; i < SHADES; i++) {
			acc += SHADE_SHARE[i] / sum;
			CUMULATIVE[i] = acc;
		}
		CUMULATIVE[SHADES - 1] = 1;
	}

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
	 * alpha 0 where the cell is empty or on no piece's surface.
	 */
	public static int[] shade(Cells cells, int layer) {
		int[] out = new int[Cells.COUNT];
		for (EquipmentSlot piece : PIECES) {
			PieceSurface surface = PieceSurface.of(piece);
			if (surface.layer() == layer) {
				shadePiece(cells, surface, out);
			}
		}
		return out;
	}

	private static boolean drawn(Cells cells, int index) {
		return index >= 0 && cells.get(index % Cells.WIDTH, index / Cells.WIDTH) != Cells.EMPTY;
	}

	private static void shadePiece(Cells cells, PieceSurface surface, int[] out) {
		int n = surface.cellCount();
		double[] field = new double[Cells.COUNT];
		boolean[] isDrawn = new boolean[Cells.COUNT];
		int drawnCount = 0;
		for (int i = 0; i < n; i++) {
			int c = surface.cell(i);
			if (drawn(cells, c)) {
				isDrawn[c] = true;
				drawnCount++;
			}
		}
		if (drawnCount == 0) {
			return;
		}
		int[] list = new int[drawnCount];
		int k = 0;
		for (int i = 0; i < n; i++) {
			int c = surface.cell(i);
			if (isDrawn[c]) {
				list[k++] = c;
				field[c] = baseField(surface, isDrawn, c);
			}
		}
		for (int pass = 0; pass < SMOOTHING; pass++) {
			double[] next = field.clone();
			for (int c : list) {
				double sum = SELF_WEIGHT * field[c];
				double weight = SELF_WEIGHT;
				for (int dir = 0; dir < 4; dir++) {
					int nb = surface.neighbor(c, dir);
					if (nb >= 0 && isDrawn[nb]) {
						sum += field[nb];
						weight++;
					}
				}
				next[c] = sum / weight;
			}
			field = next;
		}
		// Rank generated (unpinned) cells; pinned ones keep their shade.
		Integer[] generated = Arrays.stream(list).filter(c -> cells.get(c % Cells.WIDTH, c / Cells.WIDTH) == Cells.DRAWN)
			.boxed().toArray(Integer[]::new);
		final double[] f = field;
		Arrays.sort(generated, (a, b) -> {
			int cmp = Double.compare(f[a], f[b]);
			return cmp != 0 ? cmp : Integer.compare(a, b);
		});
		int g = generated.length;
		for (int i = 0; i < g; ) {
			int j = i;
			while (j + 1 < g && f[generated[j + 1]] - f[generated[i]] < TIE) {
				j++;
			}
			double q = ((i + j) / 2.0 + 0.5) / g;
			int shade = 0;
			while (shade < SHADES - 1 && q > CUMULATIVE[shade] + 1e-12) {
				shade++;
			}
			for (int m = i; m <= j; m++) {
				out[generated[m]] = argb(shade);
			}
			i = j + 1;
		}
		for (int c : list) {
			int v = cells.get(c % Cells.WIDTH, c / Cells.WIDTH);
			if (v >= 2 && v <= Cells.MAX_VALUE) {
				out[c] = argb(v - 2);
			}
		}
	}

	private static double baseField(PieceSurface surface, boolean[] isDrawn, int c) {
		boolean[] filled = new boolean[4];
		int count = 0;
		for (int dir = 0; dir < 4; dir++) {
			int nb = surface.neighbor(c, dir);
			filled[dir] = nb >= 0 && isDrawn[nb];
			if (filled[dir]) {
				count++;
			}
		}
		double v = K_NEIGHBORS * (count - 2);
		boolean straight = (filled[PieceSurface.UP] && filled[PieceSurface.DOWN]) || (filled[PieceSurface.LEFT] && filled[PieceSurface.RIGHT]);
		if (count == 2 && !straight) {
			v += K_CORNER;
		}
		if (count == 1) {
			v -= K_TIP;
		}
		if (!filled[PieceSurface.UP]) {
			v -= K_OPEN_UP;
		}
		if (!filled[PieceSurface.DOWN] && count != 1) {
			v += K_OPEN_DOWN;
		}
		return v;
	}
}
