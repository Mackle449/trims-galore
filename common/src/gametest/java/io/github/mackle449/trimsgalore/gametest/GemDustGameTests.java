package io.github.mackle449.trimsgalore.gametest;

import net.minecraft.resources.RegistryOps;
import net.minecraft.nbt.CompoundTag;
import com.google.gson.JsonElement;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPattern;
import net.minecraft.world.item.armortrim.TrimPatterns;

/**
 * A gem dust (stylish gem + additive in the mortar) is an ordinary tuned dust: both gem routes, the mortar's refusals,
 * smithing and save/load.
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
		TrimsGaloreComponents.DUST.set(dust, DustComposition.of(TrimMaterials.GOLD));
		if (style != null) {
			TrimsGaloreComponents.STYLE.set(dust, new TrimStyleComponent(style(helper, style)));
		}
		return dust;
	}

	private static CraftingContainer grid(ItemStack... stacks) {
		List<ItemStack> items = new ArrayList<>(List.of(stacks));
		while (items.size() < 9) {
			items.add(ItemStack.EMPTY);
		}
		return Stacks.grid(3, 3, items);
	}

	private static Holder<TrimPattern> pattern(RegistryAccess access) {
		return access.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.WILD);
	}

	private static String tooltip(GameTestHelper helper, ItemStack stack) {
		return String.join("\n", Tooltips.of(helper, stack).stream().map(Component::getString).toList());
	}

	private static TrimsGaloreTrim smith(GameTestHelper helper, ServerPlayer player, ItemStack dust) {
		SmithingMenu menu = new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
		menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(new ItemStack(Items.WILD_ARMOR_TRIM_SMITHING_TEMPLATE));
		menu.getSlot(SmithingMenu.BASE_SLOT).set(new ItemStack(Items.DIAMOND_CHESTPLATE));
		menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(dust);
		menu.slotsChanged(menu.getSlot(SmithingMenu.BASE_SLOT).container);
		ItemStack result = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
		helper.assertTrue(VanillaTrim.get(result).material().is(DustTrimRecipe.STAND_IN), "vanilla trim kept");
		return TrimsGaloreComponents.TRIM.get(result);
	}

	@SharedTest
	public void bothGemRoutesMakeTheSameTunedDust(GameTestHelper helper) {
		for (String name : STYLES) {
			ItemStack out = gemDust(helper, name);
			helper.assertTrue(out.is(TrimsGaloreItems.TRIMMING_DUST.get()) && out.getCount() == 1, name + " crafted " + out);
			helper.assertTrue(!TrimsGaloreComponents.DUST.has(out), name + ": composition on " + out);
			TunedDust tuned = TrimsGaloreComponents.TUNED.get(out);
			helper.assertTrue(tuned != null && tuned.palette().equals(Optional.of(data(helper, name).palette()))
				&& tuned.params().equals(params(helper, name)), name + ": " + tuned);
			helper.assertTrue(TrimsGaloreComponents.STYLE.get(out).equals(new TrimStyleComponent(style(helper, name))), name + " style");
			helper.assertTrue(ItemStack.matches(out, craft(helper, colored(helper, name), gem())), name + ": gem + colored dust differs");
		}
		helper.assertTrue(craft(helper, new ItemStack(Items.MAGMA_CREAM), new ItemStack(Items.MAGMA_CREAM), gem(), gem()).getCount() == 2,
			"two additives + two gems");
		helper.succeed();
	}

	@SharedTest
	public void gemNeedsExactlyOneStyledColoredDust(GameTestHelper helper) {
		helper.assertTrue(craft(helper, gem(), colored(helper, null)).isEmpty(), "gem + plain dust matched");
		ItemStack glowOnly = colored(helper, null);
		TrimsGaloreComponents.STYLE.set(glowOnly, new TrimStyleComponent(java.util.Optional.empty(), true));
		helper.assertTrue(craft(helper, gem(), glowOnly).isEmpty(), "gem + glow-only dust matched");
		helper.assertTrue(craft(helper, gem(), gemDust(helper, "magmatic")).isEmpty(), "gem + gem dust matched");
		helper.assertTrue(craft(helper, gem(), colored(helper, "magmatic"), colored(helper, "magmatic")).isEmpty(), "gem + two dusts matched");
		helper.assertTrue(craft(helper, gem(), colored(helper, "magmatic"), new ItemStack(Items.STICK)).isEmpty(), "extra item matched");
		helper.assertTrue(TrimsGaloreComponents.DUST.has(craft(helper, colored(helper, "magmatic"))), "dust without gem became gem dust");
		helper.assertTrue(craft(helper, new ItemStack(Items.WATER_BUCKET), colored(helper, "magmatic")).isEmpty(), "water as gem matched");
		helper.assertTrue(craft(helper, gem()).isEmpty(), "gem alone matched");
		helper.succeed();
	}

	@SharedTest
	public void milkGrindsNothing(GameTestHelper helper) {
		helper.assertTrue(craft(helper, new ItemStack(Items.MILK_BUCKET), colored(helper, "magmatic")).isEmpty(), "milk + dust matched");
		helper.assertTrue(helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING,
			grid(new ItemStack(Items.MILK_BUCKET), colored(helper, "magmatic")), helper.getLevel()).isEmpty(), "milk + dust crafted something");
		helper.succeed();
	}

	@SharedTest
	public void stylishGemRecipeIsTwoDiamondsAndTwoShardsPlus(GameTestHelper helper) {
		ItemStack shards = new ItemStack(TrimsGaloreItems.TRIM_SHARDS.get());
		ItemStack diamond = new ItemStack(Items.DIAMOND);
		ItemStack e = ItemStack.EMPTY;
		CraftingContainer good = grid(e, diamond, e, shards, e, shards, e, diamond, e);
		var holder = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, good, helper.getLevel()).orElse(null);
		helper.assertTrue(holder != null, "gem recipe did not match");
		ItemStack out = holder.assemble(good, helper.getLevel().registryAccess());
		helper.assertTrue(out.is(TrimsGaloreItems.STYLISH_GEM.get()) && out.getCount() == 1, "crafted " + out);
		// The old diagonal and a swapped plus (shards top/bottom) do not craft.
		CraftingContainer diagonal = Stacks.grid(2, 2, List.of(diamond, shards, shards, diamond));
		helper.assertTrue(helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, diagonal, helper.getLevel()).isEmpty(), "old diagonal matched");
		CraftingContainer swapped = grid(e, shards, e, diamond, e, diamond, e, shards, e);
		helper.assertTrue(helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, swapped, helper.getLevel()).isEmpty(), "swapped plus matched");
		helper.succeed();
	}

	@SharedTest
	public void additiveAloneMakesNothing(GameTestHelper helper) {
		for (Item additive : ADDITIVES) {
			helper.assertTrue(craft(helper, new ItemStack(additive)).isEmpty(), additive + " alone matched");
		}
		ItemStack gold = craft(helper, colored(helper, null), new ItemStack(Items.MAGMA_CREAM));
		helper.assertTrue(DustComposition.of(TrimMaterials.GOLD).equals(TrimsGaloreComponents.DUST.get(gold))
			&& TrimsGaloreComponents.STYLE.get(gold).style().get().is(TrimsGalore.id("magmatic")), "gold magmatic " + gold);
		helper.succeed();
	}

	@SharedTest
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

	@SharedTest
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

	@SharedTest
	public void gemDustAndTrimSurviveSaveLoadAndSync(GameTestHelper helper) {
		RegistryAccess access = helper.getLevel().registryAccess();
		var ops = RegistryOps.create(NbtOps.INSTANCE, access);
		ItemStack dust = gemDust(helper, "magmatic");
		Tag saved = dust.save(new CompoundTag());
		helper.assertTrue(ItemStack.matches(dust, ItemStack.of((CompoundTag) saved)), "dust changed");

		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		TrimsGaloreComponents.TRIM.set(armor, DustTrimRecipe.dustTrim(dust,
			new io.github.mackle449.trimsgalore.trim.PatternSource.Vanilla(pattern(access))).orElseThrow());
		Tag savedArmor = armor.save(new CompoundTag());
		helper.assertTrue(ItemStack.matches(armor, ItemStack.of((CompoundTag) savedArmor)), "trim changed across save/load");
		helper.assertTrue(ItemStack.matches(armor, Stacks.sent(armor)), "trim changed over the wire");
		helper.succeed();
	}

	/** 1.20.1 has no binary palette form (stacks travel as NBT), so what must stay is each kind's type name. */
	@SharedTest
	public void paletteTypeNamesStayAndUnknownOnesAreRefused(GameTestHelper helper) {
		PaletteSource[] sources = {new PaletteSource.Ref(new ResourceLocation("minecraft:trim/gold")),
			new PaletteSource.Colors(TrimPalette.of(1, 2, 3, 4, 5, 6, 7, 8)), new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD))};
		String[] names = {"ref", "colors", "blend"};
		for (int i = 0; i < sources.length; i++) {
			Tag tag = PaletteSource.CODEC.encodeStart(NbtOps.INSTANCE, sources[i]).getOrThrow(false, e -> {
			});
			helper.assertTrue(tag instanceof CompoundTag c && c.getString("type").equals(names[i]), sources[i] + " written as " + tag);
		}
		CompoundTag unknown = new CompoundTag();
		unknown.putString("type", "gradient");
		helper.assertTrue(PaletteSource.CODEC.parse(NbtOps.INSTANCE, unknown).result().isEmpty(), "an unknown palette type decoded");
		helper.succeed();
	}

	@SharedTest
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
		helper.assertTrue(TrimsGaloreComponents.STYLE.has(craft(helper, new ItemStack(Items.GOLD_INGOT), new ItemStack(additive))),
			"raw gold not styled");
		ItemStack out = craft(helper, gem(), gold);
		helper.assertTrue(ItemStack.matches(out, gemDust(helper, name)), name + " gem dust " + out);
		helper.assertTrue(DustComposition.of(TrimMaterials.GOLD).equals(TrimsGaloreComponents.DUST.get(gold))
			&& TrimsGaloreComponents.STYLE.get(gold).style().get().is(TrimsGalore.id(name)), "gold " + gold);
		helper.assertTrue(style(helper, name).value().effect().equals(effect), "effect " + style(helper, name).value().effect());
		ServerPlayer player = Knows.player(helper);
		for (ItemStack dust : new ItemStack[] {out, gold}) {
			TrimsGaloreTrim trim = smith(helper, player, dust);
			helper.assertTrue(trim != null && trim.style().isPresent() && trim.style().get().is(TrimsGalore.id(name)), "smithing style " + trim);
			helper.assertTrue(dust == out ? trim.palette().equals(new PaletteSource.Colors(data(helper, name).palette()))
				: trim.palette() instanceof PaletteSource.Blend, "palette " + trim.palette());
		}
	}

	@SharedTest
	public void netherStarStylesGatewayDustAndSmithingCopiesIt(GameTestHelper helper) {
		stylesAndSmiths(helper, "gateway",
			new StyleEffect.AnimatedTexture(new ResourceLocation("block/nether_portal"), 1f, 11, 1, 6, true));
		helper.succeed();
	}

	@SharedTest
	public void dragonBreathStylesVoidedDustAndSmithingCopiesIt(GameTestHelper helper) {
		stylesAndSmiths(helper, "voided", new StyleEffect.EndPortal(2f));
		helper.succeed();
	}

	@SharedTest
	public void echoShardStylesEchoingDustAndSmithingCopiesIt(GameTestHelper helper) {
		stylesAndSmiths(helper, "echoing", new StyleEffect.Echoing());
		helper.succeed();
	}

	@SharedTest
	public void slimeBallStylesSlimeDustAndSmithingCopiesIt(GameTestHelper helper) {
		stylesAndSmiths(helper, "slime", new StyleEffect.Slime(60, 24f, 0.3f));
		helper.succeed();
	}
}
