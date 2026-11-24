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

	private static final ArmorCoverage SHARED = new ArmorCoverage(ArmorCoverage::readFromResources);

	/** Reads a texture's 64x32 alpha (0-255 per texel, row-major), or empty if absent or not 64x32. */
	private final Function<Identifier, Optional<int[]>> alphaReader;
	private final Map<String, Optional<boolean[]>> masks = new HashMap<>();

	public ArmorCoverage(Function<Identifier, Optional<int[]>> alphaReader) {
		this.alphaReader = alphaReader;
	}

	public static ArmorCoverage shared() {
		return SHARED;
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

	/** The armor's coverage of a layer, or empty if its texture can't be read. */
	private Optional<boolean[]> mask(String armor, int layer) {
		return masks.computeIfAbsent(armor + "/" + layer, k -> {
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
		});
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

	/** True if any of the station's armors covers the cell (cells none covers can't be drawn on). */
	public boolean coveredByAny(int layer, int cell) {
		for (String armor : ARMORS) {
			if (covers(armor, layer, cell) && mask(armor, layer).isPresent()) {
				return true;
			}
		}
		return false;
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
	}

	private static Optional<int[]> readFromResources(Identifier texture) {
		Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(texture);
		if (resource.isEmpty()) {
			return Optional.empty();
		}
		try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
			if (image.getWidth() != Cells.WIDTH || image.getHeight() != Cells.HEIGHT) {
				return Optional.empty();
			}
			int[] alpha = new int[Cells.COUNT];
			for (int y = 0; y < Cells.HEIGHT; y++) {
				for (int x = 0; x < Cells.WIDTH; x++) {
					alpha[y * Cells.WIDTH + x] = image.getPixel(x, y) >>> 24;
				}
			}
			return Optional.of(alpha);
		} catch (IOException | RuntimeException e) {
			return Optional.empty();
		}
	}
}
