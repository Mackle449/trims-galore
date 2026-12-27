package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.Oklab;
import io.github.mackle449.trimsgalore.trim.PaletteIds;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.trim.MaterialAssetGroup;
import net.minecraft.world.item.equipment.trim.TrimMaterial;

/**
 * Turns a {@link DustComposition} into the 8-color {@link TrimPalette} a {@code PaletteSource.Blend} trim renders
 * with, for one equipment asset (so each input material can take that asset's darker variant).
 *
 * <p>Per material key: the client registry's material (missing keys are skipped), its asset suffix for that equipment
 * asset ({@code override_armor_assets}) or its own. The palettes' colors are read from the palette textures
 * ({@link TrimAtlas#paletteFile}), then blended per index in OKLab.
 *
 * <p>Results are memoized per (composition, asset) and dropped on resource reload ({@link #clear()}) and when
 * the client's registries change (another world or server).
 */
public final class BlendPaletteResolver {
	private static final int MAX_ENTRIES = 1024;

	private record MemoKey(DustComposition composition, Optional<Identifier> equipmentAssetId) {
	}

	/** A palette and its share of the blend (any positive scale; normalized by the sum). */
	public record Weighted(TrimPalette palette, int weight) {
	}

	private static final Map<MemoKey, Optional<TrimPalette>> MEMO = new HashMap<>();
	private record RefKey(Identifier paletteId, Identifier equipmentAssetId) {
	}

	private static final Map<RefKey, Identifier> REF_IDS = new HashMap<>();
	private static final Map<Identifier, Optional<TrimPalette>> PALETTES = new HashMap<>();
	private static final Set<Identifier> LOGGED = new HashSet<>();
	private static RegistryAccess memoRegistries;

	private BlendPaletteResolver() {
	}

	// ---- client entry points ------------------------------------------------------------------------------

	/**
	 * The blended palette for {@code composition} on the equipment asset {@code equipmentAssetId} (empty = no
	 * overrides). Empty if no material resolves (or there is no client world yet): callers fall back.
	 */
	public static synchronized Optional<TrimPalette> resolve(DustComposition composition, Optional<Identifier> equipmentAssetId) {
		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;
		if (level == null) {
			return Optional.empty();
		}
		RegistryAccess registries = level.registryAccess();
		dropIfOtherRegistries(registries);
		MemoKey key = new MemoKey(composition, equipmentAssetId);
		Optional<TrimPalette> cached = MEMO.get(key);
		if (cached != null) {
			return cached;
		}
		HolderLookup.RegistryLookup<TrimMaterial> materials = registries.lookupOrThrow(Registries.TRIM_MATERIAL);
		ResourceManager resources = minecraft.getResourceManager();
		Optional<TrimPalette> result = resolve(composition,
			material -> materials.get(material).map(h -> paletteFor(h, equipmentAssetId)),
			paletteId -> PALETTES.computeIfAbsent(paletteId, id -> readPalette(resources, id)));
		if (MEMO.size() >= MAX_ENTRIES) {
			MEMO.clear(); // compositions are unbounded in theory; a full rebuild is cheap
		}
		MEMO.put(key, result);
		return result;
	}

	/**
	 * A design's {@code Ref} palette on the equipment asset {@code equipmentAssetId}: the asset's darker variant when
	 * the palette's material has one there (iron on iron), as vanilla draws its patterns. A design draws through our
	 * cache, which skips vanilla's atlas lookup.
	 */
	public static synchronized Optional<TrimPalette> refPalette(Identifier paletteId, Optional<Identifier> equipmentAssetId) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null || equipmentAssetId.isEmpty()) {
			return palette(paletteId);
		}
		RegistryAccess registries = level.registryAccess();
		dropIfOtherRegistries(registries);
		if (REF_IDS.size() >= MAX_ENTRIES) {
			REF_IDS.clear(); // palette ids come from item data
		}
		return palette(REF_IDS.computeIfAbsent(new RefKey(paletteId, equipmentAssetId.get()), key -> refPaletteId(paletteId, equipmentAssetId,
			registries.lookupOrThrow(Registries.TRIM_MATERIAL).listElements().map(h -> (Holder<TrimMaterial>) h).toList())));
	}

	private static void dropIfOtherRegistries(RegistryAccess registries) {
		if (registries != memoRegistries) {
			MEMO.clear();
			REF_IDS.clear();
			memoRegistries = registries;
		}
	}

	/** A resource palette's colors by id ({@link TrimAtlas#paletteFile}), memoized; empty if unreadable. */
	public static synchronized Optional<TrimPalette> palette(Identifier paletteId) {
		ResourceManager resources = Minecraft.getInstance().getResourceManager();
		return PALETTES.computeIfAbsent(paletteId, id -> readPalette(resources, id));
	}

	/** Drops every memoized palette (resource reload). */
	public static synchronized void clear() {
		MEMO.clear();
		REF_IDS.clear();
		PALETTES.clear();
		LOGGED.clear();
		TrimAtlas.clear();
	}

	/** A palette PNG's colors; empty (logged once) if missing or not 8 colors. */
	private static Optional<TrimPalette> readPalette(ResourceManager resources, Identifier paletteId) {
		try {
			return Optional.of(PixelImage.toTrimPalette(
				Palette.load(resources.getResourceOrThrow(TrimAtlas.paletteFile(resources, paletteId)))));
		} catch (IOException | RuntimeException e) {
			if (LOGGED.add(paletteId)) {
				TrimsGalore.LOGGER.warn("Cannot read trim palette {} for a dust blend; skipping that material", paletteId, e);
			}
			return Optional.empty();
		}
	}

	// ---- pure logic (unit-tested) -------------------------------------------------------------------------

	/**
	 * Resolves each material to a palette, reads its colors and blends them by weight. Keys whose material or palette
	 * is missing are skipped and the rest renormalized; empty if nothing resolves.
	 */
	public static Optional<TrimPalette> resolve(
		DustComposition composition,
		Function<ResourceKey<TrimMaterial>, Optional<Identifier>> materialPalette,
		Function<Identifier, Optional<TrimPalette>> paletteColors
	) {
		List<Weighted> parts = new ArrayList<>();
		for (Map.Entry<ResourceKey<TrimMaterial>, Integer> e : composition.weights().entrySet()) {
			materialPalette.apply(e.getKey())
				.flatMap(paletteColors)
				.ifPresent(palette -> parts.add(new Weighted(palette, e.getValue())));
		}
		return parts.isEmpty() ? Optional.empty() : Optional.of(blend(parts));
	}

	/** The palette id {@code material} uses on an equipment asset: its override for that asset, else its own. */
	public static Identifier paletteFor(Holder<TrimMaterial> material, Optional<Identifier> equipmentAssetId) {
		return equipmentAssetId
			.map(id -> material.value().assets().overrides().get(ResourceKey.create(EquipmentAssets.ROOT_ID, id)))
			.map(MaterialAssetGroup.AssetInfo::suffix)
			.map(suffix -> PaletteIds.of(material, suffix))
			.orElseGet(() -> PaletteIds.of(material));
	}

	/**
	 * {@link #paletteFor} for a trim that only knows its palette id: the material whose own palette is
	 * {@code paletteId} decides; else {@code paletteId}.
	 */
	public static Identifier refPaletteId(Identifier paletteId, Optional<Identifier> equipmentAssetId,
		Iterable<Holder<TrimMaterial>> materials) {
		for (Holder<TrimMaterial> material : materials) {
			if (PaletteIds.of(material).equals(paletteId)) {
				return paletteFor(material, equipmentAssetId);
			}
		}
		return paletteId;
	}

	/**
	 * Weighted per-index average: color in OKLab (sRGB -> linear -> OKLab, average of L, a, b, back, clamped to gamut, rounded), alpha linearly.
	 * One distinct palette is returned as is, so a single material reproduces its palette exactly.
	 */
	public static TrimPalette blend(List<Weighted> parts) {
		if (parts.isEmpty()) {
			throw new IllegalArgumentException("Cannot blend zero palettes");
		}
		long total = 0;
		for (Weighted part : parts) {
			if (part.weight() <= 0) {
				throw new IllegalArgumentException("Blend weights must be positive, got " + part.weight());
			}
			total += part.weight();
		}
		if (parts.stream().map(Weighted::palette).distinct().count() == 1) {
			return parts.get(0).palette();
		}
		int[] out = new int[TrimPalette.SIZE];
		for (int i = 0; i < TrimPalette.SIZE; i++) {
			double alpha = 0;
			double bigL = 0;
			double labA = 0;
			double labB = 0;
			for (Weighted part : parts) {
				int c = part.palette().color(i);
				double w = (double) part.weight() / total;
				double[] lab = linearToOklab(Oklab.channelToLinear((c >> 16) & 0xFF), Oklab.channelToLinear((c >> 8) & 0xFF), Oklab.channelToLinear(c & 0xFF));
				alpha += w * (c >>> 24);
				bigL += w * lab[0];
				labA += w * lab[1];
				labB += w * lab[2];
			}
			double[] rgb = oklabToLinear(bigL, labA, labB);
			out[i] = channel(Math.round(alpha)) << 24 | linearToSrgb(rgb[0]) << 16 | linearToSrgb(rgb[1]) << 8 | linearToSrgb(rgb[2]);
		}
		return TrimPalette.of(out);
	}

	/** sRGB 0-255 to linear light 0-1 (IEC 61966-2-1). */
	public static double srgbToLinear(int value) {
		return Oklab.srgbToLinear(value);
	}

	/** Linear sRGB (0-1 each) to OKLab {L, a, b} (see {@link Oklab}). */
	public static double[] linearToOklab(double r, double g, double b) {
		return Oklab.linearToOklab(r, g, b);
	}

	/** OKLab to linear sRGB {r, g, b}, each clamped to [0, 1] (out-of-gamut mixes are clipped). */
	public static double[] oklabToLinear(double lightness, double a, double b) {
		return Oklab.oklabToLinear(lightness, a, b);
	}

	/** Linear light 0-1 to sRGB 0-255, rounded and clamped. */
	public static int linearToSrgb(double linear) {
		return Oklab.linearToSrgb(linear);
	}

	private static int channel(long value) {
		return (int) Math.max(0, Math.min(255, value));
	}
}
