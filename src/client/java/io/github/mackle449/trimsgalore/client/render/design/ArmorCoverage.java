package io.github.mackle449.trimsgalore.client.render.design;

import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.PieceRegions;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Which cells of the 64x32 sheets a worn armor covers (user, 2026-11-22; workbench {@code stCovers}): a cell is covered
 * where the armor's own equipment texture of that layer ({@code humanoid} = layer 1, {@code humanoid_leggings} = layer 2)
 * has alpha > 0; leather also counts its {@code _overlay}. A turtle shell is a helmet only: layer 1, head cells.
 * Designs clip to it ({@link #clip}) and the station editor dims what the previewed armor lacks.
 *
 * <p>The alpha is read from the client's resources at runtime (never copied), memoized until {@link #clear()}. An armor
 * whose texture can't be read (a modded asset) has no mask: {@link #covers} says true, so nothing is clipped.
 * Render thread (the shared instance reads through the live resource manager).
 */
public final class ArmorCoverage {
	/** The station's armor cycle: iron, chainmail, copper, gold, diamond, netherite, leather, turtle. */
	public static final List<String> ARMORS = List.of("iron", "chainmail", "copper", "gold", "diamond", "netherite", "leather", "turtle");

	private static final boolean[] HEAD_CELLS = new boolean[Cells.COUNT];

	static {
		for (PieceRegions.Region r : PieceRegions.regions(EquipmentSlot.HEAD)) {
			for (int y = r.y(); y < r.y() + r.h(); y++) {
				for (int x = r.x(); x < r.x() + r.w(); x++) {
					HEAD_CELLS[y * Cells.WIDTH + x] = true;
				}
			}
		}
	}

	private static final ArmorCoverage SHARED = new ArmorCoverage(ArmorCoverage::readFromResources, false);

	/** Reads a texture's alpha (0-255 per texel) at the 64x32 cell grid ({@link #downsample}), or empty if absent/unreadable. */
	private final Function<Identifier, Optional<int[]>> alphaReader;
	private final Map<String, Optional<boolean[]>> masks = new HashMap<>();
	private final Map<Integer, boolean[]> anyMasks = new HashMap<>();
	/** False until the first reload finished: a miss before that may only mean resources weren't ready, so it isn't kept. */
	private boolean loaded;

	public ArmorCoverage(Function<Identifier, Optional<int[]>> alphaReader) {
		this(alphaReader, true);
	}

	private ArmorCoverage(Function<Identifier, Optional<int[]>> alphaReader, boolean loaded) {
		this.alphaReader = alphaReader;
		this.loaded = loaded;
	}

	public static ArmorCoverage shared() {
		return SHARED;
	}

	/**
	 * A texture's alpha ({@code width x height}, 2:1 like the 64x32 sheet, e.g. 128x64 in an HD pack) reduced to the
	 * 64x32 cell grid: a cell's value is the largest alpha in its pixel block. Empty if the size isn't a whole multiple
	 * of 64x32.
	 */
	public static Optional<int[]> downsample(int width, int height, int[] alpha) {
		if (width < Cells.WIDTH || width % Cells.WIDTH != 0 || height != width / 2 || alpha.length != width * height) {
			return Optional.empty();
		}
		int k = width / Cells.WIDTH;
		int[] out = new int[Cells.COUNT];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int i = (y / k) * Cells.WIDTH + x / k;
				out[i] = Math.max(out[i], alpha[y * width + x]);
			}
		}
		return Optional.of(out);
	}

	/** True if the station cycle offers {@code armor} for {@code piece}: everything, but the turtle only for the helmet. */
	public static boolean armorOk(String armor, EquipmentSlot piece) {
		return !"turtle".equals(armor) || piece == EquipmentSlot.HEAD;
	}

	/** The armor name of an equipment asset id ({@code minecraft:turtle_scute} = {@code turtle}; others by their path). */
	public static String armorOf(Identifier equipmentAsset) {
		if (!"minecraft".equals(equipmentAsset.getNamespace())) {
			return ""; // a modded asset: no texture of ours to clip to
		}
		String path = equipmentAsset.getPath();
		return "turtle_scute".equals(path) ? "turtle" : path;
	}

	/** The texture file name of an armor ({@code turtle} is {@code turtle_scute}). */
	static String textureName(String armor) {
		return "turtle".equals(armor) ? "turtle_scute" : armor;
	}

	private static Identifier texture(String name, int layer) {
		return Identifier.withDefaultNamespace("textures/entity/equipment/" + (layer == 2 ? "humanoid_leggings/" : "humanoid/") + name + ".png");
	}

	/** The armor's coverage of a layer, or empty if its texture can't be read (kept as a miss only once resources are loaded). */
	private Optional<boolean[]> mask(String armor, int layer) {
		String key = armor + "/" + layer;
		Optional<boolean[]> known = masks.get(key);
		if (known != null) {
			return known;
		}
		Optional<boolean[]> built = build(armor, layer);
		if (built.isPresent() || loaded) {
			masks.put(key, built);
		}
		return built;
	}

	private Optional<boolean[]> build(String armor, int layer) {
		Optional<int[]> base = alphaReader.apply(texture(textureName(armor), layer));
		if (base.isEmpty()) {
			return Optional.empty();
		}
		Optional<int[]> overlay = "leather".equals(armor) ? alphaReader.apply(texture("leather_overlay", layer)) : Optional.empty();
		boolean[] out = new boolean[Cells.COUNT];
		boolean turtle = "turtle".equals(armor);
		for (int i = 0; i < out.length; i++) {
			out[i] = (base.get()[i] > 0 || overlay.isPresent() && overlay.get()[i] > 0) && (!turtle || layer == 1 && HEAD_CELLS[i]);
		}
		return Optional.of(out);
	}

	/**
	 * True if sheet cell {@code cell} ({@code y * 64 + x}) of {@code layer} (1 = outer, 2 = leggings) is covered by
	 * {@code armor}. A turtle covers only head cells of layer 1, whatever its texture; an armor with no readable
	 * texture covers everything (nothing clipped).
	 */
	public boolean covers(String armor, int layer, int cell) {
		if ("turtle".equals(armor) && (layer != 1 || !HEAD_CELLS[cell])) {
			return false;
		}
		return mask(armor, layer).map(m -> m[cell]).orElse(true);
	}

	/**
	 * True if any of the station's armors covers the cell (cells none covers can't be drawn on). If any armor's texture
	 * of the layer can't be read nothing is known to be uncovered, so every cell counts (never block on a read failure).
	 * Precomputed per layer once per reload.
	 */
	public boolean coveredByAny(int layer, int cell) {
		boolean[] any = anyMasks.get(layer);
		if (any == null) {
			any = new boolean[Cells.COUNT];
			boolean complete = true;
			for (String armor : ARMORS) {
				Optional<boolean[]> m = mask(armor, layer);
				if (m.isEmpty()) {
					complete = false;
					break;
				}
				for (int i = 0; i < any.length; i++) {
					any[i] |= m.get()[i];
				}
			}
			if (!complete) {
				any = new boolean[Cells.COUNT];
				java.util.Arrays.fill(any, true);
			}
			if (complete || loaded) {
				anyMasks.put(layer, any);
			}
		}
		return any[cell];
	}

	/** A copy of {@code pixels} (64x32 ARGB) with every cell {@code armor} doesn't cover made transparent. */
	public int[] clip(int[] pixels, String armor, int layer) {
		int[] out = pixels.clone();
		for (int i = 0; i < out.length; i++) {
			if (!covers(armor, layer, i)) {
				out[i] = 0;
			}
		}
		return out;
	}

	/** Forgets the memoized masks (resource reload). */
	public void clear() {
		masks.clear();
		anyMasks.clear();
		loaded = true;
	}

	private static Optional<int[]> readFromResources(Identifier texture) {
		Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(texture);
		if (resource.isEmpty()) {
			return Optional.empty();
		}
		try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
			int w = image.getWidth();
			int h = image.getHeight();
			int[] alpha = new int[w * h];
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					alpha[y * w + x] = image.getPixel(x, y) >>> 24;
				}
			}
			return downsample(w, h, alpha);
		} catch (IOException | RuntimeException e) {
			return Optional.empty();
		}
	}
}
