package io.github.mackle449.trimsgalore.pricing;

import io.github.mackle449.trimsgalore.trim.Oklab;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import javax.imageio.ImageIO;

/**
 * A fallback {@link Pigment} for a modded trim material: k-means (8 colors, OKLab, fixed seed) over the opaque pixels
 * of its item texture, ordered by lightness. Pure and server-safe ({@code ImageIO}, never {@code NativeImage}).
 */
public final class PigmentExtractor {
	private static final int OPAQUE = 128;
	private static final int MAX_ITERATIONS = 50;

	private PigmentExtractor() {
	}

	/** The pigment shades of a PNG's first square frame; empty if it can't be decoded or has no opaque pixel. */
	public static Optional<List<Pigment.Lab>> extract(byte[] png) {
		try {
			BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
			if (image == null) {
				return Optional.empty();
			}
			int size = Math.min(image.getWidth(), image.getHeight()); // an animation strip stacks frames downward
			int[] argb = image.getRGB(0, 0, size, size, null, 0, size);
			return extract(argb);
		} catch (IOException | RuntimeException e) {
			return Optional.empty();
		}
	}

	/** The 8 shades of these ARGB pixels (alpha below 128 is skipped), sorted by L, then a, then b. */
	public static Optional<List<Pigment.Lab>> extract(int[] argb) {
		Set<Integer> distinct = new LinkedHashSet<>();
		List<double[]> points = new ArrayList<>();
		for (int p : argb) {
			if ((p >>> 24) >= OPAQUE) {
				points.add(Oklab.fromArgb(p));
				distinct.add(p & 0xFFFFFF);
			}
		}
		if (points.isEmpty()) {
			return Optional.empty();
		}
		List<double[]> centers = kMeans(points, Math.min(Pigment.SHADES, distinct.size()));
		centers.sort(Comparator.<double[]>comparingDouble(c -> round(c[0])).thenComparingDouble(c -> round(c[1])).thenComparingDouble(c -> round(c[2])));
		List<Pigment.Lab> out = new ArrayList<>();
		for (int i = 0; i < Pigment.SHADES; i++) {
			// Fewer colors than shades: spread them over 8 slots, interpolating linearly between neighbours.
			double t = centers.size() == 1 ? 0 : i * (centers.size() - 1) / (double) (Pigment.SHADES - 1);
			int lo = (int) Math.floor(t);
			int hi = Math.min(lo + 1, centers.size() - 1);
			double f = t - lo;
			double[] a = centers.get(lo);
			double[] b = centers.get(hi);
			out.add(new Pigment.Lab(round(a[0] + (b[0] - a[0]) * f), round(a[1] + (b[1] - a[1]) * f), round(a[2] + (b[2] - a[2]) * f)));
		}
		return Optional.of(out);
	}

	private static List<double[]> kMeans(List<double[]> points, int k) {
		Random random = new Random(0x5EEDL);
		List<double[]> centers = new ArrayList<>();
		centers.add(points.get(random.nextInt(points.size())).clone());
		while (centers.size() < k) { // k-means++: the next center is drawn by squared distance to the nearest one
			double[] weight = new double[points.size()];
			double total = 0;
			for (int i = 0; i < weight.length; i++) {
				weight[i] = nearestDistance(points.get(i), centers);
				total += weight[i];
			}
			double pick = random.nextDouble() * total;
			int chosen = weight.length - 1;
			for (int i = 0; i < weight.length; i++) {
				pick -= weight[i];
				if (pick <= 0 && weight[i] > 0) {
					chosen = i;
					break;
				}
			}
			centers.add(points.get(chosen).clone());
		}
		int[] assign = new int[points.size()];
		java.util.Arrays.fill(assign, -1);
		for (int iteration = 0; iteration < MAX_ITERATIONS; iteration++) {
			boolean changed = false;
			for (int i = 0; i < assign.length; i++) {
				int best = nearest(points.get(i), centers);
				changed |= best != assign[i];
				assign[i] = best;
			}
			if (!changed) {
				break;
			}
			double[][] sum = new double[k][3];
			int[] count = new int[k];
			for (int i = 0; i < assign.length; i++) {
				count[assign[i]]++;
				for (int d = 0; d < 3; d++) {
					sum[assign[i]][d] += points.get(i)[d];
				}
			}
			for (int c = 0; c < k; c++) {
				if (count[c] > 0) {
					for (int d = 0; d < 3; d++) {
						centers.get(c)[d] = sum[c][d] / count[c];
					}
				} else { // an empty cluster takes the point farthest from its own centroid
					int far = 0;
					double farDistance = -1;
					for (int i = 0; i < assign.length; i++) {
						double d = distance(points.get(i), centers.get(assign[i]));
						if (d > farDistance) {
							farDistance = d;
							far = i;
						}
					}
					centers.set(c, points.get(far).clone());
				}
			}
		}
		return centers;
	}

	private static int nearest(double[] p, List<double[]> centers) {
		int best = 0;
		double bestDistance = Double.MAX_VALUE;
		for (int c = 0; c < centers.size(); c++) {
			double d = distance(p, centers.get(c));
			if (d < bestDistance) {
				bestDistance = d;
				best = c;
			}
		}
		return best;
	}

	private static double nearestDistance(double[] p, List<double[]> centers) {
		return distance(p, centers.get(nearest(p, centers)));
	}

	private static double distance(double[] a, double[] b) {
		double dl = a[0] - b[0];
		double da = a[1] - b[1];
		double db = a[2] - b[2];
		return dl * dl + da * da + db * db;
	}

	private static double round(double v) {
		return Math.round(v * 1e5) / 1e5;
	}
}
