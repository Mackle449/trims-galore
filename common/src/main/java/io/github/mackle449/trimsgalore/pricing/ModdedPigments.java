package io.github.mackle449.trimsgalore.pricing;

import net.minecraft.core.HolderLookup;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.platform.Services;
import io.github.mackle449.trimsgalore.tuner.TunerBill;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

/**
 * Fallback pigments for modded trim materials that ship no pigment JSON: the palette of the material item's texture
 * ({@link PigmentExtractor}), read from the mod's jar so a dedicated server has it. Only registered trim materials
 * is read from the ingredient item's model; a pack's JSON always wins.
 */
public final class ModdedPigments {
	private static final int MAX_PARENTS = 5;
	private record Key(ResourceLocation material, int hash) {
	}

	private static final Map<Key, Optional<Pigment>> CACHE = new ConcurrentHashMap<>();
	private static final Set<ResourceLocation> LOGGED = ConcurrentHashMap.newKeySet();

	private static volatile List<Pigment> extracted = List.of();

	private ModdedPigments() {
	}

	/** The pigments the last {@link #merge} extracted, so a reload can keep them until the next merge. */
	static List<Pigment> extracted() {
		return extracted;
	}

	/** Adds the fallback pigment of every modded trim material that has no JSON pigment to {@link PigmentTable#current()}. */
	public static void merge(MinecraftServer server) {
		List<Pigment> extra = new ArrayList<>();
		PigmentTable current = PigmentTable.current();
		server.registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL).listElementIds().forEach(key -> {
			ResourceLocation material = key.location();
			if (needsFallback(material, current)) {
				try {
					pigment(server.registryAccess(), material).ifPresent(extra::add);
				} catch (RuntimeException | LinkageError e) { // one bad mod (or a server without java.desktop) skips only its material
					if (LOGGED.add(material)) {
						TrimsGalore.LOGGER.warn("Could not take a pigment for trim material {}: {}", material, e.toString());
					}
				}
			}
		});
		extracted = extra;
		if (!extra.isEmpty()) {
			List<Pigment> all = new ArrayList<>(current.pigments().values());
			all.addAll(extra);
			PigmentTable.setCurrent(PigmentTable.of(all));
		}
	}

	static boolean needsFallback(ResourceLocation material, PigmentTable current) {
		return TrimsGaloreConfig.moddedMaterialsInDust() && !material.getNamespace().equals("minecraft")
			&& !material.equals(DustTrimRecipe.STAND_IN.location()) // no item: nothing to price or color
			&& !current.pigments().containsKey(material);
	}

	private static Optional<Pigment> pigment(HolderLookup.Provider registries, ResourceLocation material) {
		Optional<byte[]> png = TunerBill.materialItem(registries, material).flatMap(item -> texture(BuiltInRegistries.ITEM.getKey(item), Services.PLATFORM::readModResource));
		if (png.isEmpty()) {
			if (LOGGED.add(material)) {
				TrimsGalore.LOGGER.info("No texture to take a pigment for trim material {} from; it stays out of dust", material);
			}
			return Optional.empty();
		}
		return CACHE.computeIfAbsent(new Key(material, Arrays.hashCode(png.get())), k ->
			PigmentExtractor.extract(png.get()).map(shades -> new Pigment(material, shades)));
	}

	/** The PNG of the item's model {@code layer0}: model parent chain, texture. */
	static Optional<byte[]> texture(ResourceLocation item, Function<String, Optional<byte[]>> reader) {
		Map<String, String> textures = new LinkedHashMap<>();
		Set<ResourceLocation> seen = new HashSet<>();
		ResourceLocation next = item.withPrefix("item/"); // 1.21.1: an item's model is models/item/<id>.json
		for (int depth = 0; next != null && depth < MAX_PARENTS && seen.add(next); depth++) {
			JsonObject json = json(reader, "assets/" + next.getNamespace() + "/models/" + next.getPath() + ".json");
			if (json == null) {
				break; // a vanilla parent (or none): nothing more to read from a mod jar
			}
			if (json.get("textures") instanceof JsonObject t) {
				t.entrySet().forEach(e -> {
					String value = string(e.getValue());
					if (value != null) {
						textures.putIfAbsent(e.getKey(), value);
					}
				});
			}
			next = id(json.get("parent"));
		}
		String ref = textures.get("layer0");
		for (int i = 0; ref != null && ref.startsWith("#") && i < MAX_PARENTS; i++) {
			ref = textures.get(ref.substring(1));
		}
		ResourceLocation texture = ref == null || ref.startsWith("#") ? null : ResourceLocation.tryParse(ref);
		return texture == null ? Optional.empty()
			: reader.apply("assets/" + texture.getNamespace() + "/textures/" + texture.getPath() + ".png");
	}

	/** The string of a JSON string primitive; null for anything else (absent, null, number, object). */
	private static String string(JsonElement e) {
		return e instanceof JsonPrimitive p && p.isString() ? p.getAsString() : null;
	}

	private static ResourceLocation id(JsonElement e) {
		String s = string(e);
		return s == null ? null : ResourceLocation.tryParse(s);
	}

	private static JsonObject json(Function<String, Optional<byte[]>> reader, String path) {
		try {
			Optional<byte[]> bytes = reader.apply(path);
			if (bytes.isEmpty()) {
				return null;
			}
			JsonElement e = JsonParser.parseString(new String(bytes.get(), StandardCharsets.UTF_8));
			return e.isJsonObject() ? e.getAsJsonObject() : null;
		} catch (RuntimeException ex) {
			return null;
		}
	}
}
