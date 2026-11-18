package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import io.netty.buffer.Unpooled;

/** Phase 4 step 1: blank/copy crafting, design smithing, and design persistence. */
public class DesignGameTests {
	/** Chest front (body face, layer 1) and helmet front (head face, layer 1) drawn; boots and leggings empty. */
	private static TrimDesign design() {
		Cells l1 = Cells.empty().with(22, 24, Cells.DRAWN).with(12, 10, Cells.pinned(2));
		return new TrimDesign(Optional.of("Test"), l1, Cells.empty());
	}

	private static ItemStack written() {
		ItemStack stack = new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE);
		stack.set(TrimsGaloreComponents.DESIGN, design());
		return stack;
	}

	private static ItemStack blank() {
		return new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE);
	}

	private static DustComposition goldDiamond() {
		return DustComposition.create(Map.of(TrimMaterials.GOLD, 630, TrimMaterials.DIAMOND, 210)).getOrThrow();
	}

	private static ItemStack dust() {
		ItemStack stack = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
		stack.set(TrimsGaloreComponents.DUST, goldDiamond());
		return stack;
	}

	private static CraftingMenu craftingMenu(GameTestHelper helper, ServerPlayer player) {
		return new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
	}

	private static void setGrid(CraftingMenu menu, int gridIndex, ItemStack stack) {
		Slot slot = menu.getInputGridSlots().get(gridIndex);
		slot.container.setItem(slot.getContainerSlot(), stack);
		menu.slotsChanged(slot.container);
	}

	private static SmithingMenu smithing(GameTestHelper helper, ServerPlayer player, ItemStack template, ItemStack base, ItemStack addition) {
		SmithingMenu menu = new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
		menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(template);
		menu.getSlot(SmithingMenu.BASE_SLOT).set(base);
		menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(addition);
		menu.slotsChanged(menu.getSlot(SmithingMenu.BASE_SLOT).container);
		return menu;
	}

	@GameTest
	public void blankRecipeCrafts(GameTestHelper helper) {
		ItemStack u = new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE);
		ItemStack c = new ItemStack(Items.CRYING_OBSIDIAN);
		ItemStack o = new ItemStack(Items.POPPED_CHORUS_FRUIT);
		List<ItemStack> items = List.of(c, o, c.copy(), o.copy(), u, o.copy(), c.copy(), o.copy(), c.copy());
		CraftingInput input = CraftingInput.of(3, 3, items);
		RecipeHolder<CraftingRecipe> holder = helper.getLevel().recipeAccess()
			.getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElse(null);
		helper.assertTrue(holder != null, "blank recipe did not match");
		ItemStack out = holder.value().assemble(input);
		helper.assertTrue(out.is(TrimsGaloreItems.BLANK_TRIM_TEMPLATE) && out.getCount() == 1, "crafted " + out);
		// A swapped corner/edge does not match.
		List<ItemStack> wrong = new ArrayList<>(items);
		wrong.set(0, o.copy());
		helper.assertTrue(helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, wrong), helper.getLevel()).isEmpty(),
			"wrong layout matched");
		helper.succeed();
	}

	@GameTest
	public void copyGivesTwoIdenticalWrittenTemplates(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		CraftingMenu menu = craftingMenu(helper, player);
		for (int i = 0; i < 9; i++) {
			setGrid(menu, i, i == 1 ? written() : i == 4 ? blank() : new ItemStack(Items.DIAMOND));
		}
		menu.clicked(CraftingMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
		ItemStack crafted = menu.getCarried();
		helper.assertTrue(crafted.is(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE) && crafted.getCount() == 2, "crafted " + crafted);
		helper.assertTrue(design().equals(crafted.get(TrimsGaloreComponents.DESIGN)), "design changed by copy");
		helper.assertTrue(crafted.getHoverName().getString().equals("Test"), "copy lost the name: " + crafted.getHoverName().getString());
		helper.assertTrue(Boolean.TRUE.equals(crafted.get(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE)), "copy lost the glint");
		for (int i = 0; i < 9; i++) {
			helper.assertTrue(menu.getInputGridSlots().get(i).getItem().isEmpty(), "grid slot " + i + " not consumed");
		}
		helper.succeed();
	}

	@GameTest
	public void copyNeedsBlankAndDesign(GameTestHelper helper) {
		List<ItemStack> noBlank = new ArrayList<>();
		for (int i = 0; i < 9; i++) {
			noBlank.add(i == 1 ? written() : new ItemStack(Items.DIAMOND));
		}
		helper.assertTrue(helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, noBlank), helper.getLevel()).isEmpty(),
			"copied without a blank");
		List<ItemStack> noDesign = new ArrayList<>();
		for (int i = 0; i < 9; i++) {
			noDesign.add(i == 1 ? new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE) : i == 4 ? blank() : new ItemStack(Items.DIAMOND));
		}
		helper.assertTrue(helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, noDesign), helper.getLevel()).isEmpty(),
			"copied a template with no design");
		helper.succeed();
	}

	@GameTest
	public void smithingDesignWithDustGivesTrimAndConsumesTemplate(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		SmithingMenu menu = smithing(helper, player, written().copyWithCount(2), armor, dust());
		ItemStack result = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
		helper.assertTrue(!result.isEmpty(), "no result for design + chestplate + dust");
		TrimsGaloreTrim trim = result.get(TrimsGaloreComponents.TRIM);
		helper.assertTrue(trim != null && !result.has(DataComponents.TRIM), "trim component wrong on " + result);
		helper.assertTrue(trim.palette().equals(new PaletteSource.Blend(goldDiamond())), "palette was " + trim.palette());
		TrimDesign part = design().partFor(net.minecraft.world.entity.EquipmentSlot.CHEST).orElseThrow();
		helper.assertTrue(trim.pattern().equals(new PatternSource.Design(part)), "pattern was " + trim.pattern());
		// The chest part carries the chest cell only, not the helmet's.
		helper.assertTrue(part.layer1().get(12, 10) == 0 && part.layer1().get(22, 24) == Cells.DRAWN, "part cells wrong");
		menu.clicked(SmithingMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
		helper.assertTrue(menu.getCarried().has(TrimsGaloreComponents.TRIM), "taken stack lost the trim");
		int templates = menu.getSlot(SmithingMenu.TEMPLATE_SLOT).getItem().getCount();
		helper.assertTrue(templates == 1, "templates left: " + templates);
		helper.assertTrue(menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).getItem().isEmpty(), "dust not consumed");
		helper.succeed();
	}

	@GameTest
	public void smithingDesignWithMaterialGivesRefPalette(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		SmithingMenu menu = smithing(helper, player, written(), new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.GOLD_INGOT));
		ItemStack result = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
		helper.assertTrue(!result.isEmpty(), "no result for design + helmet + gold");
		TrimsGaloreTrim trim = result.get(TrimsGaloreComponents.TRIM);
		RegistryAccess access = helper.getLevel().registryAccess();
		var gold = access.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(TrimMaterials.GOLD).value().paletteId();
		helper.assertTrue(trim != null && trim.palette().equals(new PaletteSource.Ref(gold)), "trim was " + trim);
		helper.assertTrue(trim.pattern() instanceof PatternSource.Design, "pattern was " + trim.pattern());
		helper.assertTrue(!result.has(DataComponents.TRIM), "kept minecraft:trim");
		helper.succeed();
	}

	@GameTest
	public void emptyDesignPartDoesNotMatch(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		// The design has nothing on the leggings or boots.
		for (Item armor : new Item[] {Items.IRON_LEGGINGS, Items.IRON_BOOTS}) {
			SmithingMenu menu = smithing(helper, player, written(), new ItemStack(armor), dust());
			helper.assertTrue(menu.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "matched " + armor);
		}
		SmithingMenu helmet = smithing(helper, player, written(), new ItemStack(Items.IRON_HELMET), dust());
		helper.assertTrue(!helmet.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "helmet part did not match");
		// A written template with no design never matches.
		SmithingMenu none = smithing(helper, player, new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE), new ItemStack(Items.IRON_HELMET), dust());
		helper.assertTrue(none.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "matched without a design");
		helper.succeed();
	}

	@GameTest
	public void writtenTemplateSurvivesSaveLoadAndStream(GameTestHelper helper) {
		RegistryAccess access = helper.getLevel().registryAccess();
		var ops = access.createSerializationContext(NbtOps.INSTANCE);
		Tag saved = ItemStack.CODEC.encodeStart(ops, written()).getOrThrow();
		ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
		helper.assertTrue(design().equals(loaded.get(TrimsGaloreComponents.DESIGN)), "design changed across save/load");

		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
		ItemStack.STREAM_CODEC.encode(buf, written());
		helper.assertTrue(design().equals(ItemStack.STREAM_CODEC.decode(buf).get(TrimsGaloreComponents.DESIGN)), "design changed on the wire");

		List<Component> lines = written().getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL);
		helper.assertTrue(lines.stream().anyMatch(l -> l.getString().contains("Test")), "tooltip lacks the design name: " + lines);
		helper.succeed();
	}

	@GameTest
	public void designedArmorSurvivesSaveLoadAndStream(GameTestHelper helper) {
		RegistryAccess access = helper.getLevel().registryAccess();
		var ops = access.createSerializationContext(NbtOps.INSTANCE);
		TrimDesign part = design().partFor(net.minecraft.world.entity.EquipmentSlot.CHEST).orElseThrow();
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		armor.set(TrimsGaloreComponents.TRIM, new TrimsGaloreTrim(new PatternSource.Design(part), new PaletteSource.Blend(goldDiamond()), Optional.empty()));

		Tag saved = ItemStack.CODEC.encodeStart(ops, armor).getOrThrow();
		ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
		helper.assertTrue(armor.get(TrimsGaloreComponents.TRIM).equals(loaded.get(TrimsGaloreComponents.TRIM)), "trim changed across save/load");
		helper.assertTrue(TrimResolver.resolve(loaded).orElseThrow().pattern().equals(new PatternSource.Design(part)), "resolved pattern differs");

		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
		ItemStack.STREAM_CODEC.encode(buf, armor);
		helper.assertTrue(armor.get(TrimsGaloreComponents.TRIM).equals(ItemStack.STREAM_CODEC.decode(buf).get(TrimsGaloreComponents.TRIM)),
			"trim changed on the wire");

		List<Component> lines = armor.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL);
		helper.assertTrue(lines.stream().anyMatch(l -> l.getString().contains("Test")), "armor tooltip lacks the design name: " + lines);
		helper.succeed();
	}

	@GameTest
	public void bareVanillaPatternIdStillDecodes(GameTestHelper helper) {
		RegistryAccess access = helper.getLevel().registryAccess();
		var ops = access.createSerializationContext(NbtOps.INSTANCE);
		Holder<TrimPattern> bolt = access.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.BOLT);
		// What every save before designs holds: pattern is a bare id string.
		Tag old = TrimsGaloreTrim.CODEC.encodeStart(ops, new TrimsGaloreTrim(bolt, new PaletteSource.None(), Optional.empty())).getOrThrow();
		helper.assertTrue(old instanceof net.minecraft.nbt.CompoundTag c && c.get("pattern") instanceof net.minecraft.nbt.StringTag,
			"vanilla pattern should still be written as a bare id: " + old);
		TrimsGaloreTrim decoded = TrimsGaloreTrim.CODEC.parse(ops, old).getOrThrow();
		helper.assertTrue(decoded.pattern().equals(new PatternSource.Vanilla(bolt)), "bare id decoded to " + decoded.pattern());
		helper.succeed();
	}
}
