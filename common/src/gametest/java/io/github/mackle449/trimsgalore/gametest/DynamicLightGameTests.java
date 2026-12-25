package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.trim.PaletteIds;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPatterns;

/** The LambDynamicLights light source (data only): its item predicate, parsed as that mod parses it. */
public class DynamicLightGameTests {
	private static final String SOURCE = "/assets/trimsgalore/dynamiclights/item/trim_glow.json";

	private static JsonObject source() {
		try (Reader reader = new InputStreamReader(TrimsGalore.class.getResourceAsStream(SOURCE), StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(reader).getAsJsonObject();
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	@SharedTest
	public void glowLightMatchesOnlyGlowingTrims(GameTestHelper helper) {
		var registries = helper.getLevel().registryAccess();
		ItemPredicate match = ItemPredicate.fromJson(source().get("match"));
		var pattern = registries.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.COAST);
		var material = registries.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(TrimMaterials.GOLD);
		PaletteSource palette = new PaletteSource.Ref(PaletteIds.of(material));

		ItemStack glowing = new ItemStack(Items.IRON_CHESTPLATE);
		TrimsGaloreComponents.TRIM.set(glowing, new TrimsGaloreTrim(new PatternSource.Vanilla(pattern), palette, Optional.empty(), true));
		ItemStack dull = new ItemStack(Items.IRON_CHESTPLATE);
		TrimsGaloreComponents.TRIM.set(dull, new TrimsGaloreTrim(pattern, palette, Optional.empty()));
		ItemStack vanilla = new ItemStack(Items.IRON_CHESTPLATE);
		VanillaTrim.set(vanilla, new ArmorTrim(material, pattern));

		helper.assertTrue(match.matches(glowing), "a glowing trim should give light");
		helper.assertTrue(!match.matches(dull), "a trim with glow off should not give light");
		helper.assertTrue(!match.matches(new ItemStack(Items.IRON_CHESTPLATE)), "untrimmed armor should not give light");
		helper.assertTrue(!match.matches(vanilla), "a vanilla trim should not give light");
		helper.assertTrue(source().get("luminance").getAsInt() == 7, "the light level should be 7");
		helper.succeed();
	}
}
