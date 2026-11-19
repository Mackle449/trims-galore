package io.github.mackle449.trimsgalore.pricing;

import io.github.mackle449.trimsgalore.trim.Oklab;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.Identifier;

/**
 * The Dust Tuner's price: pure and deterministic (same design, count, pigments and tuning = same bill), so the
 * server prices a craft itself and the client previews with the same function.
 *
 * <p>Every (material, shade) of the {@link PigmentTable} is a point in OKLab chroma (a, b); lightness is free.
 * A design shade is mixed from 1 to {@link DustTuning#maxPigments()} points (a convex mix, weights summing to
 * {@link DustTuning#itemsPerShade()} items); each point's weight is bought as its material. With three points the
 * reachable colors are the convex hull of all points. A shade outside it is priced, and crafted, as its nearest
 * reachable chroma at its own lightness ({@link DustBill#approximated()}).
 *
 * <p>Among mixes that reach the same chroma the cheapest-to-explain wins: fewest distinct materials, then the mix
 * closest to the target (the tightest triangle), then the first by table order. A shade that is one of a material's
 * own shades costs exactly that material. Material items = the weights summed over the 8 shades, rounded up per
 * material, per dust; everything then scales linearly with the count.
 */
public final class DustPricing {
	/**
	 * A chroma distance below this counts as reached exactly (the design's own color is kept). Far below what an eye
	 * or an 8-bit color can tell apart, and above the pigment files' rounding (5 decimals).
	 */
	private static final double REACHED = 1e-4;
	/** Distances are compared in steps of this (so rounding noise never decides a tie). */
	private static final double DISTANCE_STEP = REACHED;
	private static final double EPS = 1e-12;
	/** A material total this far over a whole item (float noise) is not rounded up to the next one. */
	private static final double ROUND_EPS = 1e-3;

	private DustPricing() {
	}

	/** Prices {@code count} dusts with the running server's pigments and tuning. */
	public static DustBill price(DustDesign design, int count) {
		return price(design, count, PigmentTable.current(), DustTuning.current());
	}

	/**
	 * Prices {@code count} dusts.
	 *
	 * @throws IllegalArgumentException if {@code count} is outside 1 to {@link DustTuning#maxCount()}
	 * @throws IllegalStateException    if the table has no pigments
	 */
	public static DustBill price(DustDesign design, int count, PigmentTable table, DustTuning tuning) {
		if (count < 1 || count > tuning.maxCount()) {
			throw new IllegalArgumentException("count must be 1 to " + tuning.maxCount() + ", got " + count);
		}
		Points points = new Points(table);
		if (points.size() == 0) {
			throw new IllegalStateException("No pigments are loaded");
		}
		double[] weights = new double[points.materials.size()];
		List<Integer> approximated = new ArrayList<>(design.shades().size());
		for (int argb : design.shades()) {
			double[] lab = Oklab.fromArgb(argb);
			Mix mix = nearest(points, lab[1], lab[2], tuning.maxPigments());
			for (int k = 0; k < mix.count; k++) {
				weights[points.material[mix.point[k]]] += mix.weight[k] * tuning.itemsPerShade();
			}
			approximated.add(mix.distance < REACHED ? argb : Oklab.toArgb(lab[0], mix.a, mix.b));
		}
		Map<Identifier, Integer> items = new TreeMap<>();
		for (int m = 0; m < weights.length; m++) {
			int perDust = (int) Math.ceil(weights[m] - ROUND_EPS);
			if (perDust > 0) {
				items.put(points.materials.get(m), perDust * count);
			}
		}
		return new DustBill(items,
			design.style().isPresent() ? tuning.additiveCount() * count : 0,
			design.glow() ? tuning.glowCount() * count : 0,
			tuning.essenceCount() * count,
			approximated);
	}

	/** The table's points in (material id, shade) order, without exact duplicates. */
	private static final class Points {
		final List<Identifier> materials = new ArrayList<>();
		final double[] a;
		final double[] b;
		final int[] material;
		private int size;

		Points(PigmentTable table) {
			int max = table.pigments().size() * Pigment.SHADES;
			a = new double[max];
			b = new double[max];
			material = new int[max];
			for (Pigment pigment : table.pigments().values()) {
				int m = materials.size();
				materials.add(pigment.material());
				for (Pigment.Lab lab : pigment.shades()) {
					if (!has(lab.a(), lab.b())) {
						a[size] = lab.a();
						b[size] = lab.b();
						material[size] = m;
						size++;
					}
				}
			}
		}

		private boolean has(double pa, double pb) {
			for (int i = 0; i < size; i++) {
				if (Math.abs(a[i] - pa) < 1e-9 && Math.abs(b[i] - pb) < 1e-9) {
					return true;
				}
			}
			return false;
		}

		int size() {
			return size;
		}
	}

	/** A mix of up to three points and where it lands. */
	private static final class Mix {
		final int[] point = new int[3];
		final double[] weight = new double[3];
		int count;
		double a;
		double b;
		double distance = Double.POSITIVE_INFINITY;
		long steps = Long.MAX_VALUE;
		int materialCount = Integer.MAX_VALUE;
		double spread = Double.POSITIVE_INFINITY;
	}

	/** The best mix for the target chroma (see the class comment for the order). */
	private static Mix nearest(Points p, double ta, double tb, int maxPigments) {
		Mix best = new Mix();
		int n = p.size();
		int[] idx = new int[3];
		double[] w = new double[3];
		for (int i = 0; i < n; i++) {
			idx[0] = i;
			w[0] = 1;
			consider(best, p, ta, tb, idx, w, 1);
		}
		if (best.steps == 0) { // one of the points, to within the rounding of the files
			return best;
		}
		if (maxPigments >= 2) {
			for (int i = 0; i < n; i++) {
				for (int j = i + 1; j < n; j++) {
					double da = p.a[j] - p.a[i];
					double db = p.b[j] - p.b[i];
					double t = ((ta - p.a[i]) * da + (tb - p.b[i]) * db) / (da * da + db * db);
					if (t <= EPS || t >= 1 - EPS) {
						continue; // an end point: already tried
					}
					idx[0] = i;
					idx[1] = j;
					w[0] = 1 - t;
					w[1] = t;
					consider(best, p, ta, tb, idx, w, 2);
				}
			}
		}
		if (maxPigments >= 3) {
			for (int i = 0; i < n; i++) {
				for (int j = i + 1; j < n; j++) {
					for (int k = j + 1; k < n; k++) {
						double det = (p.b[j] - p.b[k]) * (p.a[i] - p.a[k]) + (p.a[k] - p.a[j]) * (p.b[i] - p.b[k]);
						if (Math.abs(det) < 1e-12) {
							continue; // collinear: segments cover it
						}
						double l0 = ((p.b[j] - p.b[k]) * (ta - p.a[k]) + (p.a[k] - p.a[j]) * (tb - p.b[k])) / det;
						double l1 = ((p.b[k] - p.b[i]) * (ta - p.a[k]) + (p.a[i] - p.a[k]) * (tb - p.b[k])) / det;
						double l2 = 1 - l0 - l1;
						if (l0 < -EPS || l1 < -EPS || l2 < -EPS) {
							continue; // outside this triangle
						}
						l0 = Math.max(l0, 0);
						l1 = Math.max(l1, 0);
						l2 = Math.max(l2, 0);
						double sum = l0 + l1 + l2;
						idx[0] = i;
						idx[1] = j;
						idx[2] = k;
						w[0] = l0 / sum;
						w[1] = l1 / sum;
						w[2] = l2 / sum;
						consider(best, p, ta, tb, idx, w, 3);
					}
				}
			}
		}
		return best;
	}

	/** Replaces {@code best} if this mix is strictly better (ties keep the earlier one). */
	private static void consider(Mix best, Points p, double ta, double tb, int[] idx, double[] w, int count) {
		double a = 0;
		double b = 0;
		double spread = 0;
		for (int k = 0; k < count; k++) {
			a += w[k] * p.a[idx[k]];
			b += w[k] * p.b[idx[k]];
			double da = p.a[idx[k]] - ta;
			double db = p.b[idx[k]] - tb;
			spread += w[k] * (da * da + db * db);
		}
		double distance = Math.hypot(a - ta, b - tb);
		long steps = (long) (distance / DISTANCE_STEP);
		int materials = 1;
		for (int k = 1; k < count; k++) {
			boolean seen = false;
			for (int j = 0; j < k; j++) {
				seen |= p.material[idx[j]] == p.material[idx[k]];
			}
			materials += seen ? 0 : 1;
		}
		boolean better = steps < best.steps
			|| steps == best.steps && (materials < best.materialCount
				|| materials == best.materialCount && spread < best.spread - EPS);
		if (!better) {
			return;
		}
		best.count = count;
		for (int k = 0; k < count; k++) {
			best.point[k] = idx[k];
			best.weight[k] = w[k];
		}
		best.a = a;
		best.b = b;
		best.distance = distance;
		best.steps = steps;
		best.materialCount = materials;
		best.spread = spread;
	}
}
