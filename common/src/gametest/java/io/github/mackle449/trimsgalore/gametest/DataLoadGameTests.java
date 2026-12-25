package io.github.mackle449.trimsgalore.gametest;

import net.minecraft.world.level.storage.loot.LootDataType;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.pricing.PigmentTable;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

/**
 * Every data file of ours loaded, by id. The files are listed from the server's resources, so a new one is covered;
 * a file in an old format is only a log line in game, and fails here.
 */
public class DataLoadGameTests {
	private static final List<String> NAMESPACES = List.of(TrimsGalore.MOD_ID, TestGems.NS);
	/** Left out by its recipe condition under the default config (LoaderGlueGameTests checks that). */
	private static final ResourceLocation OBSIDIAN_BLANK = TrimsGalore.id("blank_trim_template_obsidian");

	private static void check(GameTestHelper helper, String folder, int atLeast, Predicate<String> namespace, Predicate<ResourceLocation> loaded) {
		MinecraftServer server = helper.getLevel().getServer();
		List<ResourceLocation> ids = server.getResourceManager().listResources(folder, file -> file.getPath().endsWith(".json")).keySet().stream()
			.filter(file -> namespace.test(file.getNamespace()))
			.map(file -> file.withPath(path -> path.substring(folder.length() + 1, path.length() - ".json".length())))
			.toList();
		helper.assertTrue(ids.size() >= atLeast, folder + ": only " + ids.size() + " files found");
		List<ResourceLocation> missing = new ArrayList<>(ids.stream().filter(loaded.negate()).toList());
		missing.remove(OBSIDIAN_BLANK);
		helper.assertTrue(missing.isEmpty(), folder + " not loaded: " + missing);
	}

	@SharedTest
	public void everyRecipeLootTableAndAdvancementLoaded(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		check(helper, "recipes", 29, NAMESPACES::contains, id -> server.getRecipeManager().byKey(id).isPresent());
		check(helper, "loot_tables", 6, NAMESPACES::contains,
			id -> server.getLootData().getKeys(LootDataType.TABLE).contains(id));
		check(helper, "advancements", 30, NAMESPACES::contains, id -> server.getAdvancements().getAdvancement(id) != null);
		helper.succeed();
	}

	@SharedTest
	public void everyPigmentStyleMaterialAndPatternLoaded(GameTestHelper helper) {
		var access = helper.getLevel().registryAccess();
		// Pigments are only ours, whichever namespace holds them (vanilla materials' are under minecraft).
		check(helper, "trimsgalore/pigment", 11, namespace -> true, id -> PigmentTable.current().pigments().containsKey(id));
		check(helper, "trimsgalore/trim_style", 7, NAMESPACES::contains,
			id -> access.registryOrThrow(TrimStyle.KEY).containsKey(ResourceKey.create(TrimStyle.KEY, id)));
		check(helper, "trim_material", 3, NAMESPACES::contains, id -> access.registryOrThrow(Registries.TRIM_MATERIAL).containsKey(id));
		check(helper, "trim_pattern", 1, NAMESPACES::contains, id -> access.registryOrThrow(Registries.TRIM_PATTERN).containsKey(id));
		helper.succeed();
	}
}
