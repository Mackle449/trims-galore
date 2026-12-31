package io.github.mackle449.trimsgalore.gametest;

import net.minecraft.resources.RegistryOps;
import net.minecraft.nbt.CompoundTag;
import io.github.mackle449.trimsgalore.trim.PaletteIds;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import io.github.mackle449.trimsgalore.trim.TrimTooltip;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPattern;
import net.minecraft.world.item.armortrim.TrimPatterns;

/** Phase 4 step 1: blank/copy crafting, design smithing, and design persistence. */
public class DesignGameTests {
	/** Chest front (body face, layer 1) and helmet front (head face, layer 1) drawn; boots and leggings empty. */
	private static TrimDesign design() {
		Cells l1 = Cells.empty().with(22, 24, Cells.DRAWN).with(12, 10, Cells.pinned(2));
		return new TrimDesign(Optional.of("Test"), l1, Cells.empty());
	}

	private static ItemStack written() {
		ItemStack stack = new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get());
		TrimsGaloreComponents.DESIGN.set(stack, design());
		return stack;
	}

	private static ItemStack blank() {
		return new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get());
	}

	private static DustComposition goldDiamond() {
		return DustComposition.create(Map.of(TrimMaterials.GOLD, 630, TrimMaterials.DIAMOND, 210)).getOrThrow(false, e -> {
		});
	}

	private static ItemStack dust() {
		ItemStack stack = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
		TrimsGaloreComponents.DUST.set(stack, goldDiamond());
		return stack;
	}

	private static CraftingMenu craftingMenu(GameTestHelper helper, ServerPlayer player) {
		return new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
	}

	private static void setGrid(CraftingMenu menu, int gridIndex, ItemStack stack) {
		Slot slot = menu.getSlot(1 + gridIndex);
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

	@SharedTest
	public void blankRecipeCrafts(GameTestHelper helper) {
		ItemStack u = new ItemStack(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE);
		ItemStack c = new ItemStack(Items.CRYING_OBSIDIAN);
		ItemStack o = ItemStack.EMPTY;
		List<ItemStack> items = List.of(o, c, o, c.copy(), u, c.copy(), o, c.copy(), o);
		CraftingContainer input = Stacks.grid(3, 3, items);
		CraftingRecipe holder = helper.getLevel().getRecipeManager()
			.getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElse(null);
		helper.assertTrue(holder != null, "blank recipe did not match");
		ItemStack out = holder.assemble(input, helper.getLevel().registryAccess());
		helper.assertTrue(out.is(TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get()) && out.getCount() == 1, "crafted " + out);
		// A swapped corner/edge does not match.
		List<ItemStack> wrong = new ArrayList<>(items);
		wrong.set(0, c.copy());
		helper.assertTrue(helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, Stacks.grid(3, 3, wrong), helper.getLevel()).isEmpty(),
			"wrong layout matched");
		helper.succeed();
	}

	@SharedTest
	public void copyGivesTwoIdenticalWrittenTemplates(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		CraftingMenu menu = craftingMenu(helper, player);
		for (int i = 0; i < 9; i++) {
			setGrid(menu, i, i == 1 ? written() : i == 4 ? new ItemStack(Items.CRYING_OBSIDIAN) : new ItemStack(Items.DIAMOND));
		}
		menu.clicked(CraftingMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
		ItemStack crafted = menu.getCarried();
		helper.assertTrue(crafted.is(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get()) && crafted.getCount() == 2, "crafted " + crafted);
		helper.assertTrue(design().equals(TrimsGaloreComponents.DESIGN.get(crafted)), "design changed by copy");
		helper.assertTrue(crafted.getHoverName().getString().equals("Test"), "copy lost the name: " + crafted.getHoverName().getString());
		helper.assertTrue(crafted.hasFoil(), "copy lost the glint");
		for (int i = 0; i < 9; i++) {
			helper.assertTrue(menu.getSlot(1 + i).getItem().isEmpty(), "grid slot " + i + " not consumed");
		}
		helper.succeed();
	}

	private static List<ItemStack> copyGrid(ItemStack top, ItemStack middle) {
		List<ItemStack> grid = new ArrayList<>();
		for (int i = 0; i < 9; i++) {
			grid.add(i == 1 ? top : i == 4 ? middle : new ItemStack(Items.DIAMOND));
		}
		return grid;
	}

	private static boolean matchesCrafting(GameTestHelper helper, List<ItemStack> grid) {
		return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, Stacks.grid(3, 3, grid), helper.getLevel()).isPresent();
	}

	@SharedTest
	public void copyOfABlankGivesTwoBlanks(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		CraftingMenu menu = craftingMenu(helper, player);
		List<ItemStack> grid = copyGrid(blank(), new ItemStack(Items.CRYING_OBSIDIAN));
		for (int i = 0; i < 9; i++) {
			setGrid(menu, i, grid.get(i));
		}
		menu.clicked(CraftingMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
		ItemStack crafted = menu.getCarried();
		helper.assertTrue(crafted.is(TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get()) && crafted.getCount() == 2, "crafted " + crafted);
		for (int i = 0; i < 9; i++) {
			helper.assertTrue(menu.getSlot(1 + i).getItem().isEmpty(), "grid slot " + i + " not consumed");
		}
		helper.succeed();
	}

	@SharedTest
	public void copyNeedsObsidianAndADesign(GameTestHelper helper) {
		ItemStack obsidian = new ItemStack(Items.CRYING_OBSIDIAN);
		// The old layout (a blank template as the middle block) gives nothing, for a written or a blank template on top.
		helper.assertTrue(!matchesCrafting(helper, copyGrid(written(), blank())), "old layout copied a written template");
		helper.assertTrue(!matchesCrafting(helper, copyGrid(blank(), blank())), "old layout copied a blank");
		helper.assertTrue(!matchesCrafting(helper, copyGrid(written(), new ItemStack(Items.DIAMOND))), "copied without obsidian");
		helper.assertTrue(!matchesCrafting(helper, copyGrid(new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get()), obsidian)),
			"copied a template with no design");
		helper.assertTrue(!matchesCrafting(helper, copyGrid(new ItemStack(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE), obsidian)),
			"copied a vanilla template");
		helper.assertTrue(matchesCrafting(helper, copyGrid(written(), obsidian)), "written copy did not match");
		helper.assertTrue(matchesCrafting(helper, copyGrid(blank(), obsidian)), "blank copy did not match");
		helper.succeed();
	}

	@SharedTest
	public void obsidianConfigSwapsTheCopyBlock(GameTestHelper helper) {
		ItemStack crying = new ItemStack(Items.CRYING_OBSIDIAN);
		ItemStack plain = new ItemStack(Items.OBSIDIAN);
		io.github.mackle449.trimsgalore.config.TrimsGaloreConfig.setUseObsidian(true);
		try {
			helper.assertTrue(matchesCrafting(helper, copyGrid(written(), plain)), "obsidian copy did not match with the flag on");
			helper.assertTrue(!matchesCrafting(helper, copyGrid(written(), crying)), "crying obsidian copy matched with the flag on");
		} finally {
			io.github.mackle449.trimsgalore.config.TrimsGaloreConfig.setUseObsidian(false);
		}
		helper.assertTrue(matchesCrafting(helper, copyGrid(written(), crying)), "default copy broke");
		helper.assertTrue(!matchesCrafting(helper, copyGrid(written(), plain)), "obsidian copy matched by default");
		helper.succeed();
	}

	@SharedTest
	public void stationRecipeTakesAnyMixOfTemplates(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		ItemStack shards = new ItemStack(TrimsGaloreItems.TRIM_SHARDS.get());
		ItemStack table = new ItemStack(Items.SMITHING_TABLE);
		ItemStack[] templates = {new ItemStack(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE), blank(), written(), new ItemStack(Items.WILD_ARMOR_TRIM_SMITHING_TEMPLATE)};
		CraftingMenu menu = craftingMenu(helper, player);
		for (int i = 0; i < 9; i++) {
			// S T S / T B T / S T S, the four T slots take the four different kinds of template.
			ItemStack stack = i == 4 ? table.copy() : i % 2 == 0 ? shards.copy() : templates[i / 2].copy();
			setGrid(menu, i, stack);
		}
		menu.clicked(CraftingMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
		ItemStack crafted = menu.getCarried();
		helper.assertTrue(crafted.is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(TrimsGalore.id("trimming_station"))), "crafted " + crafted);
		// A non-template in a T slot, or a missing shard, does not match.
		List<ItemStack> grid = new ArrayList<>();
		for (int i = 0; i < 9; i++) {
			grid.add(i == 4 ? table.copy() : i % 2 == 0 ? shards.copy() : new ItemStack(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE));
		}
		helper.assertTrue(matchesCrafting(helper, grid), "plain vanilla templates did not match");
		grid.set(3, new ItemStack(Items.PAPER));
		helper.assertTrue(!matchesCrafting(helper, grid), "paper matched as a template");
		grid.set(3, new ItemStack(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE));
		grid.set(0, ItemStack.EMPTY);
		helper.assertTrue(!matchesCrafting(helper, grid), "matched without a shard");
		helper.succeed();
	}

	@SharedTest
	public void smithingDesignWithDustGivesTrimAndConsumesTemplate(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		SmithingMenu menu = smithing(helper, player, written().copyWithCount(2), armor, dust());
		ItemStack result = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
		helper.assertTrue(!result.isEmpty(), "no result for design + chestplate + dust");
		TrimsGaloreTrim trim = TrimsGaloreComponents.TRIM.get(result);
		helper.assertTrue(trim != null && !VanillaTrim.has(result), "trim component wrong on " + result);
		helper.assertTrue(trim.palette().equals(new PaletteSource.Blend(goldDiamond())), "palette was " + trim.palette());
		TrimDesign part = design().partFor(net.minecraft.world.entity.EquipmentSlot.CHEST).orElseThrow();
		helper.assertTrue(trim.pattern().equals(new PatternSource.Design(part)), "pattern was " + trim.pattern());
		// The chest part carries the chest cell only, not the helmet's.
		helper.assertTrue(part.layer1().get(12, 10) == 0 && part.layer1().get(22, 24) == Cells.DRAWN, "part cells wrong");
		menu.clicked(SmithingMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
		helper.assertTrue(TrimsGaloreComponents.TRIM.has(menu.getCarried()), "taken stack lost the trim");
		int templates = menu.getSlot(SmithingMenu.TEMPLATE_SLOT).getItem().getCount();
		helper.assertTrue(templates == 1, "templates left: " + templates);
		helper.assertTrue(menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).getItem().isEmpty(), "dust not consumed");
		helper.succeed();
	}

	@SharedTest
	public void smithingDesignWithMaterialGivesRefPalette(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		SmithingMenu menu = smithing(helper, player, written(), new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.GOLD_INGOT));
		ItemStack result = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
		helper.assertTrue(!result.isEmpty(), "no result for design + helmet + gold");
		TrimsGaloreTrim trim = TrimsGaloreComponents.TRIM.get(result);
		RegistryAccess access = helper.getLevel().registryAccess();
		var gold = PaletteIds.of(access.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(TrimMaterials.GOLD));
		helper.assertTrue(trim != null && trim.palette().equals(new PaletteSource.Ref(gold)), "trim was " + trim);
		helper.assertTrue(trim.pattern() instanceof PatternSource.Design, "pattern was " + trim.pattern());
		helper.assertTrue(!VanillaTrim.has(result), "kept minecraft:trim");
		helper.succeed();
	}

	@SharedTest
	public void emptyDesignPartDoesNotMatch(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		// The design has nothing on the leggings or boots.
		for (Item armor : new Item[] {Items.IRON_LEGGINGS, Items.IRON_BOOTS}) {
			SmithingMenu menu = smithing(helper, player, written(), new ItemStack(armor), dust());
			helper.assertTrue(menu.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "matched " + armor);
		}
		SmithingMenu helmet = smithing(helper, player, written(), new ItemStack(Items.IRON_HELMET), dust());
		helper.assertTrue(!helmet.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "helmet part did not match");
		// A written template with no design never matches.
		SmithingMenu none = smithing(helper, player, new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get()), new ItemStack(Items.IRON_HELMET), dust());
		helper.assertTrue(none.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "matched without a design");
		helper.succeed();
	}

	@SharedTest
	public void writtenTemplateSurvivesSaveLoadAndStream(GameTestHelper helper) {
		RegistryAccess access = helper.getLevel().registryAccess();
		var ops = RegistryOps.create(NbtOps.INSTANCE, access);
		Tag saved = written().save(new CompoundTag());
		ItemStack loaded = ItemStack.of((CompoundTag) saved);
		helper.assertTrue(design().equals(TrimsGaloreComponents.DESIGN.get(loaded)), "design changed across save/load");

		helper.assertTrue(design().equals(TrimsGaloreComponents.DESIGN.get(Stacks.sent(written()))), "design changed on the wire");

		List<Component> lines = Tooltips.of(helper, written());
		helper.assertTrue(lines.stream().anyMatch(l -> l.getString().contains("Test")), "tooltip lacks the design name: " + lines);
		helper.succeed();
	}

	@SharedTest
	public void designedArmorSurvivesSaveLoadAndStream(GameTestHelper helper) {
		RegistryAccess access = helper.getLevel().registryAccess();
		var ops = RegistryOps.create(NbtOps.INSTANCE, access);
		TrimDesign part = design().partFor(net.minecraft.world.entity.EquipmentSlot.CHEST).orElseThrow();
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		TrimsGaloreComponents.TRIM.set(armor, new TrimsGaloreTrim(new PatternSource.Design(part), new PaletteSource.Blend(goldDiamond()), Optional.empty()));

		Tag saved = armor.save(new CompoundTag());
		ItemStack loaded = ItemStack.of((CompoundTag) saved);
		helper.assertTrue(TrimsGaloreComponents.TRIM.get(armor).equals(TrimsGaloreComponents.TRIM.get(loaded)), "trim changed across save/load");
		helper.assertTrue(TrimResolver.resolve(loaded).orElseThrow().pattern().equals(new PatternSource.Design(part)), "resolved pattern differs");

		helper.assertTrue(TrimsGaloreComponents.TRIM.get(armor).equals(TrimsGaloreComponents.TRIM.get(Stacks.sent(armor))),
			"trim changed on the wire");

		List<Component> lines = Tooltips.of(helper, armor, Knows.player(helper));
		List<String> text = lines.stream().map(Component::getString).toList();
		int name = text.indexOf(" Test");
		int attributes = text.stream().filter(l -> l.startsWith("When on")).map(text::indexOf).findFirst().orElse(-1);
		helper.assertTrue(name >= 0 && name < attributes, "armor tooltip lacks the design name before the attributes: " + text);
		// The template and its CUSTOM_DATA hide a drawing's code the way armor does.
		ItemStack template = written();
		helper.assertTrue(TrimTooltip.share(template).codes().equals(List.of(design().toShareCode())), "no template code");
		TrimResolver.setShowDrawnTrims(false);
		boolean hidden = TrimTooltip.share(template).isEmpty() && TrimTooltip.share(armor).isEmpty();
		TrimResolver.setShowDrawnTrims(true);
		helper.assertTrue(hidden, "a hidden drawing still shares its code");
		helper.succeed();
	}

	@SharedTest
	public void bareVanillaPatternIdStillDecodes(GameTestHelper helper) {
		RegistryAccess access = helper.getLevel().registryAccess();
		var ops = RegistryOps.create(NbtOps.INSTANCE, access);
		Holder<TrimPattern> wild = access.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.WILD);
		// What every save before designs holds: pattern is a bare id string.
		Tag old = TrimsGaloreTrim.CODEC.encodeStart(ops, new TrimsGaloreTrim(wild, new PaletteSource.Ref(new net.minecraft.resources.ResourceLocation("trim_base")), Optional.empty())).getOrThrow(false, e -> {
		});
		helper.assertTrue(old instanceof net.minecraft.nbt.CompoundTag c && c.get("pattern") instanceof net.minecraft.nbt.StringTag,
			"vanilla pattern should still be written as a bare id: " + old);
		TrimsGaloreTrim decoded = TrimsGaloreTrim.CODEC.parse(ops, old).getOrThrow(false, e -> {
		});
		helper.assertTrue(decoded.pattern().equals(new PatternSource.Vanilla(wild)), "bare id decoded to " + decoded.pattern());
		helper.succeed();
	}

	@SharedTest
	public void drawnTrimsOffRefusesSmithingAndKeepsTheDrawnPiece(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		ItemStack drawn = smithing(helper, player, written(), new ItemStack(Items.IRON_CHESTPLATE), dust())
			.getSlot(SmithingMenu.RESULT_SLOT).getItem().copy();
		TrimsGaloreTrim trim = TrimsGaloreComponents.TRIM.get(drawn);
		helper.assertTrue(trim != null, "no drawn piece to start from");
		TrimsGaloreConfig.setAllowDrawnTrims(false);
		try {
			SmithingMenu menu = smithing(helper, player, written(), drawn, new ItemStack(Items.GOLD_INGOT));
			helper.assertTrue(menu.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "a drawing was applied");
			player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, drawn);
			drawn.inventoryTick(helper.getLevel(), player, 0, false);
			helper.assertTrue(trim.equals(TrimsGaloreComponents.TRIM.get(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST))),
				"the drawn piece changed");
		} finally {
			TrimsGaloreConfig.setAllowDrawnTrims(true);
		}
		helper.succeed();
	}

	@SharedTest
	public void drawnTrimsOffStopsWrittenCopiesOnly(GameTestHelper helper) {
		ItemStack obsidian = new ItemStack(Items.CRYING_OBSIDIAN);
		TrimsGaloreConfig.setAllowDrawnTrims(false);
		try {
			helper.assertTrue(!matchesCrafting(helper, copyGrid(written(), obsidian)), "a written template was copied");
			helper.assertTrue(matchesCrafting(helper, copyGrid(blank(), obsidian)), "the blank copy stopped");
		} finally {
			TrimsGaloreConfig.setAllowDrawnTrims(true);
		}
		helper.succeed();
	}
}
