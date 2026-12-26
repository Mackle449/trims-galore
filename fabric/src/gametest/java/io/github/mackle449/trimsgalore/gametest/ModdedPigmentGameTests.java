package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.pricing.Pigment;
import io.github.mackle449.trimsgalore.pricing.PigmentExtractor;
import io.github.mackle449.trimsgalore.pricing.PigmentTable;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.TrimMaterial;

/** K2: a modded trim material gets a pigment from its item texture; a pack's pigment JSON wins. */
public class ModdedPigmentGameTests {
	private static List<Pigment.Lab> textureShades() throws IOException {
		try (InputStream in = ModdedPigmentGameTests.class.getResourceAsStream("/assets/trimsgalore-gametest/textures/item/test_gem.png")) {
			return PigmentExtractor.extract(in.readAllBytes()).orElseThrow();
		}
	}

	@GameTest
	public void textureGivesAPigment(GameTestHelper helper) throws IOException {
		Pigment pigment = PigmentTable.current().pigments().get(TestGems.GEM);
		helper.assertTrue(pigment != null, "test_gem has a pigment");
		helper.assertTrue(pigment.shades().equals(textureShades()), "the pigment is the extractor's output for the item texture");
		helper.succeed();
	}

	@GameTest
	public void jsonPigmentWins(GameTestHelper helper) throws IOException {
		Pigment pigment = PigmentTable.current().pigments().get(TestGems.JSON_GEM);
		helper.assertTrue(pigment != null && pigment.shades().get(0).equals(new Pigment.Lab(0.1, 0.05, -0.05)), "the pack's JSON pigment is kept");
		helper.assertTrue(!pigment.shades().equals(textureShades()), "not the extracted one");
		helper.assertTrue(!PigmentTable.current().pigments().containsKey(Identifier.withDefaultNamespace("netherite")), "no vanilla material is added");
		helper.succeed();
	}

	@GameTest
	public void modItemGrindsIntoDust(GameTestHelper helper) {
		Item item = BuiltInRegistries.ITEM.getValue(TestGems.GEM);
		ItemStack dust = Grind.out(helper, new ItemStack(item));
		helper.assertTrue(!dust.isEmpty(), "the mortar grinds the modded gem");
		helper.assertTrue(DustComposition.of(ResourceKey.<TrimMaterial>create(Registries.TRIM_MATERIAL, TestGems.GEM))
			.equals(dust.get(TrimsGaloreComponents.DUST.get())), "the dust is made of the modded material");
		helper.succeed();
	}
}
