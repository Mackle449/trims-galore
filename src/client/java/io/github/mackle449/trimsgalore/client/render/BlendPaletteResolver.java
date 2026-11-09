package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.trim.DustComposition;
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
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.client.resources.palette.Palette;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.trim.TrimMaterial;

/**
 * Turns a {@link DustComposition} into the 8-color {@link TrimPalette} a {@code PaletteSource.Blend} trim renders
 * with, for one equipment asset (so each input material can take that asset's darker variant).
 *
 * <p>Per material key: the client registry's {@link TrimMaterial#paletteId()} (missing keys are skipped), replaced
 * by the palette of the first {@code trim_overrides} entry of the equipment asset whose predicate is
 * <b>material-only</b> and names that material. Pattern-specific predicates and texture overrides are ignored: a
 * dust trim always uses the pattern's normal texture, and an override that only swaps the texture keeps the
 * material's palette. The palettes' colors are read with vanilla's own {@link Palette#load} (what
 * {@code PalettedTextureManager} loads), then blended per index in OKLab.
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
	private static final Map<Identifier, Optional<TrimPalette>> PALETTES = new HashMap<>();
	private static final Set<Identifier> LOGGED = new HashSet<>();
	private static RegistryAccess memoRegistries;
	private static OverrideAssets overrideAssets;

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
		if (registries != memoRegistries) {
			MEMO.clear();
			memoRegistries = registries;
		}
		MemoKey key = new MemoKey(composition, equipmentAssetId);
		Optional<TrimPalette> cached = MEMO.get(key);
		if (cached != null) {
			return cached;
		}
		HolderLookup.RegistryLookup<TrimMaterial> materials = registries.lookupOrThrow(Registries.TRIM_MATERIAL);
		List<EquipmentClientInfo.TrimOverride> overrides = equipmentAssetId
			.map(id -> overrideAssets().get(ResourceKey.create(EquipmentAssets.ROOT_ID, id)).trimOverrides())
			.orElse(List.of());
		ResourceManager resources = minecraft.getResourceManager();
		Optional<TrimPalette> result = resolve(composition,
			material -> materials.get(material).map(h -> h.value().paletteId()),
			overrides,
			paletteId -> PALETTES.computeIfAbsent(paletteId, id -> readPalette(resources, id)));
		if (MEMO.size() >= MAX_ENTRIES) {
			MEMO.clear(); // compositions are unbounded in theory; a full rebuild is cheap
		}
		MEMO.put(key, result);
		return result;
	}

	/** A resource palette's colors by id ({@code textures/palettes/<id>.png}), memoized; empty if unreadable. */
	public static synchronized Optional<TrimPalette> palette(Identifier paletteId) {
		ResourceManager resources = Minecraft.getInstance().getResourceManager();
		return PALETTES.computeIfAbsent(paletteId, id -> readPalette(resources, id));
	}

	/** Drops every memoized palette (resource reload). */
	public static synchronized void clear() {
		MEMO.clear();
		PALETTES.clear();
		LOGGED.clear();
	}

	/**
	 * Our own copy of the equipment assets ({@code assets/<ns>/equipment/*.json}), loaded by the same vanilla
	 * class: vanilla's instance is private to the entity renderers and has no public accessor. Register it as a
	 * client reload listener; it clears the memo whenever it reloads.
	 */
	public static synchronized EquipmentAssetManager overrideAssets() {
		if (overrideAssets == null) {
			overrideAssets = new OverrideAssets();
		}
		return overrideAssets;
	}

	private static final class OverrideAssets extends EquipmentAssetManager {
		@Override
		protected void apply(Map<Identifier, EquipmentClientInfo> assets, ResourceManager manager, ProfilerFiller profiler) {
			super.apply(assets, manager, profiler);
			clear();
		}
	}

	/** Vanilla's palette loader on {@code textures/palettes/<id>.png}; empty (logged once) if missing or not 8 colors. */
	private static Optional<TrimPalette> readPalette(ResourceManager resources, Identifier paletteId) {
		try {
			return Optional.of(PixelImage.toTrimPalette(Palette.load(resources.getResourceOrThrow(Palette.ID_CONVERTER.idToFile(paletteId)))));
		} catch (IOException | RuntimeException e) {
			if (LOGGED.add(paletteId)) {
				TrimsGalore.LOGGER.warn("Cannot read trim palette {} for a dust blend; skipping that material", paletteId, e);
			}
			return Optional.empty();
		}
	}

	// ---- pure logic (unit-tested) -------------------------------------------------------------------------

	/**
	 * Resolves each material to a palette (registry palette id, then the asset's material-only override), reads
	 * its colors and blends them by weight. Keys whose material or palette is missing are skipped and the rest
	 * renormalized; empty if nothing resolves.
	 */
	public static Optional<TrimPalette> resolve(
		DustComposition composition,
		Function<ResourceKey<TrimMaterial>, Optional<Identifier>> materialPalette,
		List<EquipmentClientInfo.TrimOverride> overrides,
		Function<Identifier, Optional<TrimPalette>> paletteColors
	) {
		List<Weighted> parts = new ArrayList<>();
		for (Map.Entry<ResourceKey<TrimMaterial>, Integer> e : composition.weights().entrySet()) {
			materialPalette.apply(e.getKey())
				.map(paletteId -> paletteFor(e.getKey(), paletteId, overrides))
				.flatMap(paletteColors)
				.ifPresent(palette -> parts.add(new Weighted(palette, e.getValue())));
		}
		return parts.isEmpty() ? Optional.empty() : Optional.of(blend(parts));
	}

	/**
	 * The palette id {@code material} uses on an asset: the first override whose predicate names only that
	 * material (no pattern) and carries a palette; else {@code materialPalette}. Mirrors vanilla's first-match
	 * rule ({@code TrimTextureKey}) restricted to material-only predicates.
	 */
	public static Identifier paletteFor(ResourceKey<TrimMaterial> material, Identifier materialPalette,
		List<EquipmentClientInfo.TrimOverride> overrides) {
		for (EquipmentClientInfo.TrimOverride override : overrides) {
			EquipmentClientInfo.TrimPredicate predicate = override.predicate();
			if (predicate.pattern().isEmpty() && predicate.material().filter(material::equals).isPresent()) {
				return override.paletteId().orElse(materialPalette);
			}
		}
		return materialPalette;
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
				double[] lab = linearToOklab(SRGB_TO_LINEAR[(c >> 16) & 0xFF], SRGB_TO_LINEAR[(c >> 8) & 0xFF], SRGB_TO_LINEAR[c & 0xFF]);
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

	private static final double[] SRGB_TO_LINEAR = new double[256];

	static {
		for (int i = 0; i < 256; i++) {
			SRGB_TO_LINEAR[i] = srgbToLinear(i);
		}
	}

	/** sRGB 0-255 to linear light 0-1 (IEC 61966-2-1). */
	public static double srgbToLinear(int value) {
		double c = value / 255.0;
		return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
	}

	/** Linear sRGB (0-1 each) to OKLab {L, a, b} (Bjorn Ottosson's matrices). */
	public static double[] linearToOklab(double r, double g, double b) {
		double l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b);
		double m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b);
		double s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
		return new double[] {
			0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
			1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
			0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s};
	}

	/** OKLab to linear sRGB {r, g, b}, each clamped to [0, 1] (out-of-gamut mixes are clipped). */
	public static double[] oklabToLinear(double lightness, double a, double b) {
		double l = lightness + 0.3963377774 * a + 0.2158037573 * b;
		double m = lightness - 0.1055613458 * a - 0.0638541728 * b;
		double s = lightness - 0.0894841775 * a - 1.2914855480 * b;
		l = l * l * l;
		m = m * m * m;
		s = s * s * s;
		return new double[] {
			clamp01(4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s),
			clamp01(-1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s),
			clamp01(-0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s)};
	}

	private static double clamp01(double v) {
		return Math.max(0.0, Math.min(1.0, v));
	}

	/** Linear light 0-1 to sRGB 0-255, rounded and clamped. */
	public static int linearToSrgb(double linear) {
		double c = linear <= 0.0031308 ? linear * 12.92 : 1.055 * Math.pow(linear, 1 / 2.4) - 0.055;
		return channel(Math.round(c * 255.0));
	}

	private static int channel(long value) {
		return (int) Math.max(0, Math.min(255, value));
	}
}
