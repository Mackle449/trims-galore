package io.github.mackle449.trimsgalore.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.model.TrimmingDustItemModel;
import io.github.mackle449.trimsgalore.client.render.echoing.EchoBlooms;
import io.github.mackle449.trimsgalore.client.render.echoing.EchoingAnimation;
import io.github.mackle449.trimsgalore.client.render.echoing.EchoingShading;
import io.github.mackle449.trimsgalore.client.render.lava.LavaAnimation;
import io.github.mackle449.trimsgalore.client.render.slime.SlimeShading;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.client.render.lava.LavaShading;
import io.github.mackle449.trimsgalore.client.render.design.DesignTextureCache;
import io.github.mackle449.trimsgalore.client.render.overlay.OverlayMask;
import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.metadata.texture.PaletteMetadataSection;
import net.minecraft.client.resources.palette.Palette;
import net.minecraft.client.resources.palette.PalettedTextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * LRU cache of runtime trim textures: custom ({@code PaletteSource.Colors}) palettes, dust icons, style overlay
 * frames ({@link OverlayKey}), magmatic lava frames ({@link LavaKey}) Echoing frames ({@link EchoKey}) and Slime frames ({@link SlimeKey}). Vanilla's {@link PalettedTextureManager} only knows resource-pack palettes and never
 * frees atlas slots, so each gets one {@link DynamicTexture}, released on eviction or {@link #clear()}.
 *
 * <p>Bounded in bytes ({@code width * height * 4} per texture, {@link #DEFAULT_MAX_BYTES} in total), because
 * animated overlays add one texture per frame. Overlay frames are white with alpha = the mask's intensity, so they
 * are palette-independent and keyed only by (base texture, mask incl. params, frame).
 *
 * <p>Render thread only. Base image/palette are resolved the way vanilla does: the base texture at
 * {@code textures/<id>.png} with its {@code .mcmeta} palette section naming the base palette under
 * {@code textures/palettes/}. Textures without that section (the item-icon trims, which vanilla palettes via
 * the items atlas {@code paletted_permutations} source keyed on {@code trim_base}) use
 * {@link ArmorTrimTextures#BASE_PALETTE}.
 *
 * <p>Texture ids come from a bounded {@link IdPool} and are reused after eviction (see {@link IdPool} for why).
 * Render types resolve their texture by id at draw time, so a reused id simply shows the new texture.
 */
public final class CustomTrimTextureCache {
	/** Total texture memory the cache keeps: 32 MiB. */
	public static final long DEFAULT_MAX_BYTES = 32L << 20;

	/** What a cached texture is: a trim (base palette remapped) or a trimming-dust icon (shades ranked onto the palette). */
	public enum Kind {
		TRIM, DUST_ICON
	}

	/** Anything the cache can build a texture for; every key names the base texture it is derived from. */
	public sealed interface TextureKey permits Key, OverlayKey, LavaKey, EchoKey, EchoPassiveKey, SlimeKey {
		Identifier baseTexture();
	}

	public record Key(Identifier baseTexture, TrimPalette palette, Kind kind) implements TextureKey {
		public Key(Identifier baseTexture, TrimPalette palette) {
			this(baseTexture, palette, Kind.TRIM);
		}
	}

	/**
	 * One overlay frame over {@code baseTexture}: white, alpha = {@code mask}'s intensity for {@code frame} over
	 * the base's trim pixels. Keyed by the mask's own equality (value equality for records, as {@code TwinklingMask}).
	 * {@code frame} is a step that grows without bound; only a few recent steps per (base, mask) stay cached.
	 */
	public record OverlayKey(Identifier baseTexture, OverlayMask mask, long frame) implements TextureKey {
	}

	/**
	 * One frame of a magmatic or gateway trim: {@code baseTexture} (its alpha says which pixels are trim) recolored from
	 * the animation by {@link LavaShading#recolor} over {@code range}. Keyed by the animation instance (one per source per
	 * reload). Unlike overlay frames these are palette-specific, full textures.
	 */
	public record LavaKey(Identifier baseTexture, TrimPalette palette, LavaShading.Range range, LavaAnimation animation, int frame)
		implements TextureKey {
	}

	/**
	 * One frame of an Echoing trim over {@code baseTexture}'s trim pixels: the lit base ({@code glow} false: the sculk
	 * ranks mapped onto {@code palette}, base alpha kept) or the shared full-bright speck overlay ({@code glow} true:
	 * color and alpha from {@link EchoingShading#overlay} with no bloom). Special trims pass the sculk's own palette.
	 */
	public record EchoKey(Identifier baseTexture, TrimPalette palette, EchoingAnimation animation, int frame, boolean glow)
		implements TextureKey {
	}

	/**
	 * The shared Echoing overlay of one passive echo group ({@code group} 0..3) at whole tick {@code tick}: specks plus
	 * the group's passive echoes, for every wearer of that group with no trigger of its own. {@code frame} is the sculk
	 * frame at that tick.
	 */
	public record EchoPassiveKey(Identifier baseTexture, TrimPalette palette, EchoingAnimation animation, int frame, int group, long tick,
		EchoBlooms.Timing timing) implements TextureKey {
	}

	/**
	 * One frame of a Slime trim: {@code baseTexture} (a trim texture, or the dust icon with {@code kind} DUST_ICON)
	 * recolored by {@link SlimeShading#paint} at the tick step {@code phase} (0..period-1) with {@code palette}
	 * (a special trim's preset palette and settings). The effect's numbers are part of the key.
	 */
	public record SlimeKey(Identifier baseTexture, TrimPalette palette, StyleEffect.Slime effect, int phase, Kind kind)
		implements TextureKey {
	}

	/** A base texture's per-pixel alpha (row-major); 0 = not trim. */
	private record OverlayStream(Identifier baseTexture, OverlayMask mask) {
	}

	/** Overlay steps (half a tick each) kept per base and mask: a few ticks of slack for clock jitter and wearers. */
	public static final int LIVE_OVERLAY_STEPS = 6;

	/** Slime steps (one per tick) kept per stream (same base, palette, effect, kind): a few ticks of slack, not a period. */
	public static final int LIVE_SLIME_STEPS = 4;

	public record AlphaMask(int width, int height, int[] alpha) {
	}

	/**
	 * Full-texture handle (identity UVs): what step 3's mixin returns where vanilla returns a Handle.
	 * The backing texture is released when the entry is evicted or the cache is cleared, so never retain
	 * an Entry across frames or resource reloads; call {@link CustomTrimTextureCache#getOrBuild} each time.
	 */
	public record Entry(Identifier textureLocation, long bytes) implements PalettedTextureManager.Handle {
		@Override
		public float getU(float u) {
			return u;
		}

		@Override
		public float getV(float v) {
			return v;
		}
	}

	private final TextureManager textureManager;
	private final LruCache<TextureKey, Entry> cache;
	/** Base textures' alpha channels (one per base: a handful, a few KiB each), for building overlay frames. */
	private final Map<Identifier, Optional<AlphaMask>> trimAlpha = new HashMap<>();
	/** Own-shade index per texel of a base texture (twinkling color under), bounded like the other caches. */
	private static final int MAX_SHADE_INDEX_TEXTURES = 96;
	private final Map<Identifier, int[]> shadeIndexCache = new java.util.LinkedHashMap<>(16, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Identifier, int[]> eldest) {
			return size() > MAX_SHADE_INDEX_TEXTURES;
		}
	};
	/** Overlay steps held per (base, mask) stream, least recently used first (see {@link #trimOverlaySteps}). */
	private final Map<OverlayStream, Set<Long>> overlaySteps = new HashMap<>();
	/** Slime steps held per stream (the key with phase 0), least recently used first (see {@link #trimSlimeSteps}). */
	private final Map<SlimeKey, Set<Integer>> slimeSteps = new HashMap<>();
	private final IdPool ids = new IdPool();
	private final Map<Identifier, Integer> slots = new HashMap<>();
	private final List<Consumer<Identifier>> releaseListeners = new ArrayList<>();

	public CustomTrimTextureCache(TextureManager textureManager, long maxBytes) {
		this.textureManager = textureManager;
		this.cache = new LruCache<>(maxBytes, Entry::bytes, this::release);
	}

	public CustomTrimTextureCache(TextureManager textureManager) {
		this(textureManager, DEFAULT_MAX_BYTES);
	}

	/**
	 * Returns the cached entry, building it on first use; empty if the base texture/palette can't be loaded
	 * (the failure is logged once and remembered until {@link #clear()}). The entry may be closed by a later
	 * eviction or {@link #clear()}: use it immediately and do not keep it across frames or reloads.
	 */
	public Optional<Entry> getOrBuild(ResourceManager resources, Identifier baseTexture, TrimPalette palette) {
		return getOrBuild(resources, new Key(baseTexture, palette));
	}

	/** As {@link #getOrBuild(ResourceManager, Identifier, TrimPalette)} for an explicit key (trim, dust icon or overlay frame). */
	public Optional<Entry> getOrBuild(ResourceManager resources, TextureKey key) {
		Entry entry = cache.getOrCreate(key, k -> build(resources, k));
		if (entry != null && key instanceof OverlayKey overlay) {
			trimOverlaySteps(overlay);
		} else if (entry != null && key instanceof SlimeKey slime) {
			trimSlimeSteps(slime);
		}
		return Optional.ofNullable(entry);
	}

	/**
	 * Overlay steps never repeat, so they would fill the whole byte budget and push out the trim textures: per
	 * (base, mask) only the {@link #LIVE_OVERLAY_STEPS} most recently used steps stay cached (the current one is the
	 * most recent, so it is never the one dropped).
	 */
	private void trimOverlaySteps(OverlayKey used) {
		Set<Long> steps = overlaySteps.computeIfAbsent(new OverlayStream(used.baseTexture(), used.mask()), s -> new LinkedHashSet<>());
		steps.remove(used.frame());
		steps.add(used.frame()); // most recently used last
		Iterator<Long> eldest = steps.iterator();
		while (steps.size() > LIVE_OVERLAY_STEPS) {
			cache.remove(new OverlayKey(used.baseTexture(), used.mask(), eldest.next()));
			eldest.remove();
		}
	}

	/** Slime steps cycle through a whole period: per stream only the {@link #LIVE_SLIME_STEPS} most recently used stay cached. */
	private void trimSlimeSteps(SlimeKey used) {
		Set<Integer> steps = slimeSteps.computeIfAbsent(
			new SlimeKey(used.baseTexture(), used.palette(), used.effect(), 0, used.kind()), s -> new LinkedHashSet<>());
		steps.remove(used.phase());
		steps.add(used.phase()); // most recently used last
		Iterator<Integer> eldest = steps.iterator();
		while (steps.size() > LIVE_SLIME_STEPS) {
			cache.remove(new SlimeKey(used.baseTexture(), used.palette(), used.effect(), eldest.next(), used.kind()));
			eldest.remove();
		}
	}

	/** The base texture's alpha channel (memoized until {@link #clear()}); empty if it can't be read. */
	public Optional<AlphaMask> trimAlpha(ResourceManager resources, Identifier baseTexture) {
		if (DesignTextureCache.shared().pixels(baseTexture).isPresent()) {
			return readAlpha(resources, baseTexture); // generated bases are not memoized (their ids come and go)
		}
		Optional<AlphaMask> known = trimAlpha.get(baseTexture);
		if (known == null) {
			known = readAlpha(resources, baseTexture);
			trimAlpha.put(baseTexture, known);
		}
		return known;
	}

	/** Called with an entry's texture id after its texture is released (eviction or {@link #clear()}). */
	public void addReleaseListener(Consumer<Identifier> listener) {
		releaseListeners.add(listener);
	}

	public int size() {
		return cache.size();
	}

	/** Bytes of texture memory held now ({@code width * height * 4} per texture); at most {@link #maxBytes()}. */
	public long bytes() {
		return cache.weight();
	}

	public long maxBytes() {
		return cache.maxWeight();
	}

	/** Texture ids currently handed out (one per live entry; 0 after {@link #clear()}). */
	public int liveTextureIds() {
		return ids.inUse();
	}

	/** Releases every texture (called on resource reload). */
	public void clear() {
		overlaySteps.clear();
		slimeSteps.clear();
		cache.clear();
		trimAlpha.clear();
		shadeIndexCache.clear();
	}

	private void release(Entry entry) {
		Identifier id = entry.textureLocation();
		textureManager.release(id);
		Integer slot = slots.remove(id);
		if (slot != null) {
			ids.release(slot);
		}
		for (Consumer<Identifier> listener : releaseListeners) {
			listener.accept(id);
		}
	}

	private static NativeImage remapDustIcon(NativeImage source, TrimPalette palette) {
		int[] out = DustIconMapper.remap(source.getPixels(), palette);
		NativeImage copy = new NativeImage(source.getWidth(), source.getHeight(), false);
		for (int y = 0; y < copy.getHeight(); y++) {
			for (int x = 0; x < copy.getWidth(); x++) {
				copy.setPixel(x, y, out[y * copy.getWidth() + x]);
			}
		}
		return copy;
	}

	private static Identifier file(Identifier baseTexture) {
		return baseTexture.withPath(p -> "textures/" + p + ".png");
	}

	/** A drawn design's generated base (see {@link DesignTextureCache}) as an image, or empty for a resource texture. */
	private static Optional<NativeImage> generatedBase(Identifier baseTexture) {
		return DesignTextureCache.shared().pixels(baseTexture).map(pixels -> {
			NativeImage image = new NativeImage(Cells.WIDTH, Cells.HEIGHT, false);
			for (int i = 0; i < pixels.length; i++) {
				image.setPixel(i % Cells.WIDTH, i / Cells.WIDTH, pixels[i]);
			}
			return image;
		});
	}

	private static Optional<AlphaMask> readAlpha(ResourceManager resources, Identifier baseTexture) {
		try (NativeImage image = openBase(resources, baseTexture)) {
			int width = image.getWidth();
			int height = image.getHeight();
			int[] alpha = new int[width * height];
			for (int y = 0; y < height; y++) {
				for (int x = 0; x < width; x++) {
					alpha[y * width + x] = image.getPixel(x, y) >>> 24;
				}
			}
			return Optional.of(new AlphaMask(width, height, alpha));
		} catch (IOException | RuntimeException e) {
			TrimsGalore.LOGGER.error("Failed to read trim texture {} for overlays", baseTexture, e);
			return Optional.empty();
		}
	}

	private static NativeImage openBase(ResourceManager resources, Identifier baseTexture) throws IOException {
		Optional<NativeImage> generated = generatedBase(baseTexture);
		if (generated.isPresent()) {
			return generated.get();
		}
		try (InputStream in = resources.getResourceOrThrow(file(baseTexture)).open()) {
			return NativeImage.read(in);
		}
	}

	/** White (or the mask's own colors) pixels with alpha = the mask's intensity for one frame (only trim pixels can be non-zero). */
	private NativeImage overlayFrame(ResourceManager resources, AlphaMask base, Identifier baseTexture, OverlayMask mask, long frame)
		throws IOException {
		int[] alpha = new int[base.alpha().length];
		mask.fill(frame, base.width(), base.height(), base.alpha(), alpha);
		int[] rgb = new int[alpha.length];
		java.util.Arrays.fill(rgb, 0xFFFFFF);
		if (mask.needsShadeIndices()) {
			mask.fillColors(frame, base.width(), base.height(), shadeIndices(resources, baseTexture, base), rgb);
		} else if (mask.colored()) {
			mask.fillColors(frame, base.width(), base.height(), rgb);
		}
		NativeImage image = new NativeImage(base.width(), base.height(), false);
		for (int y = 0; y < base.height(); y++) {
			for (int x = 0; x < base.width(); x++) {
				int i = y * base.width() + x;
				int a = base.alpha()[i] == 0 ? 0 : Math.clamp(alpha[i], 0, 255);
				image.setPixel(x, y, (a << 24) | (rgb[i] & 0xFFFFFF));
			}
		}
		return image;
	}

	/**
	 * Each texel's own palette shade (0-7, row-major) of a trim base texture: the base mapped to a palette whose shade i is
	 * the color {@code 0xFF0000 + i}, so the shade is the blue channel (a texel outside the base palette reads shade 0).
	 */
	private int[] shadeIndices(ResourceManager resources, Identifier baseTexture, AlphaMask base) throws IOException {
		int[] known = shadeIndexCache.get(baseTexture);
		if (known != null) {
			return known;
		}
		int[] marks = new int[TrimPalette.SIZE];
		// The dust icon is not drawn in a key palette: its shades are luminance ranks (the DUST_ICON remap).
		Kind kind = TrimmingDustItemModel.SOURCE_TEXTURE.equals(baseTexture) ? Kind.DUST_ICON : Kind.TRIM;
		for (int i = 0; i < marks.length; i++) {
			marks[i] = 0xFF000000 | 0xFF0000 | i;
		}
		int[] out = new int[base.width() * base.height()];
		try (NativeImage image = paletted(resources, new Key(baseTexture, TrimPalette.of(marks), kind))) {
			for (int y = 0; y < base.height(); y++) {
				for (int x = 0; x < base.width(); x++) {
					int argb = image.getPixel(x, y);
					out[y * base.width() + x] = (argb & 0xFFFF00) == 0xFF0000 ? argb & 0xFF : 0;
				}
			}
		}
		shadeIndexCache.put(baseTexture, out);
		return out;
	}

	/** A magmatic frame: the base alpha (the trim pixels) recolored from the lava animation. */
	private static NativeImage lavaFrame(AlphaMask base, LavaKey key) {
		int[] argb = new int[base.alpha().length];
		for (int i = 0; i < argb.length; i++) {
			argb[i] = base.alpha()[i] << 24;
		}
		int[] out = LavaShading.recolor(argb, base.width(), base.height(), key.palette(), key.range(), key.animation(), key.frame());
		NativeImage image = new NativeImage(base.width(), base.height(), false);
		for (int y = 0; y < base.height(); y++) {
			for (int x = 0; x < base.width(); x++) {
				image.setPixel(x, y, out[y * base.width() + x]);
			}
		}
		return image;
	}

	/** An Echoing frame (lit base or speck overlay) over the base alpha. */
	private static NativeImage echoFrame(AlphaMask base, EchoKey key) {
		EchoingShading.Shades shades = EchoingShading.shades(key.palette());
		int[] out = key.glow()
			? EchoingShading.paintOverlay(base.alpha(), base.width(), base.height(), shades, key.animation(), key.frame(), null)
			: EchoingShading.paintBase(base.alpha(), base.width(), base.height(), shades, key.animation(), key.frame());
		return image(base.width(), base.height(), out);
	}

	/** A passive group frame: specks plus that group's passive echoes at the key's tick. */
	private static NativeImage echoPassiveFrame(AlphaMask base, EchoPassiveKey key) {
		int w = base.width();
		int h = base.height();
		java.util.List<EchoBlooms.Bloom> passive = EchoBlooms.passive(key.group(), key.tick(), key.timing());
		int[] out = EchoingShading.paintOverlay(base.alpha(), w, h, EchoingShading.shades(key.palette()), key.animation(), key.frame(),
			(x, y) -> EchoBlooms.field(passive, x, y, w, h, key.tick(), key.timing()), key.timing().bloomShade());
		return image(w, h, out);
	}

	/** A Slime frame: each texel's own shade (base palette index, or dust-icon rank) mixed into the scrolling gradient. */
	private static NativeImage slimeFrame(ResourceManager resources, SlimeKey key) throws IOException {
		Identifier basePaletteId = ArmorTrimTextures.BASE_PALETTE;
		NativeImage base;
		Optional<NativeImage> generated = generatedBase(key.baseTexture());
		if (generated.isPresent()) {
			base = generated.get();
		} else {
			Resource resource = resources.getResourceOrThrow(file(key.baseTexture()));
			try (InputStream in = resource.open()) {
				base = NativeImage.read(in);
			}
			basePaletteId = resource.metadata().getSection(PaletteMetadataSection.TYPE)
				.map(PaletteMetadataSection::basePalette).orElse(basePaletteId);
		}
		try (base) {
			int[] argb = base.getPixels();
			int[] shades;
			if (key.kind() == Kind.DUST_ICON) {
				shades = SlimeShading.dustShades(argb);
			} else {
				Palette basePalette = Palette.load(resources.getResourceOrThrow(Palette.ID_CONVERTER.idToFile(basePaletteId)));
				int[] colors = new int[basePalette.size()];
				for (int i = 0; i < colors.length; i++) {
					colors[i] = basePalette.get(i);
				}
				shades = SlimeShading.trimShades(argb, colors);
			}
			return image(base.getWidth(), base.getHeight(),
				SlimeShading.paint(argb, shades, base.getWidth(), base.getHeight(), key.palette(), key.effect(), key.phase()));
		}
	}

	/** A new image holding row-major ARGB {@code pixels}. */
	public static NativeImage image(int width, int height, int[] pixels) {
		NativeImage image = new NativeImage(width, height, false);
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				image.setPixel(x, y, pixels[y * width + x]);
			}
		}
		return image;
	}

	/** The texture for a trim or dust icon key: the base image recolored with the key's palette. */
	private static NativeImage paletted(ResourceManager resources, Key key) throws IOException {
		Optional<NativeImage> generated = generatedBase(key.baseTexture());
		if (generated.isPresent()) {
			// A design's base is in the plain trim_base grayscale (the vanilla base palette).
			try (NativeImage base = generated.get()) {
				Palette basePalette = Palette.load(resources.getResourceOrThrow(Palette.ID_CONVERTER.idToFile(ArmorTrimTextures.BASE_PALETTE)));
				return base.mappedCopy(TrimPixelMapper.mapping(basePalette, key.palette()));
			}
		}
		Identifier file = file(key.baseTexture());
		Resource resource = resources.getResourceOrThrow(file);
		try (InputStream in = resource.open(); NativeImage base = NativeImage.read(in)) {
			if (key.kind() == Kind.DUST_ICON) {
				return remapDustIcon(base, key.palette());
			}
			Identifier basePaletteId = resource.metadata().getSection(PaletteMetadataSection.TYPE)
				.map(PaletteMetadataSection::basePalette)
				.orElse(ArmorTrimTextures.BASE_PALETTE);
			Identifier paletteFile = Palette.ID_CONVERTER.idToFile(basePaletteId);
			Palette basePalette = Palette.load(resources.getResourceOrThrow(paletteFile));
			return base.mappedCopy(TrimPixelMapper.mapping(basePalette, key.palette()));
		}
	}

	private Entry build(ResourceManager resources, TextureKey textureKey) {
		Identifier file = file(textureKey.baseTexture());
		try {
			NativeImage mapped;
			if (textureKey instanceof OverlayKey overlay) {
				Optional<AlphaMask> base = trimAlpha(resources, overlay.baseTexture());
				if (base.isEmpty()) {
					return null;
				}
				mapped = overlayFrame(resources, base.get(), overlay.baseTexture(), overlay.mask(), overlay.frame());
			} else if (textureKey instanceof LavaKey lava) {
				Optional<AlphaMask> base = trimAlpha(resources, lava.baseTexture());
				if (base.isEmpty()) {
					return null;
				}
				mapped = lavaFrame(base.get(), lava);
			} else if (textureKey instanceof EchoKey echo) {
				Optional<AlphaMask> base = trimAlpha(resources, echo.baseTexture());
				if (base.isEmpty()) {
					return null;
				}
				mapped = echoFrame(base.get(), echo);
			} else if (textureKey instanceof EchoPassiveKey passive) {
				Optional<AlphaMask> base = trimAlpha(resources, passive.baseTexture());
				if (base.isEmpty()) {
					return null;
				}
				mapped = echoPassiveFrame(base.get(), passive);
			} else if (textureKey instanceof SlimeKey slime) {
				mapped = slimeFrame(resources, slime);
			} else {
				mapped = paletted(resources, (Key) textureKey);
			}
			long bytes = (long) mapped.getWidth() * mapped.getHeight() * 4;
			int slot = ids.acquire();
			Identifier id = TrimsGalore.id("custom_trim/" + slot);
			NativeImage handOver = mapped; // ownership passes to the texture once constructed
			DynamicTexture texture;
			try {
				texture = new DynamicTexture(id::toString, handOver);
			} catch (RuntimeException e) {
				handOver.close();
				ids.release(slot);
				throw e;
			}
			try {
				textureManager.register(id, texture);
			} catch (RuntimeException e) {
				texture.close();
				ids.release(slot);
				throw e;
			}
			slots.put(id, slot);
			return new Entry(id, bytes);
		} catch (IOException | RuntimeException e) {
			TrimsGalore.LOGGER.error("Failed to build custom trim texture for {}", file, e);
			return null;
		}
	}
}
