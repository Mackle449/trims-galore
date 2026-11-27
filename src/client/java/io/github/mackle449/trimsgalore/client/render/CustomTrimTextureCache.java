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
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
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
 * frees atlas slots, so each gets one {@link DynamicTexture}, retired on eviction or {@link #clear()} and released by
 * the next {@link #releaseRetired()}: a draw submitted earlier in the frame still names its id, so a texture is never
 * closed, nor its id reused, until the frame is over.
 *
 * <p>Bounded in bytes ({@code width * height * 4} per texture, {@link #DEFAULT_MAX_BYTES} in total), because
 * animated trims add one texture per frame. Overlay masks never repeat, so they get one texture per (base texture,
 * mask incl. params) instead, repainted in place when the step changes. Overlay frames are white with alpha = the
 * mask's intensity unless the mask carries its own colors.
 *
 * <p>A failed build is retried after {@link LruCache#RETRY_NANOS} (and logged once per base texture until
 * {@link #clear()}).
 *
 * <p>Render thread only. Base image/palette are resolved the way vanilla does: the base texture at
 * {@code textures/<id>.png} with its {@code .mcmeta} palette section naming the base palette under
 * {@code textures/palettes/}. Textures without that section (the item-icon trims, which vanilla palettes via
 * the items atlas {@code paletted_permutations} source keyed on {@code trim_base}) use
 * {@link ArmorTrimTextures#BASE_PALETTE}.
 *
 * <p>Texture ids come from a bounded {@link IdPool} and are reused once released (see {@link IdPool} for why).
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
	 * {@code frame} is a step that grows without bound; every step of one (base, mask) shares one texture, which holds
	 * the step asked for last.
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

	/** Slime steps (one per tick) kept per stream (same base, palette, effect, kind): a few ticks of slack, not a period. */
	public static final int LIVE_SLIME_STEPS = 4;
	/** Slime streams whose steps are tracked; the least recently drawn one beyond this drops its textures. */
	private static final int MAX_SLIME_STREAMS = 256;
	/** Base textures whose alpha channel is memoized. */
	private static final int MAX_ALPHA_MASKS = 256;
	/** The {@link OverlayKey#frame} of the key an overlay texture is cached under, whatever step it holds. */
	private static final long STREAM_FRAME = 0;

	/** A base texture's per-pixel alpha (row-major); 0 = not trim. */
	public record AlphaMask(int width, int height, int[] alpha) {
	}

	/**
	 * Full-texture handle (identity UVs): what step 3's mixin returns where vanilla returns a Handle.
	 * The backing texture is released soon after the entry is evicted or the cache is cleared, so never retain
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

	/** The GPU side of the cache: registers, repaints and closes its textures. */
	public interface TextureStore {
		/** Registers a new texture holding {@code image}, which it owns from now on (and closes if this throws). */
		void create(Identifier id, NativeImage image);

		/** Rewrites a registered texture in place with row-major ARGB {@code pixels} of its own size and uploads it. */
		void update(Identifier id, int[] pixels);

		/** Unregisters and closes a texture. */
		void release(Identifier id);

		/** The store backed by the game's texture manager. */
		static TextureStore of(TextureManager textureManager) {
			return new TextureStore() {
				@Override
				public void create(Identifier id, NativeImage image) {
					DynamicTexture texture;
					try {
						texture = new DynamicTexture(id::toString, image);
					} catch (RuntimeException e) {
						image.close();
						throw e;
					}
					try {
						textureManager.register(id, texture);
					} catch (RuntimeException e) {
						texture.close();
						throw e;
					}
				}

				@Override
				public void update(Identifier id, int[] pixels) {
					DynamicTexture texture = (DynamicTexture) textureManager.getTexture(id);
					NativeImage image = texture.getPixels();
					int width = image.getWidth();
					for (int i = 0; i < pixels.length; i++) {
						image.setPixel(i % width, i / width, pixels[i]);
					}
					texture.upload();
				}

				@Override
				public void release(Identifier id) {
					textureManager.release(id);
				}
			};
		}
	}

	private final TextureStore textures;
	private final LruCache<TextureKey, Entry> cache;
	/** Base textures' alpha channels (a few KiB each), for building frames; a failed read is retried like a build. */
	private final LruCache<Identifier, AlphaMask> trimAlpha;
	/** The step each overlay texture holds now, by texture id. */
	private final Map<Identifier, Long> paintedSteps = new HashMap<>();
	/** Entries dropped from the cache whose textures and ids wait for {@link #releaseRetired()}. */
	private final List<Entry> retired = new ArrayList<>();
	/** Base textures whose build failure has been logged. */
	private final Set<Identifier> loggedFailures = new HashSet<>();
	private long textureBuilds;
	/** Own-shade index per texel of a base texture (twinkling color under), bounded like the other caches. */
	private static final int MAX_SHADE_INDEX_TEXTURES = 96;
	private final Map<Identifier, int[]> shadeIndexCache = new java.util.LinkedHashMap<>(16, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Identifier, int[]> eldest) {
			return size() > MAX_SHADE_INDEX_TEXTURES;
		}
	};
	/** Slime steps held per stream (the key with phase 0), least recently used first (see {@link #trimSlimeSteps}). */
	private final Map<SlimeKey, Set<Integer>> slimeSteps = new LinkedHashMap<>(16, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<SlimeKey, Set<Integer>> eldest) {
			if (size() <= MAX_SLIME_STREAMS) {
				return false;
			}
			SlimeKey stream = eldest.getKey();
			for (int phase : eldest.getValue()) {
				cache.remove(new SlimeKey(stream.baseTexture(), stream.palette(), stream.effect(), phase, stream.kind()));
			}
			return true;
		}
	};
	private final IdPool ids = new IdPool();
	private final Map<Identifier, Integer> slots = new HashMap<>();
	private final List<Consumer<Identifier>> releaseListeners = new ArrayList<>();

	public CustomTrimTextureCache(TextureManager textureManager, long maxBytes) {
		this(TextureStore.of(textureManager), maxBytes, System::nanoTime);
	}

	/** A cache over any texture store; failed builds retry {@link LruCache#RETRY_NANOS} of {@code clock} later. */
	public CustomTrimTextureCache(TextureStore textures, long maxBytes, LongSupplier clock) {
		this.textures = textures;
		this.cache = new LruCache<>(maxBytes, Entry::bytes, this::retire, clock, LruCache.RETRY_NANOS);
		this.trimAlpha = new LruCache<>(MAX_ALPHA_MASKS, a -> 1L, a -> { }, clock, LruCache.RETRY_NANOS);
	}

	public CustomTrimTextureCache(TextureManager textureManager) {
		this(textureManager, DEFAULT_MAX_BYTES);
	}

	/**
	 * Returns the cached entry, building it on first use; empty if the base texture/palette can't be loaded
	 * (tried again after {@link LruCache#RETRY_NANOS}). A later eviction or {@link #clear()} retires the entry and its
	 * texture closes at the end of that tick: use it immediately and do not keep it across frames or reloads.
	 */
	public Optional<Entry> getOrBuild(ResourceManager resources, Identifier baseTexture, TrimPalette palette) {
		return getOrBuild(resources, new Key(baseTexture, palette));
	}

	/** As {@link #getOrBuild(ResourceManager, Identifier, TrimPalette)} for an explicit key (trim, dust icon or overlay frame). */
	public Optional<Entry> getOrBuild(ResourceManager resources, TextureKey key) {
		if (key instanceof OverlayKey overlay) {
			return Optional.ofNullable(overlayTexture(resources, overlay));
		}
		Entry entry = cache.getOrCreate(key, k -> build(resources, k));
		if (entry != null && key instanceof SlimeKey slime) {
			trimSlimeSteps(slime);
		}
		return Optional.ofNullable(entry);
	}

	/**
	 * Overlay steps never repeat, so a texture per step would mean a GPU texture built and closed up to twice a tick:
	 * instead each (base, mask) keeps one, built on first use and repainted in place when another step is asked for.
	 * A failed repaint keeps the old picture and is not tried again before the next step.
	 */
	private Entry overlayTexture(ResourceManager resources, OverlayKey wanted) {
		OverlayKey stream = new OverlayKey(wanted.baseTexture(), wanted.mask(), STREAM_FRAME);
		Entry entry = cache.getOrCreate(stream, k -> {
			Entry built = build(resources, wanted);
			if (built != null) {
				paintedSteps.put(built.textureLocation(), wanted.frame());
			}
			return built;
		});
		if (entry == null) {
			return null;
		}
		Long painted = paintedSteps.put(entry.textureLocation(), wanted.frame());
		if (painted != null && painted != wanted.frame()) {
			try {
				Optional<AlphaMask> base = trimAlpha(resources, wanted.baseTexture());
				if (base.isPresent()) {
					textures.update(entry.textureLocation(),
						overlayPixels(resources, base.get(), wanted.baseTexture(), wanted.mask(), wanted.frame()));
				}
			} catch (IOException | RuntimeException e) {
				logFailure(wanted.baseTexture(), e);
			}
		}
		return entry;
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

	/** The base texture's alpha channel (memoized); empty if it can't be read (tried again later). */
	public Optional<AlphaMask> trimAlpha(ResourceManager resources, Identifier baseTexture) {
		return Optional.ofNullable(trimAlpha.getOrCreate(baseTexture, base -> readAlpha(resources, base).orElse(null)));
	}

	/** Called with an entry's texture id after its texture is released ({@link #releaseRetired()}). */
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

	/** Texture ids currently handed out: one per live entry, plus retired ones until {@link #releaseRetired()}. */
	public int liveTextureIds() {
		return ids.inUse();
	}

	/** Textures built since the cache was made (in-place overlay repaints are not builds). */
	public long textureBuilds() {
		return textureBuilds;
	}

	/** Retires every texture (called on resource reload). */
	public void clear() {
		slimeSteps.clear();
		cache.clear();
		trimAlpha.clear();
		shadeIndexCache.clear();
		loggedFailures.clear();
	}

	private void retire(Entry entry) {
		paintedSteps.remove(entry.textureLocation());
		retired.add(entry);
	}

	/**
	 * Closes the textures retired since the last call and frees their ids. Only call between frames (the client calls it
	 * at the end of each tick): submits made this frame may still draw a retired id.
	 */
	public void releaseRetired() {
		for (Entry entry : retired) {
			Identifier id = entry.textureLocation();
			textures.release(id);
			Integer slot = slots.remove(id);
			if (slot != null) {
				ids.release(slot);
			}
			for (Consumer<Identifier> listener : releaseListeners) {
				listener.accept(id);
			}
		}
		retired.clear();
	}

	private void logFailure(Identifier baseTexture, Exception e) {
		if (loggedFailures.add(baseTexture)) {
			TrimsGalore.LOGGER.error("Failed to build custom trim texture for {}", file(baseTexture), e);
		} else {
			TrimsGalore.LOGGER.debug("Failed to build custom trim texture for {} again", file(baseTexture), e);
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

	private Optional<AlphaMask> readAlpha(ResourceManager resources, Identifier baseTexture) {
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
			logFailure(baseTexture, e);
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
	private int[] overlayPixels(ResourceManager resources, AlphaMask base, Identifier baseTexture, OverlayMask mask, long frame)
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
		int[] out = new int[alpha.length];
		for (int i = 0; i < out.length; i++) {
			int a = base.alpha()[i] == 0 ? 0 : Math.clamp(alpha[i], 0, 255);
			out[i] = (a << 24) | (rgb[i] & 0xFFFFFF);
		}
		return out;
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
		try {
			NativeImage mapped;
			if (textureKey instanceof OverlayKey overlay) {
				Optional<AlphaMask> base = trimAlpha(resources, overlay.baseTexture());
				if (base.isEmpty()) {
					return null;
				}
				mapped = image(base.get().width(), base.get().height(),
					overlayPixels(resources, base.get(), overlay.baseTexture(), overlay.mask(), overlay.frame()));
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
			try {
				textures.create(id, mapped); // ownership of the image passes to the store
			} catch (RuntimeException e) {
				ids.release(slot);
				throw e;
			}
			slots.put(id, slot);
			textureBuilds++;
			return new Entry(id, bytes);
		} catch (IOException | RuntimeException e) {
			logFailure(textureKey.baseTexture(), e);
			return null;
		}
	}
}
