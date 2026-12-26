package io.github.mackle449.trimsgalore.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.trim.PaletteIds;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;

/**
 * What 26.2 keeps in the merged {@code atlases/armor_trims.json} and 26.3 keeps on each file: a trim texture's base
 * palette ({@code palette_key}) and, for materials whose palette sits elsewhere, the palette file of each
 * {@code permutations} suffix. Read once per resource manager, dropped on reload. Render thread only.
 */
public final class TrimAtlas {
	private static final Identifier FILE = Identifier.withDefaultNamespace("atlases/armor_trims.json");
	private static final Identifier VANILLA_SOURCE = Identifier.withDefaultNamespace("paletted_permutations");
	/** Vanilla's gray key palette, a texture id: what a texture no source lists is drawn in. */
	private static final Identifier BASE_KEY = Identifier.withDefaultNamespace("trims/color_palettes/trim_palette");

	private record Atlas(Map<Identifier, Identifier> keys, Map<String, Identifier> permutations) {
	}

	private static ResourceManager readFrom;
	private static Atlas atlas;

	private TrimAtlas() {
	}

	/** The base palette file of a trim texture. */
	public static Identifier keyFile(ResourceManager resources, Identifier baseTexture) {
		return png(atlas(resources).keys().getOrDefault(baseTexture, BASE_KEY));
	}

	/**
	 * The PNG of a palette id: {@link PaletteIds#texture}, else where the atlas puts that material's suffix.
	 * {@link ArmorTrimTextures#BASE_PALETTE} is vanilla's gray key.
	 */
	public static Identifier paletteFile(ResourceManager resources, Identifier paletteId) {
		if (paletteId.equals(ArmorTrimTextures.BASE_PALETTE)) {
			return png(BASE_KEY);
		}
		Identifier direct = PaletteIds.texture(paletteId);
		if (resources.getResource(direct).isPresent()) {
			return direct;
		}
		String name = paletteId.getPath().substring(paletteId.getPath().lastIndexOf('/') + 1);
		Identifier listed = atlas(resources).permutations().get(name);
		return listed == null ? direct : png(listed);
	}

	private static Identifier png(Identifier texture) {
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
		Map<Identifier, Identifier> keys = new HashMap<>();
		Map<String, Identifier> permutations = new HashMap<>();
		for (Resource resource : resources.getResourceStack(FILE)) {
			try (Reader reader = resource.openAsReader()) {
				for (JsonElement element : GsonHelper.getAsJsonArray(GsonHelper.parse(reader), "sources", new JsonArray())) {
					JsonObject source = element.getAsJsonObject();
					// Vanilla's type only: NeoForge's directory source names folders, which paletteFile's direct path covers.
					if (!Identifier.parse(GsonHelper.getAsString(source, "type", "")).equals(VANILLA_SOURCE)) {
						continue;
					}
					Identifier key = Identifier.parse(GsonHelper.getAsString(source, "palette_key"));
					for (JsonElement texture : GsonHelper.getAsJsonArray(source, "textures")) {
						keys.put(Identifier.parse(texture.getAsString()), key);
					}
					for (Map.Entry<String, JsonElement> entry : GsonHelper.getAsJsonObject(source, "permutations").entrySet()) {
						permutations.put(entry.getKey(), Identifier.parse(entry.getValue().getAsString()));
					}
				}
			} catch (IOException | RuntimeException e) {
				TrimsGalore.LOGGER.warn("Cannot read {} from pack {}", FILE, resource.sourcePackId(), e);
			}
		}
		return new Atlas(keys, permutations);
	}
}
