package io.github.mackle449.trimsgalore.client.mortar;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Crops a flat item at the bowl floor: the item sinks {@code sink} whole bowl pixels, and every quad is clipped at
 * that plane (positions and UVs interpolated), so nothing below the floor is ever drawn. Works on the item's own
 * baked quads (front/back faces and the extruded side walls), so any sprite model is cropped the same way; the dust
 * icon and trim layers the item renderer mixin draws are cut alike ({@link Cropped}). Pure math in {@link #clip}; the rest maps it onto the game's quad types.
 */
public final class FloorCrop {
	/** The item is 16 texels over 4 bowl pixels. */
	public static final int PIXELS_TALL = 4;

	private FloorCrop() {
	}

	/** A clipped convex polygon: 4 or 5 vertices of xyz and uv (3 are padded to 4). */
	public record Poly(float[][] pos, float[][] uv) {
	}

	/** Whole bowl pixels the items have sunk after {@code progress} of {@code steps} grind clicks (0..3). */
	public static int sink(int progress, int steps) {
		return steps <= 0 ? 0 : Math.max(0, Math.min(PIXELS_TALL - 1, progress * PIXELS_TALL / steps));
	}

	/** Sprite rows still drawn for a sprite {@code rows} tall. */
	public static int visibleRows(int rows, int sink) {
		return rows - rows * sink / PIXELS_TALL;
	}

	/** Height (item space, item {@code height} tall) of the cut above the item's lowest point. */
	public static float cutHeight(float height, int sink) {
		return height * sink / PIXELS_TALL;
	}

	/** Keeps the part of a convex polygon with y >= cutY; null if nothing is left. */
	public static Poly clip(float[][] pos, float[][] uv, float cutY) {
		List<float[]> p = new ArrayList<>();
		List<float[]> t = new ArrayList<>();
		int n = pos.length;
		for (int i = 0; i < n; i++) {
			int j = (i + 1) % n;
			float[] a = pos[i];
			float[] b = pos[j];
			boolean ain = a[1] >= cutY;
			boolean bin = b[1] >= cutY;
			if (ain) {
				p.add(a);
				t.add(uv[i]);
			}
			if (ain != bin) {
				float f = (cutY - a[1]) / (b[1] - a[1]);
				p.add(new float[] {a[0] + (b[0] - a[0]) * f, cutY, a[2] + (b[2] - a[2]) * f});
				t.add(new float[] {uv[i][0] + (uv[j][0] - uv[i][0]) * f, uv[i][1] + (uv[j][1] - uv[i][1]) * f});
			}
		}
		if (p.size() < 3) {
			return null;
		}
		if (p.size() == 3) {
			p.add(p.get(2));
			t.add(t.get(2));
		}
		Poly poly = new Poly(p.toArray(new float[0][]), t.toArray(new float[0][]));
		return area(poly) < 1e-9F ? null : poly;
	}

	/** Surface area of a planar convex polygon (vertices in order). */
	public static float area(Poly poly) {
		float[][] v = poly.pos();
		double x = 0;
		double y = 0;
		double z = 0;
		for (int i = 1; i + 1 < v.length; i++) {
			float ax = v[i][0] - v[0][0];
			float ay = v[i][1] - v[0][1];
			float az = v[i][2] - v[0][2];
			float bx = v[i + 1][0] - v[0][0];
			float by = v[i + 1][1] - v[0][1];
			float bz = v[i + 1][2] - v[0][2];
			x += ay * bz - az * by;
			y += az * bx - ax * bz;
			z += ax * by - ay * bx;
		}
		return (float) (0.5 * Math.sqrt(x * x + y * y + z * z));
	}

	/** Splits a clipped polygon into game quads: one for 4 vertices, a fan of two (0-1-2-3, 0-3-4-4) for 5. */
	public static List<Poly> toQuads(Poly poly) {
		float[][] p = poly.pos();
		float[][] t = poly.uv();
		if (p.length <= 4) {
			return List.of(poly);
		}
		return List.of(
			new Poly(new float[][] {p[0], p[1], p[2], p[3]}, new float[][] {t[0], t[1], t[2], t[3]}),
			new Poly(new float[][] {p[0], p[3], p[4], p[4]}, new float[][] {t[0], t[3], t[4], t[4]}));
	}

	/** An item model sunk {@code sink} pixels: its quads cropped, all of them as unculled ones. */
	public record Cropped(BakedModel model, int sink, List<BakedQuad> quads) implements BakedModel {
		@Override
		public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
			return side == null ? quads : List.of();
		}

		@Override
		public boolean useAmbientOcclusion() {
			return model.useAmbientOcclusion();
		}

		@Override
		public boolean isGui3d() {
			return model.isGui3d();
		}

		@Override
		public boolean usesBlockLight() {
			return model.usesBlockLight();
		}

		@Override
		public boolean isCustomRenderer() {
			return false;
		}

		@Override
		public TextureAtlasSprite getParticleIcon() {
			return model.getParticleIcon();
		}

		@Override
		public ItemTransforms getTransforms() {
			return model.getTransforms();
		}

		@Override
		public ItemOverrides getOverrides() {
			return model.getOverrides();
		}
	}

	/** {@code model} cropped {@code sink} pixels up from its lowest point; empty for a model with no quads (special-rendered). */
	public static Optional<Cropped> crop(BakedModel model, int sink) {
		if (model.isCustomRenderer()) {
			return Optional.empty();
		}
		List<BakedQuad> all = new ArrayList<>();
		RandomSource random = RandomSource.create();
		for (Direction direction : Direction.values()) {
			random.setSeed(42L);
			all.addAll(model.getQuads(null, direction, random));
		}
		random.setSeed(42L);
		all.addAll(model.getQuads(null, null, random));
		return all.isEmpty() ? Optional.empty() : Optional.of(new Cropped(model, sink, crop(all, sink)));
	}

	/** Copies of {@code quads} (one layer) cropped {@code sink} pixels up from their lowest point. */
	public static List<BakedQuad> crop(List<BakedQuad> quads, int sink) {
		float low = Float.MAX_VALUE;
		float high = -Float.MAX_VALUE;
		for (BakedQuad q : quads) {
			for (int v = 0; v < 4; v++) {
				float y = Float.intBitsToFloat(q.getVertices()[v * STRIDE + 1]);
				low = Math.min(low, y);
				high = Math.max(high, y);
			}
		}
		float cut = low + cutHeight(high - low, sink);
		List<BakedQuad> out = new ArrayList<>();
		for (BakedQuad q : quads) {
			cropQuad(q, cut, out);
		}
		return out;
	}

	/** Ints per vertex in a baked quad: x, y, z, color, u, v, light, normal. */
	private static final int STRIDE = 8;

	private static void cropQuad(BakedQuad q, float cut, List<BakedQuad> out) {
		int[] data = q.getVertices();
		float[][] pos = new float[4][];
		float[][] uv = new float[4][];
		for (int v = 0; v < 4; v++) {
			int at = v * STRIDE;
			pos[v] = new float[] {Float.intBitsToFloat(data[at]), Float.intBitsToFloat(data[at + 1]), Float.intBitsToFloat(data[at + 2])};
			uv[v] = new float[] {Float.intBitsToFloat(data[at + 4]), Float.intBitsToFloat(data[at + 5])};
		}
		Poly poly = clip(pos, uv, cut);
		if (poly == null) {
			return;
		}
		for (Poly part : toQuads(poly)) {
			int[] cropped = data.clone(); // color, light and normal are the same on all four vertices
			for (int v = 0; v < 4; v++) {
				int at = v * STRIDE;
				for (int i = 0; i < 3; i++) {
					cropped[at + i] = Float.floatToRawIntBits(part.pos()[v][i]);
				}
				cropped[at + 4] = Float.floatToRawIntBits(part.uv()[v][0]);
				cropped[at + 5] = Float.floatToRawIntBits(part.uv()[v][1]);
			}
			out.add(new BakedQuad(cropped, q.getTintIndex(), q.getDirection(), q.getSprite(), q.isShade()));
		}
	}
}
