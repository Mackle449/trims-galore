package io.github.mackle449.trimsgalore.advancement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TunedDust;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The Trims Galore advancement tab as data: every file parses, parents exist, one root, every title/description has a lang key. */
class AdvancementDataTest {
	private static final Path RESOURCES = Path.of("../common/src/main/resources");

	private static JsonObject read(Path file) throws IOException {
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(reader).getAsJsonObject();
		}
	}

	@Test
	void everyAdvancementHasItsParentAndLangKeys() throws IOException {
		List<Path> files;
		try (Stream<Path> stream = Files.list(RESOURCES.resolve("data/trimsgalore/advancements"))) {
			files = stream.filter(f -> f.toString().endsWith(".json")).toList();
		}
		assertTrue(files.size() >= 30, "the whole tab is there: " + files.size());
		JsonObject lang = read(RESOURCES.resolve("assets/trimsgalore/lang/en_us.json"));
		Set<String> ids = new HashSet<>();
		files.forEach(f -> ids.add(f.getFileName().toString().replace(".json", "")));
		int roots = 0;
		for (Path file : files) {
			String id = file.getFileName().toString().replace(".json", "");
			JsonObject adv = read(file);
			if (adv.has("parent")) {
				String parent = adv.get("parent").getAsString();
				assertTrue(parent.startsWith("trimsgalore:") && ids.contains(parent.substring("trimsgalore:".length())), id + ": missing parent " + parent);
			} else {
				roots++;
				assertEquals("minecraft:textures/block/deepslate.png", adv.getAsJsonObject("display").get("background").getAsString());
			}
			JsonObject display = adv.getAsJsonObject("display");
			for (String field : new String[] {"title", "description"}) {
				String key = display.getAsJsonObject(field).get("translate").getAsString();
				assertTrue(lang.has(key) && !lang.get(key).getAsString().isBlank(), id + ": no lang key " + key);
			}
			assertTrue(adv.getAsJsonObject("criteria").size() > 0, id + ": no criteria");
		}
		assertEquals(1, roots, "one root");
	}

	private static JsonObject icon(String id) throws IOException {
		return read(RESOURCES.resolve("data/trimsgalore/advancements/" + id + ".json")).getAsJsonObject("display").getAsJsonObject("icon");
	}

	/** The icon's stack data: 1.20.1 writes it as SNBT. */
	private static CompoundTag data(String adv) throws Exception {
		JsonObject icon = icon(adv);
		return icon.has("nbt") ? TagParser.parseTag(icon.get("nbt").getAsString()) : new CompoundTag();
	}

	/** Expected {material, style}: null material = tuned dust (no composition); null style = no style. */
	private static void checkDust(String adv, String material, String style) throws Exception {
		assertEquals("trimsgalore:trimming_dust", icon(adv).get("item").getAsString(), adv);
		CompoundTag data = data(adv);
		if (material == null) {
			assertTrue(!data.contains("trimsgalore:dust") && data.contains("trimsgalore:tuned"), adv + ": tuned dust");
		} else {
			var composition = get(DustComposition.CODEC.parse(NbtOps.INSTANCE, data.get("trimsgalore:dust")));
			assertEquals(DustComposition.of(ResourceKey.create(Registries.TRIM_MATERIAL, new ResourceLocation("minecraft:" + material))),
				composition, adv);
		}
		if (style == null) {
			assertTrue(!data.contains("trimsgalore:style"), adv + ": no style");
		} else {
			assertEquals("trimsgalore:" + style, data.getString("trimsgalore:style"), adv);
		}
	}

	private static <T> T get(DataResult<T> result) {
		return result.getOrThrow(false, error -> {
		});
	}

	@Test
	void iconsShowTheStyledDusts() throws Exception {
		checkDust("dust", "gold", null);
		checkDust("slime", "emerald", "slime");
		checkDust("nether", "gold", "pulsing");
		checkDust("echo", "amethyst", "echoing");
		checkDust("retune", "lapis", "twinkling");
		checkDust("portal", null, "gateway");
		assertEquals("minecraft:netherite_chestplate", icon("every").get("item").getAsString()); // Runway Ready, special Pulsing
		assertEquals("trimsgalore:pulsing", data("every").getCompound("trimsgalore:trim").getString("style"));
		for (String style : List.of("slime", "pulsing", "twinkling", "magmatic", "echoing", "gateway", "voided")) {
			checkDust("gem_" + style, null, style);
			// the icon is the gem dust the mortar makes, and only the gem recipe fires it
			JsonObject gem = read(RESOURCES.resolve("data/trimsgalore/trimsgalore/trim_style/" + style + ".json")).getAsJsonObject("gem_dust");
			assertEquals(get(TunedDust.CODEC.parse(JsonOps.INSTANCE, gem)),
				get(TunedDust.CODEC.parse(NbtOps.INSTANCE, data("gem_" + style).get("trimsgalore:tuned"))), style);
			JsonObject criteria = read(RESOURCES.resolve("data/trimsgalore/advancements/gem_" + style + ".json")).getAsJsonObject("criteria");
			assertTrue(criteria.getAsJsonObject("ground").getAsJsonObject("conditions").get("gem").getAsBoolean(), style);
		}
		assertEquals("minecraft:iron_chestplate", icon("trim").get("item").getAsString());
		CompoundTag trim = data("trim").getCompound("trimsgalore:trim");
		assertEquals("minecraft:coast", trim.getString("pattern"));
		assertEquals("blend", trim.getCompound("palette").getString("type"));
		assertEquals("minecraft:gold",
			trim.getCompound("palette").getList("composition", Tag.TAG_COMPOUND).getCompound(0).getString("material"));
	}

	@Test
	void rootToastsAndUnlocksTheJournalAndMortarRecipes() throws IOException {
		JsonObject root = read(RESOURCES.resolve("data/trimsgalore/advancements/root.json"));
		assertTrue(root.getAsJsonObject("display").get("show_toast").getAsBoolean(), "root toasts so players find the journal");
		var recipes = root.getAsJsonObject("rewards").getAsJsonArray("recipes");
		Set<String> ids = new HashSet<>();
		recipes.forEach(e -> ids.add(e.getAsString()));
		assertEquals(Set.of("trimsgalore:trimming_journal", "trimsgalore:mortar_and_pestle"), ids);
		for (String id : ids) {
			assertTrue(Files.exists(RESOURCES.resolve("data/trimsgalore/recipes/" + id.substring("trimsgalore:".length()) + ".json")), id);
		}
		JsonObject lang = read(RESOURCES.resolve("assets/trimsgalore/lang/en_us.json"));
		assertEquals("Pick up an armor trim template", lang.get("advancements.trimsgalore.root.description").getAsString()); // user, 2026-11-25
		assertEquals("Oozed", lang.get("advancements.trimsgalore.slime.title").getAsString());
		assertTrue(lang.get("advancements.trimsgalore.slime.description").getAsString().contains("Oozing"));
	}

	@Test
	void shardsPayOnePerGrindPlusOneForDesigns() throws IOException {
		JsonObject shards = read(RESOURCES.resolve("data/trimsgalore/trimsgalore/shards.json"));
		assertEquals(1, shards.get("base").getAsInt());
		assertEquals(1, shards.get("design").getAsInt());
		assertEquals(1, shards.get("template").getAsInt());
		assertTrue(!shards.has("style") && !shards.has("glow"), "no style/glow bonus");
	}

	@Test
	void stylishGemIsTwoDiamondsAndTwoShardsAndMortarStoneTakesFourBlocks() throws IOException {
		JsonObject gem = read(RESOURCES.resolve("data/trimsgalore/recipes/stylish_gem.json"));
		assertEquals(List.of(" D ", "S S", " D "), gem.getAsJsonArray("pattern").asList().stream().map(e -> e.getAsString()).toList());
		assertEquals("minecraft:diamond", gem.getAsJsonObject("key").getAsJsonObject("D").get("item").getAsString());
		assertEquals("trimsgalore:trim_shards", gem.getAsJsonObject("key").getAsJsonObject("S").get("item").getAsString());
		Set<String> stone = new HashSet<>();
		read(RESOURCES.resolve("data/trimsgalore/tags/items/mortar_stone.json")).getAsJsonArray("values").forEach(e -> stone.add(e.getAsString()));
		assertEquals(Set.of("minecraft:deepslate", "minecraft:cobbled_deepslate", "minecraft:cobblestone", "minecraft:blackstone"), stone);
	}
}
