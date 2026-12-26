package io.github.mackle449.trimsgalore.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.trim.PaletteIds;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;

/**
 * What 1.21.1 keeps in the merged {@code atlases/armor_trims.json} and 26.3 keeps on each file: a trim texture's base
 * palette ({@code palette_key}) and, for materials whose palette sits elsewhere, the palette file of each
 * {@code permutations} suffix. Read once per resource manager, dropped on reload. Render thread only.
 */
public final class TrimAtlas {
	private static final ResourceLocation FILE = ResourceLocation.withDefaultNamespace("atlases/armor_trims.json");
	/** Vanilla's gray key palette, a texture id: what a texture no source lists is drawn in. */
	public static final ResourceLocation BASE_KEY = ResourceLocation.withDefaultNamespace("trims/color_palettes/trim_palette");

	private record Atlas(Map<ResourceLocation, ResourceLocation> keys, Map<String, ResourceLocation> permutations) {
	}

	private static ResourceManager readFrom;
	private static Atlas atlas;

	private TrimAtlas() {
	}

	/** The base palette (texture id) of a trim texture. */
	public static ResourceLocation paletteKey(ResourceManager resources, ResourceLocation baseTexture) {
		return atlas(resources).keys().getOrDefault(baseTexture, BASE_KEY);
	}

	/** The PNG of a palette id: {@link PaletteIds#texture}, else where the atlas puts that material's suffix. */
	public static ResourceLocation paletteFile(ResourceManager resources, ResourceLocation paletteId) {
		ResourceLocation direct = PaletteIds.texture(paletteId);
		if (resources.getResource(direct).isPresent()) {
			return direct;
		}
		String name = paletteId.getPath().substring(paletteId.getPath().lastIndexOf('/') + 1);
		ResourceLocation listed = atlas(resources).permutations().get(name);
		return listed == null ? direct : png(listed);
	}

	/** A palette PNG's colors, row-major ARGB. */
	public static int[] load(Resource resource) throws IOException {
		try (InputStream in = resource.open(); NativeImage image = NativeImage.read(in)) {
			int[] argb = new int[image.getWidth() * image.getHeight()];
			for (int i = 0; i < argb.length; i++) {
				argb[i] = PixelImage.abgrToArgb(image.getPixelRGBA(i % image.getWidth(), i / image.getWidth()));
			}
			return argb;
		}
	}

	/** A texture id's PNG. */
	public static ResourceLocation png(ResourceLocation texture) {
		return texture.withPath(p -> "textures/" + p + ".png");
	}

	public static synchronized void clear() {
		readFrom = null;
		atlas = null;
	}

	private static synchronized Atlas atlas(ResourceManager resources) {
		if (resources != readFrom) {
			atlas = read(resources);
			readFrom = resources;
		}
		return atlas;
	}

	/** Every pack's file, lowest priority first, as vanilla concatenates atlas sources: later entries win. */
	private static Atlas read(ResourceManager resources) {
		Map<ResourceLocation, ResourceLocation> keys = new HashMap<>();
		Map<String, ResourceLocation> permutations = new HashMap<>();
		for (Resource resource : resources.getResourceStack(FILE)) {
			try (Reader reader = resource.openAsReader()) {
				for (JsonElement element : GsonHelper.getAsJsonArray(GsonHelper.parse(reader), "sources", new JsonArray())) {
					JsonObject source = element.getAsJsonObject();
					if (!GsonHelper.getAsString(source, "type", "").endsWith("paletted_permutations")) {
						continue;
					}
					ResourceLocation key = ResourceLocation.parse(GsonHelper.getAsString(source, "palette_key"));
					for (JsonElement texture : GsonHelper.getAsJsonArray(source, "textures")) {
						keys.put(ResourceLocation.parse(texture.getAsString()), key);
					}
					for (Map.Entry<String, JsonElement> entry : GsonHelper.getAsJsonObject(source, "permutations").entrySet()) {
						permutations.put(entry.getKey(), ResourceLocation.parse(entry.getValue().getAsString()));
					}
				}
			} catch (IOException | RuntimeException e) {
				TrimsGalore.LOGGER.warn("Cannot read {} from pack {}", FILE, resource.sourcePackId(), e);
			}
		}
		return new Atlas(keys, permutations);
	}
}
