package io.github.mackle449.trimsgalore.gametest;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.recipe.MortarBlendRecipe;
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

/** Uncolored magma dust: crafting, blending, smithing (palette None), save/load, wire id 3 and tooltips. */
public class UncoloredGameTests {
	private final MortarBlendRecipe recipe = new MortarBlendRecipe();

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

	private static Holder<TrimPattern> pattern(RegistryAccess access) {
		return access.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.BOLT);
	}

	private static String tooltip(GameTestHelper helper, ItemStack stack) {
		List<Component> lines = stack.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL);
		return String.join("\n", lines.stream().map(Component::getString).toList());
	}

	@GameTest
	public void magmaCreamAloneMakesOneUncoloredMagmaticDust(GameTestHelper helper) {
		ItemStack out = craft(helper, mortarWith(new ItemStack(Items.MAGMA_CREAM)));
		helper.assertTrue(out.is(TrimsGaloreItems.TRIMMING_DUST) && out.getCount() == 1, "crafted " + out);
		helper.assertTrue(out.get(TrimsGaloreComponents.DUST) == null, "uncolored dust has a composition");
		TrimStyleComponent style = out.get(TrimsGaloreComponents.STYLE);
		helper.assertTrue(style != null && style.style().is(TrimsGalore.id("magmatic")), "style " + style);
		// The mortar takes exactly 1 damage.
		CraftingInput input = mortarWith(new ItemStack(Items.MAGMA_CREAM));
		recipe.matches(input, helper.getLevel());
		ItemStack mortar = recipe.getRemainingItems(input).get(0);
		helper.assertTrue(mortar.getDamageValue() == 1, "mortar damage " + mortar.getDamageValue());
		helper.succeed();
	}

	@GameTest
	public void otherAdditivesAndTwoUncoloredDustsAloneDoNotMatch(GameTestHelper helper) {
		helper.assertTrue(craft(helper, mortarWith(new ItemStack(Items.BLAZE_POWDER))).isEmpty(), "blaze powder alone matched");
		helper.assertTrue(craft(helper, mortarWith(new ItemStack(Items.GLOWSTONE_DUST))).isEmpty(), "glowstone alone matched");
		helper.assertTrue(craft(helper, mortarWith(uncolored(helper, "magmatic"))).isEmpty(), "uncolored dust alone matched");
		helper.assertTrue(craft(helper, mortarWith(uncolored(helper, "magmatic"), uncolored(helper, "magmatic"))).isEmpty(),
			"two uncolored dusts matched");
		helper.assertTrue(craft(helper, mortarWith(new ItemStack(Items.MAGMA_CREAM), new ItemStack(Items.MAGMA_CREAM))).isEmpty(),
			"two magma creams matched");
		helper.assertTrue(craft(helper, mortarWith(new ItemStack(Items.MAGMA_CREAM), uncolored(helper, "magmatic"))).isEmpty(),
			"magma cream + uncolored dust matched");
		// A styled, composition-less dust whose style is not uncolored-capable is not a carrier.
		ItemStack bogus = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
		bogus.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(style(helper, "pulsing")));
		helper.assertTrue(craft(helper, mortarWith(new ItemStack(Items.GOLD_INGOT), bogus)).isEmpty(), "pulsing no-composition dust matched");
		helper.succeed();
	}

	@GameTest
	public void goldPlusUncoloredDustMakesOneGoldMagmaticDust(GameTestHelper helper) {
		ItemStack out = craft(helper, mortarWith(new ItemStack(Items.GOLD_INGOT), uncolored(helper, "magmatic")));
		helper.assertTrue(out.is(TrimsGaloreItems.TRIMMING_DUST) && out.getCount() == 1, "crafted " + out);
		helper.assertTrue(DustComposition.of(TrimMaterials.GOLD).equals(out.get(TrimsGaloreComponents.DUST)),
			"composition " + out.get(TrimsGaloreComponents.DUST));
		helper.assertTrue(out.get(TrimsGaloreComponents.STYLE).style().is(TrimsGalore.id("magmatic")), "style");
		// The carrier is not a part: gold + lapis + carrier makes 2 dusts, not 3.
		ItemStack two = craft(helper, mortarWith(new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.LAPIS_LAZULI), uncolored(helper, "magmatic")));
		helper.assertTrue(two.getCount() == 2, "output count " + two.getCount());
		// A different style conflicts.
		ItemStack pulsing = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
		pulsing.set(TrimsGaloreComponents.DUST, DustComposition.of(TrimMaterials.GOLD));
		pulsing.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(style(helper, "pulsing")));
		helper.assertTrue(craft(helper, mortarWith(pulsing, uncolored(helper, "magmatic"))).isEmpty(), "conflicting styles matched");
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
	public void netherStarMakesGatewayDustAndSmithingCopiesIt(GameTestHelper helper) {
		ItemStack out = craft(helper, mortarWith(new ItemStack(Items.NETHER_STAR)));
		helper.assertTrue(out.is(TrimsGaloreItems.TRIMMING_DUST) && out.getCount() == 1, "crafted " + out);
		helper.assertTrue(out.get(TrimsGaloreComponents.DUST) == null, "uncolored gateway dust has a composition");
		helper.assertTrue(out.get(TrimsGaloreComponents.STYLE).style().is(TrimsGalore.id("gateway")), "style " + out.get(TrimsGaloreComponents.STYLE));
		// Gold + nether star: one gold dust with the gateway style (the additive is not a part).
		ItemStack gold = craft(helper, mortarWith(new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.NETHER_STAR)));
		helper.assertTrue(gold.getCount() == 1 && DustComposition.of(TrimMaterials.GOLD).equals(gold.get(TrimsGaloreComponents.DUST))
			&& gold.get(TrimsGaloreComponents.STYLE).style().is(TrimsGalore.id("gateway")), "gold gateway " + gold);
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
	public void dragonBreathMakesVoidedDustAndSmithingCopiesIt(GameTestHelper helper) {
		ItemStack out = craft(helper, mortarWith(new ItemStack(Items.DRAGON_BREATH)));
		helper.assertTrue(out.is(TrimsGaloreItems.TRIMMING_DUST) && out.getCount() == 1, "crafted " + out);
		helper.assertTrue(out.get(TrimsGaloreComponents.DUST) == null, "uncolored voided dust has a composition");
		helper.assertTrue(out.get(TrimsGaloreComponents.STYLE).style().is(TrimsGalore.id("voided")), "style " + out.get(TrimsGaloreComponents.STYLE));
		// Gold + dragon's breath: one gold dust with the voided style (the additive is not a part).
		ItemStack gold = craft(helper, mortarWith(new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.DRAGON_BREATH)));
		helper.assertTrue(gold.getCount() == 1 && DustComposition.of(TrimMaterials.GOLD).equals(gold.get(TrimsGaloreComponents.DUST))
			&& gold.get(TrimsGaloreComponents.STYLE).style().is(TrimsGalore.id("voided")), "gold voided " + gold);
		// Effect is data: end_portal at brightness 1.25.
		StyleEffect effect = style(helper, "voided").value().effect();
		helper.assertTrue(effect.equals(new StyleEffect.EndPortal(1.25f)), "effect " + effect);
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
}
