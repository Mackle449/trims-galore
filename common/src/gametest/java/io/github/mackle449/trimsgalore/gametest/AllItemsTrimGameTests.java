package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.mortar.MortarRules;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.TrimMaterials;

/**
 * As with AllTheTrims, where every item is a trim material: the gametest data makes trimming dust and prismarine shard
 * (the additive of {@code gametest_prismarine}) trim materials.
 */
public class AllItemsTrimGameTests {
	private static Holder<TrimStyle> prismarine(GameTestHelper helper) {
		return helper.getLevel().registryAccess().lookupOrThrow(TrimStyle.KEY).getOrThrow(
			ResourceKey.create(TrimStyle.KEY, ResourceLocation.fromNamespaceAndPath("trimsgalore", "gametest_prismarine")));
	}

	private static ItemStack dust(GameTestHelper helper) {
		ItemStack stack = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
		stack.set(TrimsGaloreComponents.DUST.get(), DustComposition.of(TrimMaterials.GOLD));
		stack.set(TrimsGaloreComponents.STYLE.get(), new TrimStyleComponent(Optional.of(prismarine(helper)), false));
		return stack;
	}

	private static void assertSmithingKeepsDust(GameTestHelper helper, ItemStack template) {
		helper.assertTrue(TrimMaterials.getFromIngredient(helper.getLevel().registryAccess(), dust(helper)).isPresent(),
			"test data: dust is not a trim material");
		SmithingMenu menu = new SmithingMenu(1, Knows.player(helper).getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
		menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(template);
		menu.getSlot(SmithingMenu.BASE_SLOT).set(new ItemStack(Items.IRON_CHESTPLATE));
		menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(dust(helper));
		menu.slotsChanged(menu.getSlot(SmithingMenu.BASE_SLOT).container);
		ItemStack result = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
		TrimsGaloreTrim trim = result.get(TrimsGaloreComponents.TRIM.get());
		// A vanilla pattern also carries the stand-in minecraft:trim; a drawn design carries none.
		var vanilla = result.get(DataComponents.TRIM);
		helper.assertTrue(trim != null && (trim.pattern() instanceof PatternSource.Vanilla
			? vanilla != null && vanilla.material().is(DustTrimRecipe.STAND_IN) : vanilla == null), "got " + result.getComponentsPatch());
		helper.assertTrue(trim.palette().equals(new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD))), "palette was " + trim.palette());
		helper.assertTrue(trim.style().isPresent() && trim.style().get().equals(prismarine(helper)), "style was " + trim.style());
		helper.succeed();
	}

	@SharedTest
	public void smithingDustThatIsAMaterialGivesOurTrim(GameTestHelper helper) {
		assertSmithingKeepsDust(helper, new ItemStack(Items.BOLT_ARMOR_TRIM_SMITHING_TEMPLATE));
	}

	@SharedTest
	public void designWithDustThatIsAMaterialKeepsColorsAndStyle(GameTestHelper helper) {
		ItemStack written = new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get());
		written.set(TrimsGaloreComponents.DESIGN.get(),
			new TrimDesign(Optional.of("Test"), Cells.empty().with(22, 24, Cells.DRAWN), Cells.empty()));
		assertSmithingKeepsDust(helper, written);
	}

	@SharedTest
	public void additiveThatIsAMaterialStillStyles(GameTestHelper helper) {
		ItemStack additive = new ItemStack(Items.PRISMARINE_SHARD);
		helper.assertTrue(TrimMaterials.getFromIngredient(helper.getLevel().registryAccess(), additive).isPresent(),
			"test data: prismarine shard is not a trim material");
		MortarRules.Part part = MortarRules.part(additive, helper.getLevel().registryAccess());
		helper.assertTrue(part instanceof MortarRules.Part.Additive a && a.style().equals(prismarine(helper)), "part was " + part);
		helper.succeed();
	}
}
