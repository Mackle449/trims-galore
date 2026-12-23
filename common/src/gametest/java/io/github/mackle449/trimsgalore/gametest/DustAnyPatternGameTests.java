package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPattern;
import net.minecraft.world.item.armortrim.TrimPatterns;

/** {@code trimsgalore:dust_trim} (DustTrimAnyRecipe): dust on any pattern found from the template's vanilla smithing recipe. */
public class DustAnyPatternGameTests {
	private static final ResourceKey<TrimPattern> TEST_PATTERN =
		ResourceKey.create(Registries.TRIM_PATTERN, ResourceLocation.fromNamespaceAndPath("trimsgalore-gametest", "test_pattern"));

	private static ItemStack dust() {
		ItemStack stack = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
		stack.set(TrimsGaloreComponents.DUST.get(), DustComposition.of(TrimMaterials.GOLD));
		return stack;
	}

	private static ItemStack result(GameTestHelper helper, Item template, ItemStack base, ItemStack addition) {
		ServerPlayer player = Knows.player(helper);
		SmithingMenu menu = new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
		menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(new ItemStack(template));
		menu.getSlot(SmithingMenu.BASE_SLOT).set(base);
		menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(addition);
		menu.slotsChanged(menu.getSlot(SmithingMenu.BASE_SLOT).container);
		return menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
	}

	private static void assertPattern(GameTestHelper helper, ItemStack result, ResourceKey<TrimPattern> expected, String what) {
		TrimsGaloreTrim trim = result.get(TrimsGaloreComponents.TRIM.get());
		helper.assertTrue(trim != null, what + ": no trimsgalore:trim on " + result);
		helper.assertTrue(trim.pattern() instanceof PatternSource.Vanilla v && v.pattern().is(expected),
			what + ": pattern was " + trim.pattern() + ", wanted " + expected.location());
	}

	@SharedTest
	public void dustOnModdedTemplateUsesItsPattern(GameTestHelper helper) {
		ItemStack out = result(helper, GametestItems.TEMPLATE, new ItemStack(Items.IRON_CHESTPLATE), dust());
		assertPattern(helper, out, TEST_PATTERN, "test template");
		helper.assertTrue(out.get(TrimsGaloreComponents.TRIM.get()).palette() instanceof PaletteSource.Blend, "palette not blend");
		helper.succeed();
	}

	/** test_template is not in #trimsgalore:trim_templates (like a modded template), and the real menu slot takes it. */
	@SharedTest
	public void untaggedTemplateFitsTheSlotAndTakesDust(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		SmithingMenu menu = new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
		helper.assertTrue(!new ItemStack(GametestItems.TEMPLATE).is(TagKey.create(Registries.ITEM, TrimsGalore.id("trim_templates"))), "test template is tagged");
		helper.assertTrue(menu.getSlot(SmithingMenu.TEMPLATE_SLOT).mayPlace(new ItemStack(GametestItems.TEMPLATE)), "template slot refuses the untagged template");
		helper.assertTrue(menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).mayPlace(dust()), "addition slot refuses dust");
		assertPattern(helper, result(helper, GametestItems.TEMPLATE, new ItemStack(Items.IRON_CHESTPLATE), dust()), TEST_PATTERN, "untagged template");
		helper.succeed();
	}

	@SharedTest
	public void everyVanillaTemplateGivesItsVanillaPattern(GameTestHelper helper) {
		int seen = 0;
		var registries = helper.getLevel().registryAccess();
		for (RecipeHolder<?> holder : helper.getLevel().getRecipeManager().getRecipes()) {
			// 1.21.1 smithing trim recipes name no pattern: the template item's is the registry's.
			if (holder.value() instanceof SmithingTrimRecipe trim && holder.id().getNamespace().equals("minecraft")) {
				Item template = trim.template.getItems()[0].getItem();
				ResourceKey<TrimPattern> expected = TrimPatterns.getFromTemplate(registries, new ItemStack(template)).orElseThrow().unwrapKey().orElseThrow();
				assertPattern(helper, result(helper, template, new ItemStack(Items.IRON_CHESTPLATE), dust()), expected,
					"no dust_trim result for vanilla template " + template + " (pattern " + expected.location() + ")");
				seen++;
			}
		}
		helper.assertTrue(seen == 18, "vanilla smithing trim recipes seen: " + seen);
		helper.succeed();
	}

	@SharedTest
	public void moddedPatternsOffLeavesOnlyVanillaPatterns(GameTestHelper helper) {
		Item coast = Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE;
		TrimsGaloreConfig.setModdedPatternsTakeDust(false);
		try {
			helper.assertTrue(result(helper, GametestItems.TEMPLATE, new ItemStack(Items.IRON_CHESTPLATE), dust()).isEmpty(), "modded pattern took dust");
			assertPattern(helper, result(helper, coast, new ItemStack(Items.IRON_CHESTPLATE), dust()), TrimPatterns.COAST, "vanilla pattern, option off");
			assertPattern(helper, result(helper, GametestItems.TEMPLATE_EXPLICIT, new ItemStack(Items.IRON_CHESTPLATE), dust()), TrimPatterns.COAST, "explicit recipe, option off");
		} finally {
			TrimsGaloreConfig.setModdedPatternsTakeDust(true);
		}
		helper.succeed();
	}

	@SharedTest
	public void specialDustWorks(GameTestHelper helper) {
		ItemStack special = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
		special.set(TrimsGaloreComponents.STYLE.get(), new TrimStyleComponent(helper.getLevel().registryAccess()
			.lookupOrThrow(TrimStyle.KEY).getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id("magmatic")))));
		ItemStack out = result(helper, GametestItems.TEMPLATE, new ItemStack(Items.IRON_CHESTPLATE), special);
		assertPattern(helper, out, TEST_PATTERN, "special dust");
		helper.assertTrue(out.get(TrimsGaloreComponents.TRIM.get()).palette() instanceof PaletteSource.None, "special dust palette");
		helper.succeed();
	}

	@SharedTest
	public void sameTrimAgainGivesNoResult(GameTestHelper helper) {
		ItemStack base = new ItemStack(Items.IRON_CHESTPLATE);
		ItemStack first = result(helper, GametestItems.TEMPLATE, base, dust());
		helper.assertTrue(!first.isEmpty(), "first dust trim missing");
		helper.assertTrue(result(helper, GametestItems.TEMPLATE, first, dust()).isEmpty(), "same trim again gave a result");
		helper.succeed();
	}

	@SharedTest
	public void explicitRecipeWinsOverGenericOne(GameTestHelper helper) {
		ItemStack out = result(helper, GametestItems.TEMPLATE_EXPLICIT, new ItemStack(Items.IRON_CHESTPLATE), dust());
		assertPattern(helper, out, TrimPatterns.COAST, "explicit recipe (generic gave test_pattern?)");
		helper.succeed();
	}

	@SharedTest
	public void dustWithoutCompositionOrStyleGivesNothing(GameTestHelper helper) {
		helper.assertTrue(result(helper, GametestItems.TEMPLATE, new ItemStack(Items.IRON_CHESTPLATE),
			new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get())).isEmpty(), "empty dust made a trim");
		helper.succeed();
	}
}
