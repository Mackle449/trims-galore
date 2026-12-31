package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.pricing.PigmentTable;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;

public class SmithingGameTests {
	private static DustComposition goldDiamond() {
		return DustComposition.create(Map.of(TrimMaterials.GOLD, 630, TrimMaterials.DIAMOND, 210)).getOrThrow();
	}

	private static ItemStack dust(DustComposition composition) {
		ItemStack stack = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
		stack.set(TrimsGaloreComponents.DUST.get(), composition);
		return stack;
	}

	private static Holder<TrimPattern> pattern(RegistryAccess access, ResourceKey<TrimPattern> key) {
		return access.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(key);
	}

	private static Holder<TrimMaterial> material(RegistryAccess access, ResourceKey<TrimMaterial> key) {
		return access.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(key);
	}

	private static ItemStack template() {
		return new ItemStack(Items.BOLT_ARMOR_TRIM_SMITHING_TEMPLATE);
	}

	private static SmithingMenu menu(GameTestHelper helper, ServerPlayer player, ItemStack template, ItemStack base, ItemStack addition) {
		SmithingMenu menu = new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
		menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(template);
		menu.getSlot(SmithingMenu.BASE_SLOT).set(base);
		menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(addition);
		menu.slotsChanged(menu.getSlot(SmithingMenu.BASE_SLOT).container);
		return menu;
	}

	private static ItemStack dustTrimmed(GameTestHelper helper, DustComposition composition) {
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		armor.set(TrimsGaloreComponents.TRIM.get(), new TrimsGaloreTrim(
			pattern(helper.getLevel().registryAccess(), TrimPatterns.BOLT), new PaletteSource.Blend(composition), Optional.empty()));
		return armor;
	}

	@GameTest
	public void smithingDustGivesBlendTrim(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		SmithingMenu menu = menu(helper, player, template(), new ItemStack(Items.DIAMOND_CHESTPLATE), dust(goldDiamond()));
		ItemStack result = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
		helper.assertTrue(!result.isEmpty(), "no smithing result for dust");
		TrimsGaloreTrim trim = result.get(TrimsGaloreComponents.TRIM.get());
		helper.assertTrue(trim != null, "result has no trimsgalore:trim");
		helper.assertTrue(trim.palette().equals(new PaletteSource.Blend(goldDiamond())), "palette was " + trim.palette());
		helper.assertTrue(trim.pattern() instanceof PatternSource.Vanilla v && v.pattern().is(TrimPatterns.BOLT), "pattern was " + trim.pattern());
		helper.assertTrue(trim.style().isEmpty(), "style was " + trim.style());
		ArmorTrim vanilla = result.get(DataComponents.TRIM);
		helper.assertTrue(vanilla != null && vanilla.material().unwrapKey().equals(Optional.of(DustTrimRecipe.STAND_IN))
			&& vanilla.pattern().is(TrimPatterns.BOLT), "minecraft:trim was " + vanilla);
		helper.assertTrue(TrimResolver.resolve(result).orElseThrow().palette().equals(trim.palette()), "resolver lost our trim");
		helper.succeed();
	}

	@GameTest
	public void smithingDustRemovesStaleVanillaTrim(GameTestHelper helper) {
		RegistryAccess access = helper.getLevel().registryAccess();
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		armor.set(DataComponents.TRIM, new ArmorTrim(material(access, TrimMaterials.GOLD), pattern(access, TrimPatterns.BOLT)));
		ItemStack result = DustTrimRecipe.applyDust(armor, dust(goldDiamond()), pattern(access, TrimPatterns.BOLT));
		helper.assertTrue(result.has(TrimsGaloreComponents.TRIM.get()) && result.get(DataComponents.TRIM).material().is(DustTrimRecipe.STAND_IN),
			"stale vanilla trim kept");
		helper.succeed();
	}

	@GameTest
	public void takingResultConsumesOneDustAndOneTemplate(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		SmithingMenu menu = menu(helper, player, template().copyWithCount(3), new ItemStack(Items.IRON_CHESTPLATE),
			dust(goldDiamond()).copyWithCount(5));
		menu.clicked(SmithingMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
		ItemStack crafted = menu.getCarried();
		helper.assertTrue(crafted.has(TrimsGaloreComponents.TRIM.get()), "crafted " + crafted);
		int dust = menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).getItem().getCount();
		int templates = menu.getSlot(SmithingMenu.TEMPLATE_SLOT).getItem().getCount();
		helper.assertTrue(dust == 4, "dust left: " + dust);
		helper.assertTrue(templates == 2, "templates left: " + templates);
		helper.assertTrue(menu.getSlot(SmithingMenu.BASE_SLOT).getItem().isEmpty(), "base not consumed");
		helper.succeed();
	}

	@GameTest
	public void dustWithoutComponentIsRejected(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		SmithingMenu menu = menu(helper, player, template(), new ItemStack(Items.IRON_CHESTPLATE),
			new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get()));
		helper.assertTrue(menu.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "result for dust with no composition");
		helper.succeed();
	}

	@GameTest
	public void identicalDustTrimIsRejected(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		SmithingMenu menu = menu(helper, player, template(), dustTrimmed(helper, goldDiamond()), dust(goldDiamond()));
		helper.assertTrue(menu.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "identical trim produced a result");
		SmithingMenu different = menu(helper, player, template(), dustTrimmed(helper, goldDiamond()),
			dust(DustComposition.of(TrimMaterials.GOLD)));
		helper.assertTrue(!different.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "different composition rejected");
		helper.succeed();
	}

	@GameTest
	public void vanillaTrimDropsDustTrim(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		SmithingMenu menu = menu(helper, player, template(), dustTrimmed(helper, goldDiamond()), new ItemStack(Items.GOLD_INGOT));
		ItemStack result = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
		helper.assertTrue(!result.isEmpty(), "no vanilla result");
		ArmorTrim trim = result.get(DataComponents.TRIM);
		helper.assertTrue(trim != null && trim.material().is(TrimMaterials.GOLD), "vanilla trim: " + trim);
		helper.assertTrue(!result.has(TrimsGaloreComponents.TRIM.get()), "dust trim lingered");
		helper.succeed();
	}

	@GameTest
	public void everyVanillaMaterialReTrimsADustTrimWithTheSamePattern(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		ItemStack armor = DustTrimRecipe.applyDust(new ItemStack(Items.IRON_CHESTPLATE), dust(goldDiamond()),
			pattern(helper.getLevel().registryAccess(), TrimPatterns.BOLT));
		int tried = 0;
		for (Item item : BuiltInRegistries.ITEM) {
			ItemStack material = new ItemStack(item);
			Holder<TrimMaterial> provided = material.get(DataComponents.PROVIDES_TRIM_MATERIAL);
			if (provided == null || !provided.unwrapKey().orElseThrow().identifier().getNamespace().equals("minecraft")) {
				continue;
			}
			ItemStack result = menu(helper, player, template(), armor.copy(), material).getSlot(SmithingMenu.RESULT_SLOT).getItem();
			ArmorTrim trim = result.get(DataComponents.TRIM);
			helper.assertTrue(trim != null && trim.material().equals(provided) && trim.pattern().is(TrimPatterns.BOLT)
				&& !result.has(TrimsGaloreComponents.TRIM.get()), item + " gave " + trim);
			String text = tooltip(helper, result);
			helper.assertTrue(text.contains(provided.value().description().getString()), "vanilla lines missing:\n" + text);
			tried++;
		}
		helper.assertTrue(tried >= 11, "only " + tried + " materials");
		helper.succeed();
	}

	@GameTest
	public void dustTooltipHidesTheStandInAndItIsNoPigment(GameTestHelper helper) {
		ItemStack armor = DustTrimRecipe.applyDust(new ItemStack(Items.IRON_CHESTPLATE), dust(goldDiamond()),
			pattern(helper.getLevel().registryAccess(), TrimPatterns.BOLT));
		helper.assertTrue(armor.has(DataComponents.TRIM), "no minecraft:trim on " + armor);
		String text = tooltip(helper, armor);
		helper.assertTrue(text.indexOf("Upgrade:") == text.lastIndexOf("Upgrade:") && !text.contains("Trimming Dust")
			&& !text.contains("trim_material.trimsgalore.dust"), "vanilla lines shown:\n" + text);
		helper.assertTrue(text.indexOf("Gold Material") >= 0 && text.indexOf("Gold Material") < text.indexOf("When on"),
			"our lines not before the attributes:\n" + text);
		ItemStack ordinary = new ItemStack(Items.IRON_CHESTPLATE);
		ordinary.set(DataComponents.TRIM, new ArmorTrim(material(helper.getLevel().registryAccess(), TrimMaterials.GOLD),
			pattern(helper.getLevel().registryAccess(), TrimPatterns.BOLT)));
		String vanilla = tooltip(helper, ordinary);
		helper.assertTrue(vanilla.contains("Upgrade: \n Bolt Armor Trim\n Gold Material\n") && !vanilla.contains("Hold Shift"),
			"ordinary vanilla trim changed:\n" + vanilla);
		helper.assertTrue(!PigmentTable.current().pigments().containsKey(DustTrimRecipe.STAND_IN.identifier()), "stand-in has a pigment");
		helper.assertTrue(DustTrimRecipe.applyDust(armor, dust(goldDiamond()),
			pattern(helper.getLevel().registryAccess(), TrimPatterns.BOLT)).isEmpty(), "same dust again gave a result");
		GrindstoneMenu grindstone = new GrindstoneMenu(1, Knows.player(helper).getInventory(),
			ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
		grindstone.getSlot(GrindstoneMenu.INPUT_SLOT).set(armor.copy());
		grindstone.getSlot(GrindstoneMenu.ADDITIONAL_SLOT).set(ItemStack.EMPTY);
		ItemStack ground = grindstone.getSlot(GrindstoneMenu.RESULT_SLOT).getItem();
		helper.assertTrue(ground.is(Items.IRON_CHESTPLATE) && !ground.has(DataComponents.TRIM)
			&& !ground.has(TrimsGaloreComponents.TRIM.get()), "grindstone left " + ground.getComponentsPatch());
		helper.succeed();
	}

	/** A piece trimmed before minecraft:trim was written (our component only). */
	@GameTest
	public void wornOldDustTrimGainsTheVanillaTrimOnce(GameTestHelper helper) {
		ArmorStand stand = helper.spawn(EntityTypes.ARMOR_STAND, new BlockPos(1, 1, 1));
		stand.setItemSlot(EquipmentSlot.CHEST, dustTrimmed(helper, goldDiamond()));
		helper.runAfterDelay(3, () -> {
			ItemStack worn = stand.getItemBySlot(EquipmentSlot.CHEST);
			ArmorTrim trim = worn.get(DataComponents.TRIM);
			helper.assertTrue(trim != null && trim.material().is(DustTrimRecipe.STAND_IN) && trim.pattern().is(TrimPatterns.BOLT),
				"minecraft:trim was " + trim);
			ItemStack after = worn.copy();
			stand.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			stand.setItemSlot(EquipmentSlot.CHEST, worn);
			helper.runAfterDelay(3, () -> {
				helper.assertTrue(ItemStack.matches(after, stand.getItemBySlot(EquipmentSlot.CHEST)), "second equip changed the piece");
				helper.succeed();
			});
		});
	}

	private static String tooltip(GameTestHelper helper, ItemStack stack) {
		return String.join("\n", stack.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL)
			.stream().map(Component::getString).toList());
	}

	@GameTest
	public void dustTrimTooltipListsPatternAndMaterials(GameTestHelper helper) {
		ItemStack armor = dustTrimmed(helper, goldDiamond());
		List<Component> lines = armor.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL);
		String text = String.join("\n", lines.stream().map(Component::getString).toList());
		helper.assertTrue(text.contains("Upgrade:"), "no header in:\n" + text);
		helper.assertTrue(text.contains("Bolt"), "no pattern name in:\n" + text);
		helper.assertTrue(text.contains("75% ") && text.contains("Gold"), "no gold line in:\n" + text);
		helper.assertTrue(text.contains("25% ") && text.contains("Diamond"), "no diamond line in:\n" + text);
		helper.succeed();
	}
}
