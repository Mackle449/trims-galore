package io.github.mackle449.trimsgalore.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
 * LRU cache of runtime trim textures for custom ({@code PaletteSource.Colors}) palettes. Vanilla's
 * {@link PalettedTextureManager} only knows resource-pack palettes and never frees atlas slots, so custom
 * palettes get one {@link DynamicTexture} each, released on eviction or {@link #clear()}.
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
	public static final int DEFAULT_MAX_ENTRIES = 256;

	/** What a cached texture is: a trim (base palette remapped) or a trimming-dust icon (shades ranked onto the palette). */
	public enum Kind {
		TRIM, DUST_ICON
	}

	public record Key(Identifier baseTexture, TrimPalette palette, Kind kind) {
		public Key(Identifier baseTexture, TrimPalette palette) {
			this(baseTexture, palette, Kind.TRIM);
		}
	}

	/**
	 * Full-texture handle (identity UVs): what step 3's mixin returns where vanilla returns a Handle.
	 * The backing texture is released when the entry is evicted or the cache is cleared, so never retain
	 * an Entry across frames or resource reloads; call {@link CustomTrimTextureCache#getOrBuild} each time.
	 */
	public record Entry(Identifier textureLocation) implements PalettedTextureManager.Handle {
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
	private final LruCache<Key, Entry> cache;
	private final IdPool ids = new IdPool();
	private final Map<Identifier, Integer> slots = new HashMap<>();
	private final List<Consumer<Identifier>> releaseListeners = new ArrayList<>();

	public CustomTrimTextureCache(TextureManager textureManager, int maxEntries) {
		this.textureManager = textureManager;
		this.cache = new LruCache<>(maxEntries, this::release);
	}

	public CustomTrimTextureCache(TextureManager textureManager) {
		this(textureManager, DEFAULT_MAX_ENTRIES);
	}

	/**
	 * Returns the cached entry, building it on first use; empty if the base texture/palette can't be loaded
	 * (the failure is logged once and remembered until {@link #clear()}). The entry may be closed by a later
	 * eviction or {@link #clear()}: use it immediately and do not keep it across frames or reloads.
	 */
	public Optional<Entry> getOrBuild(ResourceManager resources, Identifier baseTexture, TrimPalette palette) {
		return getOrBuild(resources, new Key(baseTexture, palette));
	}

	/** As {@link #getOrBuild(ResourceManager, Identifier, TrimPalette)} for an explicit key (trim or dust icon). */
	public Optional<Entry> getOrBuild(ResourceManager resources, Key key) {
		return Optional.ofNullable(cache.getOrCreate(key, k -> build(resources, k)));
	}

	/** Called with an entry's texture id after its texture is released (eviction or {@link #clear()}). */
	public void addReleaseListener(Consumer<Identifier> listener) {
		releaseListeners.add(listener);
	}

	public int size() {
		return cache.size();
	}

	/** Releases every texture (called on resource reload). */
	public void clear() {
		cache.clear();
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

	private Entry build(ResourceManager resources, Key key) {
		Identifier file = key.baseTexture().withPath(p -> "textures/" + p + ".png");
		try {
			Resource resource = resources.getResourceOrThrow(file);
			NativeImage mapped = null;
			try (InputStream in = resource.open(); NativeImage base = NativeImage.read(in)) {
				if (key.kind() == Kind.DUST_ICON) {
					mapped = remapDustIcon(base, key.palette());
				} else {
					Identifier basePaletteId = resource.metadata().getSection(PaletteMetadataSection.TYPE)
						.map(PaletteMetadataSection::basePalette)
						.orElse(ArmorTrimTextures.BASE_PALETTE);
					Identifier paletteFile = Palette.ID_CONVERTER.idToFile(basePaletteId);
					Palette basePalette = Palette.load(resources.getResourceOrThrow(paletteFile));
					mapped = base.mappedCopy(TrimPixelMapper.mapping(basePalette, key.palette()));
				}
			}
			int slot = ids.acquire();
			Identifier id = TrimsGalore.id("custom_trim/" + slot);
			NativeImage handOver = mapped;
			mapped = null; // ownership passes to the texture once constructed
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
			return new Entry(id);
		} catch (IOException | RuntimeException e) {
			TrimsGalore.LOGGER.error("Failed to build custom trim texture for {}", file, e);
			return null;
		}
	}
}
