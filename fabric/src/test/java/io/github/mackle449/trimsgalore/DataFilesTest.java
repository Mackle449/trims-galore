package io.github.mackle449.trimsgalore;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.Lifecycle;
import io.github.mackle449.trimsgalore.advancement.TrimsGaloreTriggers;
import io.github.mackle449.trimsgalore.grindstone.ShardRules;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels;
import io.github.mackle449.trimsgalore.loot.RandomTrimFunction;
import io.github.mackle449.trimsgalore.pricing.DustTuning;
import io.github.mackle449.trimsgalore.pricing.Pigment;
import io.github.mackle449.trimsgalore.recipe.CopyTemplateRecipe;
import io.github.mackle449.trimsgalore.recipe.DesignTrimRecipe;
import io.github.mackle449.trimsgalore.recipe.DustTrimAnyRecipe;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.RegistryView;
import io.github.mackle449.trimsgalore.trim.StackData;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.NbtPredicate;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagFile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.storage.loot.Deserializers;
import net.minecraft.world.level.storage.loot.LootDataManager;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Every data file of ours is in 1.20.1's format: parsed by 1.20.1's own parsers or our codecs, and every id it names
 * exists. Our items and loot function are in no registry here: an item id is checked against our list, then stands in
 * as stone, and {@code random_trim} is parsed by its serializer directly. Only field-checked: the two load condition
 * keys (no loader reads them yet).
 */
class DataFilesTest {
	private static final Path RESOURCES = Path.of("../common/src/main/resources");
	private static final Path DATA = RESOURCES.resolve("data");
	private static final Pattern ID = Pattern.compile("#?(minecraft|trimsgalore):[a-z0-9_./-]+");
	private static final Set<String> OURS = new HashSet<>();
	private static RegistryAccess registries;

	@BeforeAll
	static void bootstrap() throws IOException {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		var vanilla = VanillaRegistries.createLookup();
		MappedRegistry<TrimStyle> styles = new MappedRegistry<>(TrimStyle.KEY, Lifecycle.stable());
		var materials = copy(vanilla, Registries.TRIM_MATERIAL);
		var patterns = copy(vanilla, Registries.TRIM_PATTERN);
		for (Path file : files(DATA.resolve("trimsgalore/trimsgalore/trim_style"))) {
			Registry.register(styles, new ResourceLocation("trimsgalore", name(file)),
				get(TrimStyle.DIRECT_CODEC.parse(JsonOps.INSTANCE, read(file))));
		}
		styles.freeze();
		registries = new RegistryAccess.ImmutableRegistryAccess(List.of(styles, materials, patterns));
		RegistryView.client(() -> registries);
		known(styles);
	}

	@AfterAll
	static void reset() {
		RegistryView.serverStopped();
		RegistryView.client(() -> null);
	}

	private static <T> Registry<T> copy(net.minecraft.core.HolderLookup.Provider vanilla, ResourceKey<Registry<T>> key) {
		MappedRegistry<T> registry = new MappedRegistry<>(key, Lifecycle.stable());
		vanilla.lookupOrThrow(key).listElements().forEach(h -> Registry.register(registry, h.key(), h.value()));
		return registry.freeze();
	}

	/** Our ids: items and blocks by their lang keys, everything else by its file or its class. */
	private static void known(Registry<TrimStyle> styles) throws IOException {
		JsonObject lang = read(RESOURCES.resolve("assets/trimsgalore/lang/en_us.json"));
		lang.keySet().stream().filter(k -> k.matches("(item|block)\\.trimsgalore\\.[a-z_]+"))
			.forEach(k -> OURS.add("trimsgalore:" + k.substring(k.lastIndexOf('.') + 1)));
		for (Path file : files(DATA)) {
			String path = DATA.relativize(file).toString().replace('\\', '/');
			// <namespace>/<folder>/<id path>: tags and our registries have two folder levels
			String[] parts = path.replace(".json", "").split("/");
			int skip = parts[1].equals("tags") || parts[1].equals("trimsgalore") && parts.length > 3 ? 3 : 2;
			OURS.add(parts[0] + ":" + String.join("/", Arrays.copyOfRange(parts, skip, parts.length)));
		}
		styles.keySet().forEach(id -> OURS.add(id.toString()));
		OURS.addAll(List.of("trimsgalore:smithing_dust_trim", "trimsgalore:smithing_dust_trim_any",
			"trimsgalore:smithing_design_trim", "trimsgalore:copy_template", "trimsgalore:random_trim"));
		Stream.of(TrimsGaloreTriggers.GRIND_DUST, TrimsGaloreTriggers.JOURNAL_SAVE, TrimsGaloreTriggers.WRITE_DESIGN,
			TrimsGaloreTriggers.GRIND_TRIM, TrimsGaloreTriggers.TUNE_DUST, TrimsGaloreTriggers.KNOWLEDGE_COUNT)
			.forEach(t -> OURS.add(t.get().getId().toString()));
		Stream.of(TrimsGaloreComponents.TRIM, TrimsGaloreComponents.DUST, TrimsGaloreComponents.STYLE, TrimsGaloreComponents.TUNED)
			.forEach(d -> OURS.add(d.key()));
		for (Path file : files(DATA.resolve("trimsgalore/trimsgalore/trim_style"))) {
			OURS.add(read(file).getAsJsonObject("effect").get("type").getAsString()); // the style codec validates these
		}
	}

	private static List<Path> files(Path dir) throws IOException {
		try (Stream<Path> stream = Files.walk(dir)) {
			return stream.filter(Files::isRegularFile).sorted().toList();
		}
	}

	private static String name(Path file) {
		return file.getFileName().toString().replace(".json", "");
	}

	private static JsonObject read(Path file) throws IOException {
		return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
	}

	private static <T> T get(DataResult<T> result) {
		return result.getOrThrow(false, error -> {
		});
	}

	@Test
	void everyFileIsReadByOneOfOurParsersAndNamesOnlyRealIds() throws IOException {
		List<Path> all = files(DATA);
		assertTrue(all.size() > 80, "the data is there: " + all.size());
		assertAll(all.stream().map(file -> () -> {
			String path = DATA.relativize(file).toString().replace('\\', '/');
			try {
				JsonObject json = read(file);
				conditions(json);
				ids(json, path);
				parse(path, json);
			} catch (Exception | AssertionError e) {
				throw new AssertionError(path + ": " + e, e);
			}
		}));
	}

	/** Field check only: a file has both loaders' keys or neither. Removed, so the parsers see the content. */
	private static void conditions(JsonObject json) {
		assertEquals(json.has("fabric:load_conditions"), json.has("conditions"), "one loader's conditions without the other's");
		assertTrue(!json.has("neoforge:conditions"), "NeoForge conditions");
		json.remove("fabric:load_conditions");
		json.remove("conditions");
	}

	private static void parse(String path, JsonObject json) throws Exception {
		String[] parts = path.split("/");
		String folder = parts[1].equals("tags") || parts[1].equals("trimsgalore") ? parts[1] + "/" + parts[2].replace(".json", "") : parts[1];
		ResourceLocation id = new ResourceLocation(parts[0], parts[parts.length - 1].replace(".json", ""));
		switch (folder) {
			case "recipes" -> recipe(id, standIns(json).getAsJsonObject());
			case "advancements" -> advancement(id, json);
			case "loot_tables" -> lootTable(standIns(json).getAsJsonObject());
			case "tags/items", "tags/blocks" -> get(TagFile.CODEC.parse(JsonOps.INSTANCE, json));
			case "trim_material" -> get(TrimMaterial.DIRECT_CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, VanillaRegistries.createLookup()), json));
			case "trimsgalore/trim_style" -> get(TrimStyle.DIRECT_CODEC.parse(JsonOps.INSTANCE, json));
			case "trimsgalore/pigment" -> get(Pigment.CODEC.parse(JsonOps.INSTANCE, json));
			case "trimsgalore/dust_tuning" -> get(DustTuning.CODEC.parse(JsonOps.INSTANCE, json));
			case "trimsgalore/knowledge_levels" -> get(KnowledgeLevels.CODEC.parse(JsonOps.INSTANCE, json));
			case "trimsgalore/shards" -> get(ShardRules.CODEC.parse(JsonOps.INSTANCE, json));
			default -> fail("no parser for folder " + folder);
		}
	}

	private static void recipe(ResourceLocation id, JsonObject json) {
		RecipeSerializer<?> serializer = switch (json.get("type").getAsString()) {
			case "minecraft:crafting_shaped" -> RecipeSerializer.SHAPED_RECIPE;
			case "minecraft:crafting_shapeless" -> RecipeSerializer.SHAPELESS_RECIPE;
			case "trimsgalore:smithing_dust_trim" -> DustTrimRecipe.SERIALIZER;
			case "trimsgalore:smithing_dust_trim_any" -> DustTrimAnyRecipe.SERIALIZER;
			case "trimsgalore:smithing_design_trim" -> DesignTrimRecipe.SERIALIZER;
			case "trimsgalore:copy_template" -> CopyTemplateRecipe.SERIALIZER;
			default -> throw new AssertionError("unknown recipe type " + json.get("type"));
		};
		serializer.fromJson(id, json);
	}

	/** The whole advancement through 1.20.1's reader (our triggers register), then the icon's values through our codecs. */
	private static void advancement(ResourceLocation id, JsonObject json) throws CommandSyntaxException {
		Advancement.Builder.fromJson(standIns(json).getAsJsonObject(), new DeserializationContext(id, new LootDataManager()));
		JsonObject icon = json.getAsJsonObject("display").getAsJsonObject("icon");
		assertTrue(OURS.contains(icon.get("item").getAsString()) || icon.get("item").getAsString().startsWith("minecraft:"));
		if (!icon.has("nbt")) {
			return;
		}
		CompoundTag tag = TagParser.parseTag(icon.get("nbt").getAsString());
		Map<String, StackData<?>> data = new LinkedHashMap<>();
		Stream.of(TrimsGaloreComponents.TRIM, TrimsGaloreComponents.DUST, TrimsGaloreComponents.STYLE, TrimsGaloreComponents.TUNED)
			.forEach(d -> data.put(d.key(), d));
		for (String key : tag.getAllKeys()) {
			assertTrue(data.containsKey(key), "unknown icon key " + key);
			Codec<?> codec = data.get(key).codec();
			get(codec.parse(RegistryOps.create(NbtOps.INSTANCE, registries), tag.get(key)));
		}
		ids(NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, tag), "icon");
	}

	private static void lootTable(JsonObject json) {
		for (JsonElement pool : json.getAsJsonArray("pools")) {
			randomTrim(pool.getAsJsonObject());
			pool.getAsJsonObject().getAsJsonArray("entries").forEach(entry -> randomTrim(entry.getAsJsonObject()));
		}
		Deserializers.createLootTableSerializer().create().fromJson(json, LootTable.class);
	}

	/** Reads {@code random_trim} with its serializer and takes it out: the table's reader knows registered types only. */
	private static void randomTrim(JsonObject node) {
		JsonArray functions = node.getAsJsonArray("functions");
		if (functions == null) {
			return;
		}
		for (var i = functions.iterator(); i.hasNext();) {
			JsonObject function = i.next().getAsJsonObject();
			if (function.get("function").getAsString().equals("trimsgalore:random_trim")) {
				new RandomTrimFunction.Serializer().deserialize(function, null, new LootItemCondition[0]);
				i.remove();
			}
		}
	}

	/** A copy with every item id of ours (under {@code item}, {@code items} or a loot entry's {@code name}) as stone. */
	private static JsonElement standIns(JsonElement json) {
		if (json instanceof JsonArray array) {
			JsonArray out = new JsonArray();
			array.forEach(e -> out.add(standIns(e)));
			return out;
		}
		if (!(json instanceof JsonObject object)) {
			return json;
		}
		JsonObject out = new JsonObject();
		object.entrySet().forEach(e -> {
			JsonElement value = e.getValue();
			if ((e.getKey().equals("item") || e.getKey().equals("name")) && value.isJsonPrimitive() && ourId(value)) {
				out.addProperty(e.getKey(), "minecraft:stone");
			} else if (e.getKey().equals("items") && value instanceof JsonArray ids && !ids.isEmpty() && ids.get(0).isJsonPrimitive()) {
				JsonArray stood = new JsonArray();
				ids.forEach(v -> stood.add(ourId(v) ? "minecraft:stone" : v.getAsString()));
				out.add("items", stood);
			} else {
				out.add(e.getKey(), standIns(value));
			}
		});
		return out;
	}

	private static boolean ourId(JsonElement value) {
		String id = value.getAsString();
		if (!id.startsWith("trimsgalore:")) {
			return false;
		}
		assertTrue(OURS.contains(id), "unknown id " + id);
		return true;
	}

	/** Every id in a value (keys included): ours is in {@link #OURS}, vanilla's in a registry, a tag or the client jar. */
	private static void ids(JsonElement json, String path) {
		if (json instanceof JsonArray array) {
			array.forEach(e -> ids(e, path));
		} else if (json instanceof JsonObject object) {
			object.entrySet().forEach(e -> {
				if (ID.matcher(e.getKey()).matches()) {
					id(e.getKey(), path);
				}
				if (e.getKey().equals("tag") && e.getValue().isJsonPrimitive()) {
					id("#" + e.getValue().getAsString(), path);
				} else {
					ids(e.getValue(), path);
				}
			});
		} else if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString() && ID.matcher(json.getAsString()).matches()) {
			id(json.getAsString(), path);
		}
	}

	private static void id(String value, String path) {
		boolean tag = value.startsWith("#");
		ResourceLocation id = new ResourceLocation(tag ? value.substring(1) : value);
		if (id.getNamespace().equals("trimsgalore")) {
			assertTrue(OURS.contains(id.toString()), "unknown id " + value);
		} else if (tag) {
			assertTrue(resource("data/minecraft/tags/items/" + id.getPath() + ".json"), "unknown tag " + value);
		} else if (id.getPath().startsWith("textures/")) {
			assertTrue(resource("assets/minecraft/" + id.getPath()), "no texture " + value);
		} else if (id.getPath().startsWith("block/")) {
			assertTrue(resource("assets/minecraft/textures/" + id.getPath() + ".png"), "no texture " + value);
		} else {
			assertTrue(BuiltInRegistries.REGISTRY.stream().anyMatch(r -> r.containsKey(id))
				|| CriteriaTriggers.getCriterion(id) != null
				|| registries.registryOrThrow(Registries.TRIM_MATERIAL).containsKey(id)
				|| registries.registryOrThrow(Registries.TRIM_PATTERN).containsKey(id), "unknown id " + value);
		}
	}

	private static boolean resource(String path) {
		return DataFilesTest.class.getClassLoader().getResource(path) != null;
	}

	@Test
	void theGlowLightMatchesAGlowingTrimAndNoOther() throws IOException {
		NbtPredicate nbt = NbtPredicate.fromJson(read(RESOURCES.resolve("assets/trimsgalore/dynamiclights/item/trim_glow.json"))
			.getAsJsonObject("match").get("nbt"));
		var pattern = registries.registryOrThrow(Registries.TRIM_PATTERN).holders().findFirst().orElseThrow();
		for (boolean glow : new boolean[] {true, false}) {
			ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
			TrimsGaloreComponents.TRIM.set(armor, new TrimsGaloreTrim(new PatternSource.Vanilla(pattern),
				new PaletteSource.Colors(io.github.mackle449.trimsgalore.trim.TrimPalette.of(1, 2, 3, 4, 5, 6, 7, 8)), Optional.empty(), glow));
			assertEquals(glow, nbt.matches(armor), String.valueOf(armor.getTag()));
		}
	}
}
