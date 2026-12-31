package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.mortar.MortarRules;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;

/**
 * As with AllTheTrims, where every item is a trim material: the test stacks carry a material component. Loader-neutral:
 * the NeoForge smoke tests compile this file too.
 */
public final class AllItemsTrim {
	private AllItemsTrim() {
	}

	private static Holder<TrimStyle> pulsing(GameTestHelper helper) {
		return helper.getLevel().registryAccess().lookupOrThrow(TrimStyle.KEY)
			.getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id("pulsing")));
	}

	private static ItemStack asMaterial(GameTestHelper helper, ItemStack stack) {
		Holder<TrimMaterial> diamond = helper.getLevel().registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(TrimMaterials.DIAMOND);
		stack.set(DataComponents.PROVIDES_TRIM_MATERIAL, diamond);
		return stack;
	}

	public static void designWithDustThatIsAMaterial(GameTestHelper helper, ServerPlayer player) {
		ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
		dust.set(TrimsGaloreComponents.DUST.get(), DustComposition.of(TrimMaterials.GOLD));
		dust.set(TrimsGaloreComponents.STYLE.get(), new TrimStyleComponent(Optional.of(pulsing(helper)), false));
		ItemStack written = new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get());
		written.set(TrimsGaloreComponents.DESIGN.get(),
			new TrimDesign(Optional.of("Test"), Cells.empty().with(22, 24, Cells.DRAWN), Cells.empty()));
		SmithingMenu menu = new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
		menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(written);
		menu.getSlot(SmithingMenu.BASE_SLOT).set(new ItemStack(Items.IRON_CHESTPLATE));
		menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(asMaterial(helper, dust));
		menu.slotsChanged(menu.getSlot(SmithingMenu.BASE_SLOT).container);
		ItemStack result = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
		TrimsGaloreTrim trim = result.get(TrimsGaloreComponents.TRIM.get());
		helper.assertTrue(trim != null && !result.has(DataComponents.TRIM), "expected our trim only, got " + result.getComponentsPatch());
		helper.assertTrue(trim.palette().equals(new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD))), "palette was " + trim.palette());
		helper.assertTrue(trim.style().isPresent() && trim.style().get().equals(pulsing(helper)), "style was " + trim.style());
		helper.succeed();
	}

	public static void additiveThatIsAMaterial(GameTestHelper helper) {
		MortarRules.Part part = MortarRules.part(asMaterial(helper, new ItemStack(Items.BLAZE_POWDER)), helper.getLevel().registryAccess());
		helper.assertTrue(part instanceof MortarRules.Part.Additive a && a.style().equals(pulsing(helper)), "part was " + part);
		helper.succeed();
	}
}
