package io.github.mackle449.trimsgalore.pricing;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.mackle449.trimsgalore.TrimsGalore;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

/**
 * Fallback pigments for modded trim materials that ship no pigment JSON: the palette of the material item's texture
 * ({@link PigmentExtractor}), read from the mod's jar so a dedicated server has it. Only registered trim materials
 * whose item uses a plain {@code minecraft:model} definition; a pack's JSON always wins.
 */
public final class ModdedPigments {
	private static final int MAX_PARENTS = 5;
	private record Key(Identifier material, int hash) {
	}

	private static final Map<Key, Optional<Pigment>> CACHE = new ConcurrentHashMap<>();
	private static final Set<Identifier> LOGGED = ConcurrentHashMap.newKeySet();

	private ModdedPigments() {
	}

	/** Adds the fallback pigment of every modded trim material that has no JSON pigment to {@link PigmentTable#current()}. */
	public static void merge(MinecraftServer server) {
		List<Pigment> extra = new ArrayList<>();
		PigmentTable current = PigmentTable.current();
		server.registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL).listElementIds().forEach(key -> {
			Identifier material = key.identifier();
			if (!material.getNamespace().equals("minecraft") && !current.pigments().containsKey(material)) {
				pigment(material).ifPresent(extra::add);
			}
		});
		if (!extra.isEmpty()) {
			List<Pigment> all = new ArrayList<>(current.pigments().values());
			all.addAll(extra);
			PigmentTable.setCurrent(PigmentTable.of(all));
		}
	}

	private static Optional<Pigment> pigment(Identifier material) {
		Optional<byte[]> png = TunerBill.materialItem(material).flatMap(item -> texture(BuiltInRegistries.ITEM.getKey(item)));
		if (png.isEmpty()) {
			if (LOGGED.add(material)) {
				TrimsGalore.LOGGER.info("No texture to take a pigment for trim material {} from; it stays out of dust", material);
			}
			return Optional.empty();
		}
		return CACHE.computeIfAbsent(new Key(material, Arrays.hashCode(png.get())), k ->
			PigmentExtractor.extract(png.get()).map(shades -> new Pigment(material, shades)));
	}

	/** The PNG of the item's model {@code layer0}: item definition, model parent chain, texture. */
	static Optional<byte[]> texture(Identifier item) {
		JsonObject definition = json("assets/" + item.getNamespace() + "/items/" + item.getPath() + ".json");
		if (definition == null || !definition.has("model") || !definition.get("model").isJsonObject()) {
			return Optional.empty();
		}
		JsonObject model = definition.getAsJsonObject("model");
		if (!model.has("type") || !model.get("type").getAsString().equals("minecraft:model") || !model.has("model")) {
			return Optional.empty(); // select / condition / composite: unresolvable
		}
		Map<String, String> textures = new LinkedHashMap<>();
		Set<Identifier> seen = new HashSet<>();
		Identifier next = Identifier.tryParse(model.get("model").getAsString());
		for (int depth = 0; next != null && depth < MAX_PARENTS && seen.add(next); depth++) {
			JsonObject json = json("assets/" + next.getNamespace() + "/models/" + next.getPath() + ".json");
			if (json == null) {
				break; // a vanilla parent (or none): nothing more to read from a mod jar
			}
			if (json.has("textures") && json.get("textures").isJsonObject()) {
				json.getAsJsonObject("textures").entrySet().forEach(e -> textures.putIfAbsent(e.getKey(), e.getValue().getAsString()));
			}
			next = json.has("parent") ? Identifier.tryParse(json.get("parent").getAsString()) : null;
		}
		String ref = textures.get("layer0");
		for (int i = 0; ref != null && ref.startsWith("#") && i < MAX_PARENTS; i++) {
			ref = textures.get(ref.substring(1));
		}
		Identifier texture = ref == null || ref.startsWith("#") ? null : Identifier.tryParse(ref);
		return texture == null ? Optional.empty()
			: Services.PLATFORM.readModResource("assets/" + texture.getNamespace() + "/textures/" + texture.getPath() + ".png");
	}

	private static JsonObject json(String path) {
		try {
			Optional<byte[]> bytes = Services.PLATFORM.readModResource(path);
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
