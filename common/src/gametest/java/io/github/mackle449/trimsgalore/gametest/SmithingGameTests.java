package io.github.mackle449.trimsgalore.gametest;

import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.RegistryOps;
import net.minecraft.nbt.NbtOps;
import io.github.mackle449.trimsgalore.trim.ResolvedTrim;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import io.github.mackle449.trimsgalore.trim.CoalMaterial;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPattern;
import net.minecraft.world.item.armortrim.TrimPatterns;

public class SmithingGameTests {
	private static DustComposition goldDiamond() {
		return DustComposition.create(Map.of(TrimMaterials.GOLD, 630, TrimMaterials.DIAMOND, 210)).getOrThrow(false, e -> {
		});
	}

	private static ItemStack dust(DustComposition composition) {
		ItemStack stack = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
		TrimsGaloreComponents.DUST.set(stack, composition);
		return stack;
	}

	private static Holder<TrimPattern> pattern(RegistryAccess access, ResourceKey<TrimPattern> key) {
		return access.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(key);
	}

	private static Holder<TrimMaterial> material(RegistryAccess access, ResourceKey<TrimMaterial> key) {
		return access.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(key);
	}

	private static ItemStack template() {
		return new ItemStack(Items.WILD_ARMOR_TRIM_SMITHING_TEMPLATE);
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
		TrimsGaloreComponents.TRIM.set(armor, new TrimsGaloreTrim(
			pattern(helper.getLevel().registryAccess(), TrimPatterns.WILD), new PaletteSource.Blend(composition), Optional.empty()));
		return armor;
	}

	@SharedTest
	public void smithingDustGivesBlendTrim(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		SmithingMenu menu = menu(helper, player, template(), new ItemStack(Items.DIAMOND_CHESTPLATE), dust(goldDiamond()));
		ItemStack result = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
		helper.assertTrue(!result.isEmpty(), "no smithing result for dust");
		TrimsGaloreTrim trim = TrimsGaloreComponents.TRIM.get(result);
		helper.assertTrue(trim != null, "result has no trimsgalore:trim");
		helper.assertTrue(trim.palette().equals(new PaletteSource.Blend(goldDiamond())), "palette was " + trim.palette());
		helper.assertTrue(trim.pattern() instanceof PatternSource.Vanilla v && v.pattern().is(TrimPatterns.WILD), "pattern was " + trim.pattern());
		helper.assertTrue(trim.style().isEmpty(), "style was " + trim.style());
		ArmorTrim vanilla = VanillaTrim.get(result);
		helper.assertTrue(vanilla != null && vanilla.material().is(DustTrimRecipe.STAND_IN) && vanilla.pattern().is(TrimPatterns.WILD),
			"vanilla trim was " + vanilla);
		helper.assertTrue(TrimResolver.resolve(result).orElseThrow().palette().equals(trim.palette()), "resolver lost our trim");
		helper.succeed();
	}

	/** Coal is its material's ingredient, charcoal gives it through {@code TrimMaterialsMixin}: vanilla's own recipe takes both. */
	@SharedTest
	public void coalAndCharcoalTrimInTheVanillaRecipe(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		for (Item item : new Item[] {Items.COAL, Items.CHARCOAL}) {
			SmithingMenu menu = menu(helper, player, template(), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(item));
			helper.assertTrue(menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).mayPlace(new ItemStack(item)), "slot refuses " + item);
			menu.clicked(SmithingMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
			ArmorTrim trim = VanillaTrim.get(menu.getCarried());
			helper.assertTrue(trim != null && trim.material().is(CoalMaterial.KEY), item + " gave " + menu.getCarried() + " " + trim);
			menu.setCarried(ItemStack.EMPTY);
		}
		helper.succeed();
	}

	@SharedTest
	public void smithingDustRemovesStaleVanillaTrim(GameTestHelper helper) {
		RegistryAccess access = helper.getLevel().registryAccess();
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		VanillaTrim.set(armor, new ArmorTrim(material(access, TrimMaterials.GOLD), pattern(access, TrimPatterns.WILD)));
		ItemStack result = DustTrimRecipe.applyDust(armor, dust(goldDiamond()), pattern(access, TrimPatterns.WILD));
		helper.assertTrue(TrimsGaloreComponents.TRIM.has(result) && VanillaTrim.get(result).material().is(DustTrimRecipe.STAND_IN), "stale vanilla trim kept");
		helper.succeed();
	}

	@SharedTest
	public void takingResultConsumesOneDustAndOneTemplate(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		SmithingMenu menu = menu(helper, player, template().copyWithCount(3), new ItemStack(Items.IRON_CHESTPLATE),
			dust(goldDiamond()).copyWithCount(5));
		menu.clicked(SmithingMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
		ItemStack crafted = menu.getCarried();
		helper.assertTrue(TrimsGaloreComponents.TRIM.has(crafted), "crafted " + crafted);
		int dust = menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).getItem().getCount();
		int templates = menu.getSlot(SmithingMenu.TEMPLATE_SLOT).getItem().getCount();
		helper.assertTrue(dust == 4, "dust left: " + dust);
		helper.assertTrue(templates == 2, "templates left: " + templates);
		helper.assertTrue(menu.getSlot(SmithingMenu.BASE_SLOT).getItem().isEmpty(), "base not consumed");
		helper.succeed();
	}

	@SharedTest
	public void dustWithoutComponentIsRejected(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		SmithingMenu menu = menu(helper, player, template(), new ItemStack(Items.IRON_CHESTPLATE),
			new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get()));
		helper.assertTrue(menu.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "result for dust with no composition");
		helper.succeed();
	}

	@SharedTest
	public void identicalDustTrimIsRejected(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		SmithingMenu menu = menu(helper, player, template(), dustTrimmed(helper, goldDiamond()), dust(goldDiamond()));
		helper.assertTrue(menu.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "identical trim produced a result");
		SmithingMenu different = menu(helper, player, template(), dustTrimmed(helper, goldDiamond()),
			dust(DustComposition.of(TrimMaterials.GOLD)));
		helper.assertTrue(!different.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "different composition rejected");
		helper.succeed();
	}

	@SharedTest
	public void vanillaTrimDropsDustTrim(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		SmithingMenu menu = menu(helper, player, template(), dustTrimmed(helper, goldDiamond()), new ItemStack(Items.GOLD_INGOT));
		ItemStack result = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
		helper.assertTrue(!result.isEmpty(), "no vanilla result");
		ArmorTrim trim = VanillaTrim.get(result);
		helper.assertTrue(trim != null && trim.material().is(TrimMaterials.GOLD), "vanilla trim: " + trim);
		helper.assertTrue(!TrimsGaloreComponents.TRIM.has(result), "dust trim lingered");
		helper.succeed();
	}

	@SharedTest
	public void everyVanillaMaterialReTrimsADustTrimWithTheSamePattern(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		ItemStack armor = DustTrimRecipe.applyDust(new ItemStack(Items.IRON_CHESTPLATE), dust(goldDiamond()),
			pattern(helper.getLevel().registryAccess(), TrimPatterns.WILD));
		int tried = 0;
		for (Item item : BuiltInRegistries.ITEM) {
			ItemStack material = new ItemStack(item);
			var provided = TrimMaterials.getFromIngredient(helper.getLevel().registryAccess(), material).orElse(null);
			if (provided == null || !provided.key().location().getNamespace().equals("minecraft")) {
				continue;
			}
			ItemStack result = menu(helper, player, template(), armor.copy(), material).getSlot(SmithingMenu.RESULT_SLOT).getItem();
			ArmorTrim trim = VanillaTrim.get(result);
			helper.assertTrue(trim != null && trim.material().equals(provided) && trim.pattern().is(TrimPatterns.WILD)
				&& !TrimsGaloreComponents.TRIM.has(result), item + " gave " + trim);
			String text = tooltip(helper, result);
			helper.assertTrue(text.contains(provided.value().description().getString()), "vanilla lines missing:\n" + text);
			tried++;
		}
		helper.assertTrue(tried >= 10, "only " + tried + " materials");
		helper.succeed();
	}

	@SharedTest
	public void dustTooltipHidesTheStandInAndItIsNoPigment(GameTestHelper helper) {
		ItemStack armor = DustTrimRecipe.applyDust(new ItemStack(Items.IRON_CHESTPLATE), dust(goldDiamond()),
			pattern(helper.getLevel().registryAccess(), TrimPatterns.WILD));
		helper.assertTrue(VanillaTrim.has(armor), "no minecraft:trim on " + armor);
		String text = tooltip(helper, armor);
		helper.assertTrue(text.indexOf("Upgrade:") == text.lastIndexOf("Upgrade:") && !text.contains("Trimming Dust")
			&& !text.contains("trim_material.trimsgalore.dust"), "vanilla lines shown:\n" + text);
		helper.assertTrue(text.indexOf("Gold Material") >= 0 && text.indexOf("Gold Material") < text.indexOf("When on"),
			"our lines not before the attributes:\n" + text);
		ItemStack ordinary = new ItemStack(Items.IRON_CHESTPLATE);
		VanillaTrim.set(ordinary, new ArmorTrim(material(helper.getLevel().registryAccess(), TrimMaterials.GOLD),
			pattern(helper.getLevel().registryAccess(), TrimPatterns.WILD)));
		String vanilla = tooltip(helper, ordinary);
		helper.assertTrue(vanilla.contains("Upgrade: \n Wild Armor Trim\n Gold Material\n") && !vanilla.contains("Hold Shift"),
			"ordinary vanilla trim changed:\n" + vanilla);
		helper.assertTrue(!PigmentTable.current().pigments().containsKey(DustTrimRecipe.STAND_IN.location()), "stand-in has a pigment");
		helper.assertTrue(DustTrimRecipe.applyDust(armor, dust(goldDiamond()),
			pattern(helper.getLevel().registryAccess(), TrimPatterns.WILD)).isEmpty(), "same dust again gave a result");
		GrindstoneMenu grindstone = new GrindstoneMenu(1, Knows.player(helper).getInventory(),
			ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
		grindstone.getSlot(GrindstoneMenu.INPUT_SLOT).set(armor.copy());
		grindstone.getSlot(GrindstoneMenu.ADDITIONAL_SLOT).set(ItemStack.EMPTY);
		ItemStack ground = grindstone.getSlot(GrindstoneMenu.RESULT_SLOT).getItem();
		helper.assertTrue(ground.is(Items.IRON_CHESTPLATE) && !VanillaTrim.has(ground)
			&& !TrimsGaloreComponents.TRIM.has(ground), "grindstone left " + ground.getTag());
		helper.succeed();
	}

	/** A piece trimmed before minecraft:trim was written (our component only). */
	@SharedTest
	public void wornOldDustTrimGainsTheVanillaTrimOnce(GameTestHelper helper) {
		ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(1, 1, 1));
		stand.setItemSlot(EquipmentSlot.CHEST, dustTrimmed(helper, goldDiamond()));
		helper.runAfterDelay(20, () -> { // a fresh test chunk may not tick entities at once
			ItemStack worn = stand.getItemBySlot(EquipmentSlot.CHEST);
			ArmorTrim trim = VanillaTrim.get(worn);
			helper.assertTrue(trim != null && trim.material().is(DustTrimRecipe.STAND_IN) && trim.pattern().is(TrimPatterns.WILD),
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
		return String.join("\n", Tooltips.of(helper, stack, Knows.player(helper)).stream().map(Component::getString).toList());
	}

	@SharedTest
	public void dustTrimTooltipListsPatternAndMaterials(GameTestHelper helper) {
		ItemStack armor = dustTrimmed(helper, goldDiamond());
		List<Component> lines = Tooltips.of(helper, armor, Knows.player(helper));
		String text = String.join("\n", lines.stream().map(Component::getString).toList());
		helper.assertTrue(text.contains("Upgrade:"), "no header in:\n" + text);
		helper.assertTrue(text.contains("Wild"), "no pattern name in:\n" + text);
		helper.assertTrue(text.contains("75% ") && text.contains("Gold"), "no gold line in:\n" + text);
		helper.assertTrue(text.contains("25% ") && text.contains("Diamond"), "no diamond line in:\n" + text);
		helper.succeed();
	}

	private static ItemStack craftAtTable(GameTestHelper helper, ItemStack base, ItemStack addition) {
		ServerPlayer player = Knows.player(helper);
		SmithingMenu menu = menu(helper, player, template(), base, addition);
		menu.clicked(SmithingMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
		return menu.getCarried();
	}

	/** Whichever trim goes on last is the only one left on the piece. */
	@SharedTest
	public void vanillaAndOurTrimsReplaceEachOtherAtTheTable(GameTestHelper helper) {
		ItemStack ours = craftAtTable(helper, new ItemStack(Items.IRON_CHESTPLATE), dust(goldDiamond()));
		helper.assertTrue(TrimsGaloreComponents.TRIM.has(ours) && VanillaTrim.get(ours).material().is(DustTrimRecipe.STAND_IN), "dust on plain: " + ours.getTag());

		ItemStack vanilla = craftAtTable(helper, ours, new ItemStack(Items.EMERALD));
		helper.assertTrue(VanillaTrim.has(vanilla) && !TrimsGaloreComponents.TRIM.has(vanilla), "vanilla over ours: " + vanilla.getTag());
		ResolvedTrim resolved = TrimResolver.resolve(vanilla).orElse(null);
		helper.assertTrue(resolved != null && resolved.palette() instanceof PaletteSource.Ref, "resolves to " + resolved);

		ItemStack again = craftAtTable(helper, vanilla, dust(goldDiamond()));
		helper.assertTrue(TrimsGaloreComponents.TRIM.has(again) && VanillaTrim.get(again).material().is(DustTrimRecipe.STAND_IN), "ours over vanilla: " + again.getTag());
		helper.assertTrue(TrimResolver.resolve(again).orElseThrow().palette().equals(new PaletteSource.Blend(goldDiamond())), "resolves to " + again.getTag());
		helper.succeed();
	}

	/**
	 * Item data needs the server's registries to be read ({@code RegistryView}); without them trims vanish silently. A
	 * stack from a command and one from a loot table are read back, and the smithing recipe reads the given one.
	 */
	@SharedTest
	public void aTrimIsReadThroughACommandARecipeAndALootTable(GameTestHelper helper) {
		RegistryAccess access = helper.getLevel().registryAccess();
		TrimsGaloreTrim trim = new TrimsGaloreTrim(pattern(access, TrimPatterns.WILD), new PaletteSource.Blend(goldDiamond()), Optional.empty());
		String tag = TrimsGaloreTrim.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE, access), trim).getOrThrow(false, e -> {
		}).getAsString();
		ServerPlayer player = Knows.player(helper);
		var server = helper.getLevel().getServer();
		server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(2),
			"give @s minecraft:iron_chestplate{\"trimsgalore:trim\":" + tag + "}");
		ItemStack given = player.getInventory().items.stream().filter(s -> s.is(Items.IRON_CHESTPLATE)).findFirst().orElse(ItemStack.EMPTY);
		helper.assertTrue(trim.equals(TrimsGaloreComponents.TRIM.get(given)), "after /give: " + given.getTag());

		helper.assertTrue(menu(helper, player, template(), given.copy(), dust(goldDiamond())).getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(),
			"the recipe did not read the trim the piece already has");

		var table = server.getLootData().getLootTable(new ResourceLocation("trimsgalore-gametest", "trimmed_chestplate"));
		var rolled = table.getRandomItems(new LootParams.Builder(helper.getLevel()).create(LootContextParamSets.EMPTY));
		helper.assertTrue(rolled.size() == 1, "rolled " + rolled);
		TrimsGaloreTrim looted = TrimsGaloreComponents.TRIM.get(rolled.get(0));
		helper.assertTrue(looted != null && looted.palette().equals(new PaletteSource.Ref(new ResourceLocation("trim_base"))),
			"from the loot table: " + rolled.get(0).getTag());
		helper.succeed();
	}
}
