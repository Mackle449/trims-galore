package io.github.mackle449.trimsgalore.gametest;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.recipe.MortarBlendRecipe;
import io.github.mackle449.trimsgalore.recipe.StyleDustRecipe;
import io.github.mackle449.trimsgalore.recipe.UncoloredDustRecipe;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;

/** Uncolored dust: milk and styling recipes, blending, smithing (palette None), save/load, wire id 3 and tooltips. */
public class UncoloredGameTests {
	private final MortarBlendRecipe recipe = new MortarBlendRecipe();
	private final StyleDustRecipe styling = new StyleDustRecipe();
	private final UncoloredDustRecipe milk = new UncoloredDustRecipe();

	private static Holder<TrimStyle> style(GameTestHelper helper, String path) {
		return helper.getLevel().registryAccess().lookupOrThrow(TrimStyle.KEY)
			.getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id(path)));
	}

	private static CraftingInput mortarWith(ItemStack... inputs) {
		List<ItemStack> items = new ArrayList<>();
		items.add(new ItemStack(TrimsGaloreItems.MORTAR_AND_PESTLE));
		items.addAll(List.of(inputs));
		while (items.size() < 9) {
			items.add(ItemStack.EMPTY);
		}
		return CraftingInput.of(3, 3, items);
	}

	private ItemStack craft(GameTestHelper helper, CraftingInput input) {
		return recipe.matches(input, helper.getLevel()) ? recipe.assemble(input) : ItemStack.EMPTY;
	}

	private static ItemStack uncolored(GameTestHelper helper, String style) {
		ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
		dust.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(style(helper, style)));
		return dust;
	}

	private static ItemStack colored(GameTestHelper helper, String style) {
		ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
		dust.set(TrimsGaloreComponents.DUST, DustComposition.of(TrimMaterials.GOLD));
		if (style != null) {
			dust.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(style(helper, style)));
		}
		return dust;
	}

	private ItemStack styleCraft(GameTestHelper helper, CraftingInput input) {
		return styling.matches(input, helper.getLevel()) ? styling.assemble(input) : ItemStack.EMPTY;
	}

	private ItemStack milkCraft(GameTestHelper helper, ItemStack... inputs) {
		CraftingInput input = grid(inputs);
		return milk.matches(input, helper.getLevel()) ? milk.assemble(input) : ItemStack.EMPTY;
	}

	private static CraftingInput grid(ItemStack... stacks) {
		List<ItemStack> items = new ArrayList<>(List.of(stacks));
		while (items.size() < 9) {
			items.add(ItemStack.EMPTY);
		}
		return CraftingInput.of(3, 3, items);
	}

	private static Holder<TrimPattern> pattern(RegistryAccess access) {
		return access.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.BOLT);
	}

	private static String tooltip(GameTestHelper helper, ItemStack stack) {
		List<Component> lines = stack.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL);
		return String.join("\n", lines.stream().map(Component::getString).toList());
	}

	@GameTest
	public void milkAndMagmaticDustMakeUncoloredMagmaticDustAndReturnTheBucket(GameTestHelper helper) {
		ItemStack bucket = new ItemStack(Items.MILK_BUCKET);
		ItemStack out = milkCraft(helper, bucket, colored(helper, "magmatic"));
		helper.assertTrue(out.is(TrimsGaloreItems.TRIMMING_DUST) && out.getCount() == 1, "crafted " + out);
		helper.assertTrue(out.get(TrimsGaloreComponents.DUST) == null, "uncolored dust has a composition");
		TrimStyleComponent style = out.get(TrimsGaloreComponents.STYLE);
		helper.assertTrue(style != null && style.style().get().is(TrimsGalore.id("magmatic")), "style " + style);
		var rest = milk.getRemainingItems(grid(colored(helper, "magmatic"), bucket));
		helper.assertTrue(rest.get(1).is(Items.BUCKET) && rest.get(0).isEmpty(), "remainders " + rest);
		// Gateway works the same, in any grid position.
		ItemStack gateway = milkCraft(helper, ItemStack.EMPTY, colored(helper, "gateway"), ItemStack.EMPTY, ItemStack.EMPTY, bucket);
		helper.assertTrue(gateway.get(TrimsGaloreComponents.DUST) == null && gateway.get(TrimsGaloreComponents.STYLE).style().get().is(TrimsGalore.id("gateway")),
			"gateway " + gateway);
		helper.succeed();
	}

	@GameTest
	public void milkNeedsExactlyOneStyledDustThatSupportsUncolored(GameTestHelper helper) {
		ItemStack bucket = new ItemStack(Items.MILK_BUCKET);
		helper.assertTrue(milkCraft(helper, bucket, colored(helper, null)).isEmpty(), "milk + plain dust matched");
		ItemStack glowOnly = colored(helper, null);
		glowOnly.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(java.util.Optional.empty(), true));
		helper.assertTrue(milkCraft(helper, bucket, glowOnly).isEmpty(), "milk + glow-only dust matched");
		helper.assertTrue(milkCraft(helper, bucket, uncolored(helper, "magmatic")).isEmpty(), "milk + uncolored dust matched");
		helper.assertTrue(milkCraft(helper, bucket, colored(helper, "magmatic"), colored(helper, "magmatic")).isEmpty(), "milk + two dusts matched");
		helper.assertTrue(milkCraft(helper, bucket, colored(helper, "magmatic"), new ItemStack(Items.STICK)).isEmpty(), "extra item matched");
		helper.assertTrue(milkCraft(helper, colored(helper, "magmatic")).isEmpty(), "dust without milk matched");
		helper.assertTrue(milkCraft(helper, new ItemStack(Items.WATER_BUCKET), colored(helper, "magmatic")).isEmpty(), "water bucket matched");
		helper.assertTrue(milkCraft(helper, bucket).isEmpty(), "milk alone matched");
		// A mortar in the grid is not part of the milk recipe.
		helper.assertTrue(milkCraft(helper, bucket, colored(helper, "magmatic"), new ItemStack(TrimsGaloreItems.MORTAR_AND_PESTLE)).isEmpty(), "mortar matched");
		helper.succeed();
	}

	@GameTest
	public void additiveAloneNoLongerMakesUncoloredDust(GameTestHelper helper) {
		for (Item additive : new Item[] {Items.MAGMA_CREAM, Items.NETHER_STAR, Items.BLAZE_POWDER}) {
			helper.assertTrue(craft(helper, mortarWith(new ItemStack(additive))).isEmpty(), additive + " alone matched mixing");
			helper.assertTrue(!styling.matches(mortarWith(new ItemStack(additive)), helper.getLevel()), additive + " alone matched styling");
		}
		helper.succeed();
	}

	@GameTest
	public void stylingUncoloredDustKeepsItUncoloredAndNeedsAnUncoloredStyle(GameTestHelper helper) {
		ItemStack out = styleCraft(helper, mortarWith(uncolored(helper, "magmatic"), new ItemStack(Items.NETHER_STAR)));
		helper.assertTrue(out.getCount() == 1 && out.get(TrimsGaloreComponents.DUST) == null
			&& out.get(TrimsGaloreComponents.STYLE).style().get().is(TrimsGalore.id("gateway")), "restyled uncolored dust " + out);
		// A glow ink sac is no style additive: it cannot style uncolored dust.
		helper.assertTrue(styleCraft(helper, mortarWith(uncolored(helper, "magmatic"), new ItemStack(Items.GLOW_INK_SAC))).isEmpty(),
			"uncolored + glow ink sac matched");
		// A composition-less dust with no style at all is not dust.
		helper.assertTrue(styleCraft(helper, mortarWith(new ItemStack(TrimsGaloreItems.TRIMMING_DUST), new ItemStack(Items.MAGMA_CREAM))).isEmpty(),
			"empty dust matched");
		// Colored dust takes the uncolored-capable styles as usual (and keeps its composition).
		ItemStack gold = styleCraft(helper, mortarWith(colored(helper, null), new ItemStack(Items.MAGMA_CREAM)));
		helper.assertTrue(DustComposition.of(TrimMaterials.GOLD).equals(gold.get(TrimsGaloreComponents.DUST))
			&& gold.get(TrimsGaloreComponents.STYLE).style().get().is(TrimsGalore.id("magmatic")), "gold magmatic " + gold);
		helper.succeed();
	}

	@GameTest
	public void uncoloredDustIsNotAMixingPart(GameTestHelper helper) {
		helper.assertTrue(craft(helper, mortarWith(new ItemStack(Items.GOLD_INGOT), uncolored(helper, "magmatic"))).isEmpty(), "gold + uncolored matched");
		helper.assertTrue(craft(helper, mortarWith(colored(helper, null), uncolored(helper, "magmatic"))).isEmpty(), "dust + uncolored matched");
		helper.assertTrue(craft(helper, mortarWith(uncolored(helper, "magmatic"))).isEmpty(), "uncolored dust alone matched");
		helper.assertTrue(craft(helper, mortarWith(uncolored(helper, "magmatic"), uncolored(helper, "magmatic"))).isEmpty(), "two uncolored dusts matched");
		helper.succeed();
	}

	@GameTest
	public void smithingGivesPaletteNoneAndMagmatic(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		SmithingMenu menu = new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
		menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(new ItemStack(Items.BOLT_ARMOR_TRIM_SMITHING_TEMPLATE));
		ItemStack base = new ItemStack(Items.DIAMOND_CHESTPLATE);
		menu.getSlot(SmithingMenu.BASE_SLOT).set(base);
		menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(uncolored(helper, "magmatic"));
		menu.slotsChanged(menu.getSlot(SmithingMenu.BASE_SLOT).container);
		ItemStack result = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
		TrimsGaloreTrim trim = result.get(TrimsGaloreComponents.TRIM);
		helper.assertTrue(trim != null, "no trimsgalore:trim on " + result);
		helper.assertTrue(trim.palette() instanceof PaletteSource.None, "palette " + trim.palette());
		helper.assertTrue(trim.style().isPresent() && trim.style().get().is(TrimsGalore.id("magmatic")), "style " + trim.style());
		helper.assertTrue(result.get(DataComponents.TRIM) == null, "vanilla trim kept");
		// Dust with neither composition nor an uncolored style gives nothing.
		ItemStack empty = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
		helper.assertTrue(DustTrimRecipe.applyDust(base, empty, pattern(helper.getLevel().registryAccess())).isEmpty(), "empty dust trimmed");
		helper.succeed();
	}

	@GameTest
	public void uncoloredDustAndTrimSurviveSaveLoadAndSync(GameTestHelper helper) {
		RegistryAccess access = helper.getLevel().registryAccess();
		var ops = access.createSerializationContext(NbtOps.INSTANCE);
		ItemStack dust = uncolored(helper, "magmatic");
		Tag saved = ItemStack.CODEC.encodeStart(ops, dust).getOrThrow();
		ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
		helper.assertTrue(ItemStack.isSameItemSameComponents(dust, loaded) && loaded.get(TrimsGaloreComponents.DUST) == null, "dust changed");

		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		armor.set(TrimsGaloreComponents.TRIM, new TrimsGaloreTrim(pattern(access), new PaletteSource.None(), Optional.of(style(helper, "magmatic"))));
		Tag savedArmor = ItemStack.CODEC.encodeStart(ops, armor).getOrThrow();
		helper.assertTrue(ItemStack.isSameItemSameComponents(armor, ItemStack.CODEC.parse(ops, savedArmor).getOrThrow()), "trim changed across save/load");
		JsonElement json = TrimsGaloreTrim.CODEC.encodeStart(access.createSerializationContext(JsonOps.INSTANCE),
			armor.get(TrimsGaloreComponents.TRIM)).getOrThrow();
		helper.assertTrue(json.getAsJsonObject().get("palette").getAsJsonObject().get("type").getAsString().equals("none"), "json " + json);

		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
		ItemStack.STREAM_CODEC.encode(buf, armor);
		helper.assertTrue(ItemStack.isSameItemSameComponents(armor, ItemStack.STREAM_CODEC.decode(buf)), "trim changed over the wire");
		helper.succeed();
	}

	@GameTest
	public void paletteNoneHasWireIdThree(GameTestHelper helper) {
		RegistryAccess access = helper.getLevel().registryAccess();
		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
		PaletteSource.STREAM_CODEC.encode(buf, new PaletteSource.None());
		helper.assertTrue(buf.readableBytes() == 1 && buf.getByte(buf.readerIndex()) == 3,
			"None wire form is " + buf.readableBytes() + " bytes, first " + buf.getByte(buf.readerIndex()));
		helper.assertTrue(PaletteSource.STREAM_CODEC.decode(buf) instanceof PaletteSource.None, "None did not round trip");
		// The existing ids are unchanged.
		RegistryFriendlyByteBuf ref = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
		PaletteSource.STREAM_CODEC.encode(ref, new PaletteSource.Ref(Identifier.parse("minecraft:trim/gold")));
		helper.assertTrue(ref.getByte(ref.readerIndex()) == 0, "Ref id changed");
		RegistryFriendlyByteBuf blend = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
		PaletteSource.STREAM_CODEC.encode(blend, new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD)));
		helper.assertTrue(blend.getByte(blend.readerIndex()) == 2, "Blend id changed");
		helper.succeed();
	}

	@GameTest
	public void tooltipsSayUncoloredAndMagma(GameTestHelper helper) {
		String dustText = tooltip(helper, uncolored(helper, "magmatic"));
		helper.assertTrue(dustText.contains("Uncolored") && dustText.contains("Style: Magmatic"), "dust tooltip:\n" + dustText);
		helper.assertTrue(!tooltip(helper, new ItemStack(TrimsGaloreItems.TRIMMING_DUST)).contains("Uncolored"), "plain dust says Uncolored");
		ItemStack colored = uncolored(helper, "magmatic");
		colored.set(TrimsGaloreComponents.DUST, DustComposition.of(TrimMaterials.GOLD));
		helper.assertTrue(!tooltip(helper, colored).contains("Uncolored"), "gold magmatic dust says Uncolored");
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		armor.set(TrimsGaloreComponents.TRIM, new TrimsGaloreTrim(pattern(helper.getLevel().registryAccess()), new PaletteSource.None(),
			Optional.of(style(helper, "magmatic"))));
		String armorText = tooltip(helper, armor);
		helper.assertTrue(armorText.contains("Material: Magma") && armorText.contains("Style: Magmatic"), "armor tooltip:\n" + armorText);
		helper.assertTrue(!armorText.contains("%"), "armor tooltip lists a composition:\n" + armorText);
		helper.succeed();
	}

	@GameTest
	public void netherStarStylesGatewayDustAndSmithingCopiesIt(GameTestHelper helper) {
		// Nether star styles gold dust through the styling recipe; milk then washes it to uncolored gateway dust.
		ItemStack gold = styleCraft(helper, mortarWith(colored(helper, null), new ItemStack(Items.NETHER_STAR)));
		helper.assertTrue(craft(helper, mortarWith(new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.NETHER_STAR))).isEmpty(), "mixing took the star");
		ItemStack out = milkCraft(helper, new ItemStack(Items.MILK_BUCKET), gold);
		helper.assertTrue(out.is(TrimsGaloreItems.TRIMMING_DUST) && out.getCount() == 1, "crafted " + out);
		helper.assertTrue(out.get(TrimsGaloreComponents.DUST) == null, "uncolored gateway dust has a composition");
		helper.assertTrue(out.get(TrimsGaloreComponents.STYLE).style().get().is(TrimsGalore.id("gateway")), "style " + out.get(TrimsGaloreComponents.STYLE));
		helper.assertTrue(gold.getCount() == 1 && DustComposition.of(TrimMaterials.GOLD).equals(gold.get(TrimsGaloreComponents.DUST))
			&& gold.get(TrimsGaloreComponents.STYLE).style().get().is(TrimsGalore.id("gateway")), "gold gateway " + gold);
		// Effect is data: animated_texture on the portal, light 11.
		StyleEffect effect = style(helper, "gateway").value().effect();
		helper.assertTrue(effect.equals(new StyleEffect.AnimatedTexture(Identifier.withDefaultNamespace("block/nether_portal"), 1f, 11)), "effect " + effect);
		helper.assertTrue(style(helper, "gateway").value().uncolored(), "gateway is not uncolored");

		// Smithing copies the style: uncolored dust gives palette None + gateway; colored dust keeps its palette.
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		for (ItemStack dust : new ItemStack[] {out, gold}) {
			SmithingMenu menu = new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
			menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(new ItemStack(Items.BOLT_ARMOR_TRIM_SMITHING_TEMPLATE));
			menu.getSlot(SmithingMenu.BASE_SLOT).set(new ItemStack(Items.DIAMOND_CHESTPLATE));
			menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(dust);
			menu.slotsChanged(menu.getSlot(SmithingMenu.BASE_SLOT).container);
			TrimsGaloreTrim trim = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem().get(TrimsGaloreComponents.TRIM);
			helper.assertTrue(trim != null && trim.style().isPresent() && trim.style().get().is(TrimsGalore.id("gateway")), "smithing style " + trim);
			helper.assertTrue(dust == out ? trim.palette() instanceof PaletteSource.None : trim.palette() instanceof PaletteSource.Blend, "palette " + trim.palette());
		}
		// Tooltips: dust says Uncolored, armor says Material: Portal.
		String dustText = tooltip(helper, out);
		helper.assertTrue(dustText.contains("Uncolored") && dustText.contains("Style: Gateway"), "dust tooltip:\n" + dustText);
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		armor.set(TrimsGaloreComponents.TRIM, new TrimsGaloreTrim(pattern(helper.getLevel().registryAccess()), new PaletteSource.None(),
			Optional.of(style(helper, "gateway"))));
		String armorText = tooltip(helper, armor);
		helper.assertTrue(armorText.contains("Material: Portal") && armorText.contains("Style: Gateway"), "armor tooltip:\n" + armorText);
		helper.succeed();
	}

	@GameTest
	public void dragonBreathStylesVoidedDustAndSmithingCopiesIt(GameTestHelper helper) {
		// Dragon's breath styles gold dust through the styling recipe; milk then washes it to uncolored voided dust.
		ItemStack gold = styleCraft(helper, mortarWith(colored(helper, null), new ItemStack(Items.DRAGON_BREATH)));
		helper.assertTrue(craft(helper, mortarWith(new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.DRAGON_BREATH))).isEmpty(), "mixing took the breath");
		ItemStack out = milkCraft(helper, new ItemStack(Items.MILK_BUCKET), gold);
		helper.assertTrue(out.is(TrimsGaloreItems.TRIMMING_DUST) && out.getCount() == 1, "crafted " + out);
		helper.assertTrue(out.get(TrimsGaloreComponents.DUST) == null, "uncolored voided dust has a composition");
		helper.assertTrue(out.get(TrimsGaloreComponents.STYLE).style().get().is(TrimsGalore.id("voided")), "style " + out.get(TrimsGaloreComponents.STYLE));
		helper.assertTrue(gold.getCount() == 1 && DustComposition.of(TrimMaterials.GOLD).equals(gold.get(TrimsGaloreComponents.DUST))
			&& gold.get(TrimsGaloreComponents.STYLE).style().get().is(TrimsGalore.id("voided")), "gold voided " + gold);
		// Effect is data: end_portal at brightness 1.25.
		StyleEffect effect = style(helper, "voided").value().effect();
		helper.assertTrue(effect.equals(new StyleEffect.EndPortal(2f)), "effect " + effect);
		helper.assertTrue(style(helper, "voided").value().uncolored(), "voided is not uncolored");

		// Smithing copies the style: uncolored dust gives palette None + voided; colored dust keeps its palette.
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		for (ItemStack dust : new ItemStack[] {out, gold}) {
			SmithingMenu menu = new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
			menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(new ItemStack(Items.BOLT_ARMOR_TRIM_SMITHING_TEMPLATE));
			menu.getSlot(SmithingMenu.BASE_SLOT).set(new ItemStack(Items.DIAMOND_CHESTPLATE));
			menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(dust);
			menu.slotsChanged(menu.getSlot(SmithingMenu.BASE_SLOT).container);
			TrimsGaloreTrim trim = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem().get(TrimsGaloreComponents.TRIM);
			helper.assertTrue(trim != null && trim.style().isPresent() && trim.style().get().is(TrimsGalore.id("voided")), "smithing style " + trim);
			helper.assertTrue(dust == out ? trim.palette() instanceof PaletteSource.None : trim.palette() instanceof PaletteSource.Blend, "palette " + trim.palette());
		}
		// Tooltips: dust says Uncolored, armor says Material: Void.
		String dustText = tooltip(helper, out);
		helper.assertTrue(dustText.contains("Uncolored") && dustText.contains("Style: Voided"), "dust tooltip:\n" + dustText);
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		armor.set(TrimsGaloreComponents.TRIM, new TrimsGaloreTrim(pattern(helper.getLevel().registryAccess()), new PaletteSource.None(),
			Optional.of(style(helper, "voided"))));
		String armorText = tooltip(helper, armor);
		helper.assertTrue(armorText.contains("Material: Void") && armorText.contains("Style: Voided"), "armor tooltip:\n" + armorText);
		helper.succeed();
	}

	@GameTest
	public void echoShardStylesEchoingDustAndSmithingCopiesIt(GameTestHelper helper) {
		// Echo shard styles gold dust through the styling recipe; milk then washes it to uncolored echoing dust.
		ItemStack gold = styleCraft(helper, mortarWith(colored(helper, null), new ItemStack(Items.ECHO_SHARD)));
		helper.assertTrue(craft(helper, mortarWith(new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.ECHO_SHARD))).isEmpty(), "mixing took the shard");
		ItemStack out = milkCraft(helper, new ItemStack(Items.MILK_BUCKET), gold);
		helper.assertTrue(out.is(TrimsGaloreItems.TRIMMING_DUST) && out.getCount() == 1, "crafted " + out);
		helper.assertTrue(out.get(TrimsGaloreComponents.DUST) == null, "uncolored echoing dust has a composition");
		helper.assertTrue(out.get(TrimsGaloreComponents.STYLE).style().get().is(TrimsGalore.id("echoing")), "style " + out.get(TrimsGaloreComponents.STYLE));
		helper.assertTrue(gold.getCount() == 1 && DustComposition.of(TrimMaterials.GOLD).equals(gold.get(TrimsGaloreComponents.DUST))
			&& gold.get(TrimsGaloreComponents.STYLE).style().get().is(TrimsGalore.id("echoing")), "gold echoing " + gold);
		// Effect is data: echoing on block/sculk.
		StyleEffect effect = style(helper, "echoing").value().effect();
		helper.assertTrue(effect.equals(new StyleEffect.Echoing()), "effect " + effect);
		helper.assertTrue(style(helper, "echoing").value().uncolored(), "echoing is not uncolored");

		// Smithing copies the style: uncolored dust gives palette None + echoing; colored dust keeps its palette.
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		for (ItemStack dust : new ItemStack[] {out, gold}) {
			SmithingMenu menu = new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
			menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(new ItemStack(Items.BOLT_ARMOR_TRIM_SMITHING_TEMPLATE));
			menu.getSlot(SmithingMenu.BASE_SLOT).set(new ItemStack(Items.DIAMOND_CHESTPLATE));
			menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(dust);
			menu.slotsChanged(menu.getSlot(SmithingMenu.BASE_SLOT).container);
			TrimsGaloreTrim trim = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem().get(TrimsGaloreComponents.TRIM);
			helper.assertTrue(trim != null && trim.style().isPresent() && trim.style().get().is(TrimsGalore.id("echoing")), "smithing style " + trim);
			helper.assertTrue(dust == out ? trim.palette() instanceof PaletteSource.None : trim.palette() instanceof PaletteSource.Blend, "palette " + trim.palette());
		}
		// Tooltips: dust says Uncolored, armor says Material: Sculk.
		String dustText = tooltip(helper, out);
		helper.assertTrue(dustText.contains("Uncolored") && dustText.contains("Style: Echoing"), "dust tooltip:\n" + dustText);
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		armor.set(TrimsGaloreComponents.TRIM, new TrimsGaloreTrim(pattern(helper.getLevel().registryAccess()), new PaletteSource.None(),
			Optional.of(style(helper, "echoing"))));
		String armorText = tooltip(helper, armor);
		helper.assertTrue(armorText.contains("Material: Sculk") && armorText.contains("Style: Echoing"), "armor tooltip:\n" + armorText);
		helper.succeed();
	}

	@GameTest
	public void slimeBallStylesSlimeDustAndMilkWashesSlimeAndPulsingToUncolored(GameTestHelper helper) {
		// Mortar + dust + slimeball = slime dust (styling recipe); milk washes slime and pulsing dust to uncolored dust.
		ItemStack slime = styleCraft(helper, mortarWith(colored(helper, null), new ItemStack(Items.SLIME_BALL)));
		helper.assertTrue(slime.is(TrimsGaloreItems.TRIMMING_DUST) && slime.get(TrimsGaloreComponents.STYLE).style().get().is(TrimsGalore.id("slime")),
			"slime dust " + slime);
		helper.assertTrue(craft(helper, mortarWith(new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.SLIME_BALL))).isEmpty(), "mixing took the slimeball");
		StyleEffect effect = style(helper, "slime").value().effect();
		helper.assertTrue(effect.equals(new StyleEffect.Slime(60, 24f, 0.3f)), "slime defaults " + effect);
		helper.assertTrue(style(helper, "slime").value().uncolored(), "slime is not uncolored");
		helper.assertTrue(style(helper, "pulsing").value().uncolored(), "pulsing is not uncolored");

		ItemStack pulsing = styleCraft(helper, mortarWith(colored(helper, null), new ItemStack(Items.BLAZE_POWDER)));
		for (ItemStack dust : new ItemStack[] {slime, pulsing}) {
			ItemStack out = milkCraft(helper, new ItemStack(Items.MILK_BUCKET), dust);
			helper.assertTrue(out.is(TrimsGaloreItems.TRIMMING_DUST) && out.getCount() == 1 && out.get(TrimsGaloreComponents.DUST) == null,
				"uncolored dust " + out);
			helper.assertTrue(out.get(TrimsGaloreComponents.STYLE).style().equals(dust.get(TrimsGaloreComponents.STYLE).style()),
				"style kept " + out.get(TrimsGaloreComponents.STYLE));
		}
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		for (String[] e : new String[][] {{"slime", "Material: Slime"}, {"pulsing", "Material: Rainbow"}}) {
			armor.set(TrimsGaloreComponents.TRIM, new TrimsGaloreTrim(pattern(helper.getLevel().registryAccess()), new PaletteSource.None(),
				Optional.of(style(helper, e[0]))));
			String text = tooltip(helper, armor);
			helper.assertTrue(text.contains(e[1]), e[0] + " armor tooltip:\n" + text);
		}
		helper.succeed();
	}
}
