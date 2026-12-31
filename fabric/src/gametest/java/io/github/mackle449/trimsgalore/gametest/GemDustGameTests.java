package io.github.mackle449.trimsgalore.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.mortar.MortarRules;
import io.github.mackle449.trimsgalore.tuner.DustTuner;
import io.github.mackle449.trimsgalore.tuner.TunerSettings;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TunedDust;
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
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;

/**
 * A gem dust (stylish gem + additive in the mortar) is an ordinary tuned dust: both gem routes, the mortar's refusals,
 * smithing, save/load, and the conversion of v0.1.0's palette-less data.
 */
public class GemDustGameTests {
	private static final String[] STYLES = {"slime", "pulsing", "twinkling", "magmatic", "echoing", "gateway", "voided"};
	private static final Item[] ADDITIVES = {Items.SLIME_BALL, Items.BLAZE_POWDER, Items.GLOWSTONE_DUST, Items.MAGMA_CREAM,
		Items.ECHO_SHARD, Items.NETHER_STAR, Items.DRAGON_BREATH};

	private static Holder<TrimStyle> style(GameTestHelper helper, String path) {
		return helper.getLevel().registryAccess().lookupOrThrow(TrimStyle.KEY)
			.getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id(path)));
	}

	private static ItemStack craft(GameTestHelper helper, ItemStack... bowl) {
		return Grind.out(helper, bowl);
	}

	private static ItemStack gem() {
		return new ItemStack(TrimsGaloreItems.STYLISH_GEM.get());
	}

	/** The style's gem dust, from the mortar. */
	private static ItemStack gemDust(GameTestHelper helper, String style) {
		return craft(helper, new ItemStack(ADDITIVES[List.of(STYLES).indexOf(style)]), gem());
	}

	private static TrimStyle.GemDust data(GameTestHelper helper, String style) {
		return style(helper, style).value().gemDust().orElseThrow();
	}

	/** The style's gem params as they are written on a stack. */
	private static Optional<StyleParams> params(GameTestHelper helper, String style) {
		return new TunerSettings(Optional.of(style(helper, style)), false, data(helper, style).params()).sanitized().params();
	}

	private static ItemStack colored(GameTestHelper helper, String style) {
		ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
		dust.set(TrimsGaloreComponents.DUST.get(), DustComposition.of(TrimMaterials.GOLD));
		if (style != null) {
			dust.set(TrimsGaloreComponents.STYLE.get(), new TrimStyleComponent(style(helper, style)));
		}
		return dust;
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

	private static TrimsGaloreTrim smith(GameTestHelper helper, ServerPlayer player, ItemStack dust) {
		SmithingMenu menu = new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
		menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(new ItemStack(Items.BOLT_ARMOR_TRIM_SMITHING_TEMPLATE));
		menu.getSlot(SmithingMenu.BASE_SLOT).set(new ItemStack(Items.DIAMOND_CHESTPLATE));
		menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(dust);
		menu.slotsChanged(menu.getSlot(SmithingMenu.BASE_SLOT).container);
		ItemStack result = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
		helper.assertTrue(result.get(DataComponents.TRIM).material().is(DustTrimRecipe.STAND_IN), "vanilla trim kept");
		return result.get(TrimsGaloreComponents.TRIM.get());
	}

	@GameTest
	public void bothGemRoutesMakeTheSameTunedDust(GameTestHelper helper) {
		for (String name : STYLES) {
			ItemStack out = gemDust(helper, name);
			helper.assertTrue(out.is(TrimsGaloreItems.TRIMMING_DUST.get()) && out.getCount() == 1, name + " crafted " + out);
			helper.assertTrue(!out.has(TrimsGaloreComponents.DUST.get()), name + ": composition on " + out);
			TunedDust tuned = out.get(TrimsGaloreComponents.TUNED.get());
			helper.assertTrue(tuned != null && tuned.palette().equals(Optional.of(data(helper, name).palette()))
				&& tuned.params().equals(params(helper, name)), name + ": " + tuned);
			helper.assertTrue(out.get(TrimsGaloreComponents.STYLE.get()).equals(new TrimStyleComponent(style(helper, name))), name + " style");
			helper.assertTrue(ItemStack.matches(out, craft(helper, colored(helper, name), gem())), name + ": gem + colored dust differs");
		}
		helper.assertTrue(craft(helper, new ItemStack(Items.MAGMA_CREAM), new ItemStack(Items.MAGMA_CREAM), gem(), gem()).getCount() == 2,
			"two additives + two gems");
		helper.succeed();
	}

	@GameTest
	public void gemNeedsExactlyOneStyledColoredDust(GameTestHelper helper) {
		helper.assertTrue(craft(helper, gem(), colored(helper, null)).isEmpty(), "gem + plain dust matched");
		ItemStack glowOnly = colored(helper, null);
		glowOnly.set(TrimsGaloreComponents.STYLE.get(), new TrimStyleComponent(java.util.Optional.empty(), true));
		helper.assertTrue(craft(helper, gem(), glowOnly).isEmpty(), "gem + glow-only dust matched");
		helper.assertTrue(craft(helper, gem(), gemDust(helper, "magmatic")).isEmpty(), "gem + gem dust matched");
		helper.assertTrue(craft(helper, gem(), colored(helper, "magmatic"), colored(helper, "magmatic")).isEmpty(), "gem + two dusts matched");
		helper.assertTrue(craft(helper, gem(), colored(helper, "magmatic"), new ItemStack(Items.STICK)).isEmpty(), "extra item matched");
		helper.assertTrue(craft(helper, colored(helper, "magmatic")).has(TrimsGaloreComponents.DUST.get()), "dust without gem became gem dust");
		helper.assertTrue(craft(helper, new ItemStack(Items.WATER_BUCKET), colored(helper, "magmatic")).isEmpty(), "water as gem matched");
		helper.assertTrue(craft(helper, gem()).isEmpty(), "gem alone matched");
		helper.succeed();
	}

	@GameTest
	public void milkGrindsNothing(GameTestHelper helper) {
		helper.assertTrue(craft(helper, new ItemStack(Items.MILK_BUCKET), colored(helper, "magmatic")).isEmpty(), "milk + dust matched");
		helper.assertTrue(helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING,
			grid(new ItemStack(Items.MILK_BUCKET), colored(helper, "magmatic")), helper.getLevel()).isEmpty(), "milk + dust crafted something");
		helper.succeed();
	}

	@GameTest
	public void stylishGemRecipeIsTwoDiamondsAndTwoShardsPlus(GameTestHelper helper) {
		ItemStack shards = new ItemStack(TrimsGaloreItems.TRIM_SHARDS.get());
		ItemStack diamond = new ItemStack(Items.DIAMOND);
		ItemStack e = ItemStack.EMPTY;
		CraftingInput good = grid(e, diamond, e, shards, e, shards, e, diamond, e);
		var holder = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, good, helper.getLevel()).orElse(null);
		helper.assertTrue(holder != null, "gem recipe did not match");
		ItemStack out = holder.value().assemble(good, helper.getLevel().registryAccess());
		helper.assertTrue(out.is(TrimsGaloreItems.STYLISH_GEM.get()) && out.getCount() == 1, "crafted " + out);
		// The old diagonal and a swapped plus (shards top/bottom) do not craft.
		CraftingInput diagonal = CraftingInput.of(2, 2, List.of(diamond, shards, shards, diamond));
		helper.assertTrue(helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, diagonal, helper.getLevel()).isEmpty(), "old diagonal matched");
		CraftingInput swapped = grid(e, shards, e, diamond, e, diamond, e, shards, e);
		helper.assertTrue(helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, swapped, helper.getLevel()).isEmpty(), "swapped plus matched");
		helper.succeed();
	}

	@GameTest
	public void additiveAloneMakesNothing(GameTestHelper helper) {
		for (Item additive : ADDITIVES) {
			helper.assertTrue(craft(helper, new ItemStack(additive)).isEmpty(), additive + " alone matched");
		}
		ItemStack gold = craft(helper, colored(helper, null), new ItemStack(Items.MAGMA_CREAM));
		helper.assertTrue(DustComposition.of(TrimMaterials.GOLD).equals(gold.get(TrimsGaloreComponents.DUST.get()))
			&& gold.get(TrimsGaloreComponents.STYLE.get()).style().get().is(TrimsGalore.id("magmatic")), "gold magmatic " + gold);
		helper.succeed();
	}

	@GameTest
	public void gemDustIsRefusedInTheMortarLikeAnyTunedDust(GameTestHelper helper) {
		ItemStack made = gemDust(helper, "magmatic");
		ItemStack tuner = DustTuner.tunedDust(TrimPalette.of(1, 2, 3, 4, 5, 6, 7, 8),
			new TunerSettings(Optional.of(style(helper, "magmatic")), false, Optional.empty()), 1);
		for (ItemStack dust : new ItemStack[] {made, tuner}) {
			for (ItemStack[] bowl : new ItemStack[][] {{dust}, {dust, dust}, {dust, new ItemStack(Items.GOLD_INGOT)},
					{dust, colored(helper, null)}, {dust, new ItemStack(Items.GLOW_INK_SAC)}, {dust, new ItemStack(Items.NETHER_STAR)},
					{dust, new ItemStack(Items.NETHER_STAR), gem()}, {dust, gem()}}) {
				helper.assertTrue(MortarRules.TUNED.equals(Grind.refusal(helper, bowl)), List.of(bowl) + ": " + Grind.refusal(helper, bowl));
			}
		}
		helper.succeed();
	}

	@GameTest
	public void smithingGivesTheGemColorsAndParams(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		TrimsGaloreTrim trim = smith(helper, player, gemDust(helper, "magmatic"));
		helper.assertTrue(trim != null && trim.palette().equals(new PaletteSource.Colors(data(helper, "magmatic").palette())), "trim " + trim);
		helper.assertTrue(trim.style().isPresent() && trim.style().get().is(TrimsGalore.id("magmatic"))
			&& trim.styleParams().equals(params(helper, "magmatic")), "style " + trim);
		// A dust with nothing on it gives nothing.
		ItemStack empty = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
		helper.assertTrue(DustTrimRecipe.applyDust(new ItemStack(Items.DIAMOND_CHESTPLATE), empty,
			pattern(helper.getLevel().registryAccess())).isEmpty(), "empty dust trimmed");
		helper.succeed();
	}

	@GameTest
	public void gemDustAndTrimSurviveSaveLoadAndSync(GameTestHelper helper) {
		RegistryAccess access = helper.getLevel().registryAccess();
		var ops = access.createSerializationContext(NbtOps.INSTANCE);
		ItemStack dust = gemDust(helper, "magmatic");
		Tag saved = ItemStack.CODEC.encodeStart(ops, dust).getOrThrow();
		helper.assertTrue(ItemStack.matches(dust, ItemStack.CODEC.parse(ops, saved).getOrThrow()), "dust changed");

		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		armor.set(TrimsGaloreComponents.TRIM.get(), DustTrimRecipe.dustTrim(dust,
			new io.github.mackle449.trimsgalore.trim.PatternSource.Vanilla(pattern(access))).orElseThrow());
		Tag savedArmor = ItemStack.CODEC.encodeStart(ops, armor).getOrThrow();
		helper.assertTrue(ItemStack.matches(armor, ItemStack.CODEC.parse(ops, savedArmor).getOrThrow()), "trim changed across save/load");
		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
		ItemStack.STREAM_CODEC.encode(buf, armor);
		helper.assertTrue(ItemStack.matches(armor, ItemStack.STREAM_CODEC.decode(buf)), "trim changed over the wire");
		helper.succeed();
	}

	@GameTest
	public void paletteWireIdsStayAndThreeIsRetired(GameTestHelper helper) {
		RegistryAccess access = helper.getLevel().registryAccess();
		PaletteSource[] sources = {new PaletteSource.Ref(Identifier.parse("minecraft:trim/gold")),
			new PaletteSource.Colors(TrimPalette.of(1, 2, 3, 4, 5, 6, 7, 8)), new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD))};
		for (int i = 0; i < sources.length; i++) {
			RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
			PaletteSource.STREAM_CODEC.encode(buf, sources[i]);
			helper.assertTrue(buf.getByte(buf.readerIndex()) == i, sources[i] + " id changed");
		}
		RegistryFriendlyByteBuf three = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(new byte[] {3}), access);
		boolean refused = false;
		try {
			PaletteSource.STREAM_CODEC.decode(three);
		} catch (io.netty.handler.codec.DecoderException expected) {
			refused = true;
		}
		helper.assertTrue(refused, "wire id 3 decoded");
		helper.succeed();
	}

	@GameTest
	public void gemDustReadsLikeAnyTunedDust(GameTestHelper helper) {
		String dustText = tooltip(helper, gemDust(helper, "magmatic"));
		helper.assertTrue(!dustText.contains("Special") && dustText.contains("Style: Magmatic"), "dust tooltip:\n" + dustText);
		ItemStack tuner = DustTuner.tunedDust(data(helper, "magmatic").palette(),
			new TunerSettings(Optional.of(style(helper, "magmatic")), false, data(helper, "magmatic").params()).sanitized(), 1);
		helper.assertTrue(dustText.equals(tooltip(helper, tuner)), "differs from the tuner's:\n" + dustText);
		helper.succeed();
	}

	/** Additive on raw gold and on gold dust, then the gem: colored dust keeps its blend, the gem dust has the style's colors. */
	private static void stylesAndSmiths(GameTestHelper helper, String name, StyleEffect effect) {
		Item additive = ADDITIVES[List.of(STYLES).indexOf(name)];
		ItemStack gold = craft(helper, colored(helper, null), new ItemStack(additive));
		helper.assertTrue(craft(helper, new ItemStack(Items.GOLD_INGOT), new ItemStack(additive)).has(TrimsGaloreComponents.STYLE.get()),
			"raw gold not styled");
		ItemStack out = craft(helper, gem(), gold);
		helper.assertTrue(ItemStack.matches(out, gemDust(helper, name)), name + " gem dust " + out);
		helper.assertTrue(DustComposition.of(TrimMaterials.GOLD).equals(gold.get(TrimsGaloreComponents.DUST.get()))
			&& gold.get(TrimsGaloreComponents.STYLE.get()).style().get().is(TrimsGalore.id(name)), "gold " + gold);
		helper.assertTrue(style(helper, name).value().effect().equals(effect), "effect " + style(helper, name).value().effect());
		ServerPlayer player = Knows.player(helper);
		for (ItemStack dust : new ItemStack[] {out, gold}) {
			TrimsGaloreTrim trim = smith(helper, player, dust);
			helper.assertTrue(trim != null && trim.style().isPresent() && trim.style().get().is(TrimsGalore.id(name)), "smithing style " + trim);
			helper.assertTrue(dust == out ? trim.palette().equals(new PaletteSource.Colors(data(helper, name).palette()))
				: trim.palette() instanceof PaletteSource.Blend, "palette " + trim.palette());
		}
	}

	@GameTest
	public void netherStarStylesGatewayDustAndSmithingCopiesIt(GameTestHelper helper) {
		stylesAndSmiths(helper, "gateway",
			new StyleEffect.AnimatedTexture(Identifier.withDefaultNamespace("block/nether_portal"), 1f, 11, 1, 6, true));
		helper.succeed();
	}

	@GameTest
	public void dragonBreathStylesVoidedDustAndSmithingCopiesIt(GameTestHelper helper) {
		stylesAndSmiths(helper, "voided", new StyleEffect.EndPortal(2f));
		helper.succeed();
	}

	@GameTest
	public void echoShardStylesEchoingDustAndSmithingCopiesIt(GameTestHelper helper) {
		stylesAndSmiths(helper, "echoing", new StyleEffect.Echoing());
		helper.succeed();
	}

	@GameTest
	public void slimeBallStylesSlimeDustAndSmithingCopiesIt(GameTestHelper helper) {
		stylesAndSmiths(helper, "slime", new StyleEffect.Slime(60, 24f, 0.3f));
		helper.succeed();
	}

	// ---- v0.1.0 data, as that version wrote it ----

	private static ItemStack load(GameTestHelper helper, String json) {
		var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
		return ItemStack.CODEC.parse(ops, JsonParser.parseString(json)).getOrThrow();
	}

	@GameTest
	public void oldDustStacksBecomeTheGemDust(GameTestHelper helper) {
		for (String name : STYLES) {
			ItemStack old = load(helper, "{\"id\":\"trimsgalore:trimming_dust\",\"count\":3,\"components\":{\"trimsgalore:style\":\"trimsgalore:"
				+ name + "\"}}");
			helper.assertTrue(ItemStack.matches(old, gemDust(helper, name).copyWithCount(3)), name + ": " + old.getComponentsPatch());
		}
		ItemStack glowing = load(helper, "{\"id\":\"trimsgalore:trimming_dust\",\"count\":1,\"components\":"
			+ "{\"trimsgalore:style\":{\"style\":\"trimsgalore:gateway\",\"glow\":true}}}");
		helper.assertTrue(glowing.get(TrimsGaloreComponents.STYLE.get()).glow() && glowing.has(TrimsGaloreComponents.TUNED.get()),
			"glow: " + glowing.getComponentsPatch());
		helper.succeed();
	}

	@GameTest
	public void oldDustParamsGoOnTopOfTheGemParams(GameTestHelper helper) {
		ItemStack old = load(helper, "{\"id\":\"trimsgalore:trimming_dust\",\"count\":1,\"components\":{\"trimsgalore:style\":"
			+ "\"trimsgalore:voided\",\"trimsgalore:tuned\":{\"params\":{\"brightness\":4}}}}");
		TunedDust tuned = old.get(TrimsGaloreComponents.TUNED.get());
		helper.assertTrue(tuned.palette().equals(Optional.of(data(helper, "voided").palette())), "palette " + tuned);
		java.util.Map<String, StyleParams.Value> expected = new java.util.HashMap<>(params(helper, "voided").orElseThrow().values());
		expected.put("brightness", new StyleParams.Value.Num(4));
		helper.assertTrue(tuned.params().orElseThrow().values().equals(expected), "params " + tuned.params());
		helper.succeed();
	}

	@GameTest
	public void oldTrimmedArmorKeepsItsLook(GameTestHelper helper) {
		ItemStack old = load(helper, "{\"id\":\"minecraft:iron_chestplate\",\"count\":1,\"components\":{\"trimsgalore:trim\":"
			+ "{\"pattern\":\"minecraft:bolt\",\"palette\":{\"type\":\"none\"},\"style\":\"trimsgalore:magmatic\"}}}");
		TrimsGaloreTrim trim = old.get(TrimsGaloreComponents.TRIM.get());
		helper.assertTrue(trim.palette().equals(new PaletteSource.Colors(data(helper, "magmatic").palette()))
			&& trim.styleParams().equals(params(helper, "magmatic")), "trim " + trim);
		ItemStack plain = load(helper, "{\"id\":\"minecraft:iron_chestplate\",\"count\":1,\"components\":{\"trimsgalore:trim\":"
			+ "{\"pattern\":\"minecraft:bolt\",\"palette\":{\"type\":\"none\"}}}}");
		helper.assertTrue(plain.get(TrimsGaloreComponents.TRIM.get()).palette()
			.equals(new PaletteSource.Ref(Identifier.withDefaultNamespace("trim_base"))), "no style: " + plain.get(TrimsGaloreComponents.TRIM.get()));
		helper.succeed();
	}

	@GameTest
	public void oldJournalEntryKeepsItsLook(GameTestHelper helper) {
		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		net.minecraft.nbt.CompoundTag palette = new net.minecraft.nbt.CompoundTag();
		palette.putString("type", "none");
		net.minecraft.nbt.CompoundTag old = new net.minecraft.nbt.CompoundTag();
		old.putString("name", "Old");
		old.put("palette", palette);
		old.putString("style", "trimsgalore:magmatic");
		JournalEntry entry = JournalEntry.CODEC.parse(ops, old).getOrThrow();
		helper.assertTrue(entry.palette().equals(new PaletteSource.Colors(data(helper, "magmatic").palette()))
			&& entry.params().equals(data(helper, "magmatic").params()), "entry " + entry);
		helper.succeed();
	}
}
