package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.pricing.DustBill;
import io.github.mackle449.trimsgalore.pricing.DustDesign;
import io.github.mackle449.trimsgalore.pricing.DustPricing;
import io.github.mackle449.trimsgalore.pricing.Pigment;
import io.github.mackle449.trimsgalore.pricing.PigmentTable;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.Oklab;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.StyleParams.Value;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import io.github.mackle449.trimsgalore.trim.TunedDust;
import io.github.mackle449.trimsgalore.tuner.DustTuner;
import io.github.mackle449.trimsgalore.tuner.DustTunerMenu;
import io.github.mackle449.trimsgalore.tuner.DustTuners;
import io.github.mackle449.trimsgalore.tuner.TunerBill;
import io.github.mackle449.trimsgalore.tuner.TunerSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.Blocks;

/**
 * Dust Tuner step 3 (server): Craft takes exactly the server's own bill from every adjacent container, an under-paid
 * craft and a tampered design or count are rejected with nothing taken, Modify charges only what the design adds,
 * and a tuned dust trims with its colors and params.
 */
public class TunerGameTests {
	private static final BlockPos TUNER = new BlockPos(2, 2, 2);

	private static Holder<TrimStyle> style(GameTestHelper helper, String path) {
		return helper.getLevel().registryAccess().lookupOrThrow(TrimStyle.KEY).getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id(path)));
	}

	private static Holder<TrimPattern> pattern(GameTestHelper helper, ResourceKey<TrimPattern> key) {
		return helper.getLevel().registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(key);
	}

	/** A tuner with a chest east and a barrel west of it, and a menu bound to it (as the block opens it). */
	private static DustTunerMenu tuner(GameTestHelper helper, ServerPlayer player) {
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); // mock players may start creative (free tuner)
		helper.setBlock(TUNER, DustTuners.BLOCK);
		helper.setBlock(TUNER.east(), Blocks.CHEST);
		helper.setBlock(TUNER.west(), Blocks.BARREL);
		DustTunerMenu menu = new DustTunerMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(TUNER)));
		player.containerMenu = menu;
		return menu;
	}

	private static Container chest(GameTestHelper helper) {
		return (Container) helper.getBlockEntity(TUNER.east(), net.minecraft.world.level.block.entity.BlockEntity.class);
	}

	private static Container barrel(GameTestHelper helper) {
		return (Container) helper.getBlockEntity(TUNER.west(), net.minecraft.world.level.block.entity.BlockEntity.class);
	}

	private static void put(Container c, ItemStack stack) {
		for (int i = 0; i < c.getContainerSize(); i++) {
			if (c.getItem(i).isEmpty()) {
				c.setItem(i, stack);
				return;
			}
		}
		throw new IllegalStateException("container full");
	}

	private static int count(GameTestHelper helper, Item item) {
		int n = 0;
		for (Container c : List.of(chest(helper), barrel(helper))) {
			for (int i = 0; i < c.getContainerSize(); i++) {
				if (c.getItem(i).is(item)) {
					n += c.getItem(i).getCount();
				}
			}
		}
		return n;
	}

	/** A material's own pigment shades as a design palette (a plain vanilla palette: bills that material only). */
	private static List<Integer> palette(String material) {
		Pigment p = PigmentTable.current().pigments().get(Identifier.withDefaultNamespace(material));
		return p.shades().stream().map(l -> Oklab.toArgb(l.l(), l.a(), l.b())).toList();
	}

	/** {@code material}'s palette with shade 0 swapped for a far blue, so the price needs a second material. */
	private static List<Integer> twoMaterials(String material) {
		List<Integer> out = new ArrayList<>(palette(material));
		out.set(0, 0xFF2040D0);
		return out;
	}

	/** Puts every row of the server's bill in the two containers (first half of each row east, rest west). */
	private static void stock(GameTestHelper helper, List<TunerBill.Row> rows, int shortBy) {
		for (int r = 0; r < rows.size(); r++) {
			TunerBill.Row row = rows.get(r);
			int n = row.count() - (r == rows.size() - 1 ? shortBy : 0);
			int east = n / 2;
			if (east > 0) {
				put(chest(helper), row.icon().copyWithCount(east));
			}
			if (n - east > 0) {
				put(barrel(helper), row.icon().copyWithCount(n - east));
			}
		}
	}

	private static List<TunerBill.Row> rows(List<Integer> shades, TunerSettings settings, int count) {
		DustBill bill = DustPricing.price(new DustDesign(shades, settings.style(), settings.glow()), count);
		return TunerBill.craft(bill, io.github.mackle449.trimsgalore.pricing.DustTuning.current(), settings.style());
	}

	@GameTest
	public void craftTakesExactlyTheBillFromEveryAdjacentContainer(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		DustTunerMenu menu = tuner(helper, player);
		TunerSettings settings = new TunerSettings(Optional.of(style(helper, "pulsing")), true, Optional.empty());
		List<Integer> shades = twoMaterials("gold");
		List<TunerBill.Row> rows = rows(shades, settings, 3);
		helper.assertTrue(rows.size() >= 5, "gem, two materials, additive, ink expected: " + rows.size());
		stock(helper, rows, 0);
		put(chest(helper), new ItemStack(Items.DIRT, 5));
		DustTuner.Result result = DustTuner.craft(player, menu, shades, settings, 3);
		helper.assertTrue(result.ok(), "craft refused: " + result.key());
		for (TunerBill.Row row : rows) {
			helper.assertTrue(count(helper, row.icon().getItem()) == 0, "left over " + row.icon());
		}
		helper.assertTrue(count(helper, Items.DIRT) == 5, "took an unrelated item");
		ItemStack out = menu.getSlotItem(DustTunerMenu.OUTPUT_SLOT);
		TunedDust tuned = out.get(TrimsGaloreComponents.TUNED);
		helper.assertTrue(out.is(TrimsGaloreItems.TRIMMING_DUST) && out.getCount() == 3 && tuned != null, "output " + out);
		helper.assertTrue(!out.has(TrimsGaloreComponents.DUST), "tuned dust must have no composition");
		TrimStyleComponent style = out.get(TrimsGaloreComponents.STYLE);
		helper.assertTrue(style != null && style.glow() && style.style().get().is(TrimsGalore.id("pulsing")), "style " + style);
		DustBill bill = DustPricing.price(new DustDesign(shades, settings.style(), true), 3);
		helper.assertTrue(tuned.palette().orElseThrow().colors().equals(bill.approximated()), "palette is the price's approximation");
		helper.succeed();
	}

	@GameTest
	public void creativeCraftsFreeWithoutAChestButSurvivalNeedsOne(GameTestHelper helper) {
		TunerSettings settings = new TunerSettings(Optional.of(style(helper, "twinkling")), false, Optional.empty());
		List<Integer> shades = palette("gold");
		for (boolean creative : new boolean[] {true, false}) {
			ServerPlayer player = Knows.player(helper);
			DustTunerMenu menu = tuner(helper, player);
			helper.setBlock(TUNER.east(), Blocks.AIR); // no chest nearby
			helper.setBlock(TUNER.west(), Blocks.AIR);
			player.setGameMode(creative ? net.minecraft.world.level.GameType.CREATIVE : net.minecraft.world.level.GameType.SURVIVAL);
			DustTuner.Result result = DustTuner.craft(player, menu, shades, settings, 2);
			if (creative) {
				helper.assertTrue(result.ok(), "creative craft refused: " + result.key());
				ItemStack out = menu.getSlotItem(DustTunerMenu.OUTPUT_SLOT);
				helper.assertTrue(out.is(TrimsGaloreItems.TRIMMING_DUST) && out.getCount() == 2, "creative output " + out);
			} else {
				helper.assertTrue(!result.ok() && result.key().equals("no_container"), "survival: " + result.key());
				helper.assertTrue(menu.getSlotItem(DustTunerMenu.OUTPUT_SLOT).isEmpty(), "survival output filled");
			}
		}
		helper.succeed();
	}

	@GameTest
	public void underPaidCraftIsRejectedAndTakesNothing(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		DustTunerMenu menu = tuner(helper, player);
		TunerSettings settings = new TunerSettings(Optional.of(style(helper, "twinkling")), false, Optional.empty());
		List<Integer> shades = palette("gold");
		List<TunerBill.Row> rows = rows(shades, settings, 2);
		stock(helper, rows, 1); // the last row one short
		DustTuner.Result result = DustTuner.craft(player, menu, shades, settings, 2);
		helper.assertTrue(!result.ok() && result.key().equals("missing"), "short craft: " + result.key());
		for (int r = 0; r < rows.size(); r++) {
			int expected = rows.get(r).count() - (r == rows.size() - 1 ? 1 : 0);
			helper.assertTrue(count(helper, rows.get(r).icon().getItem()) == expected, "took items from row " + r);
		}
		helper.assertTrue(menu.getSlotItem(DustTunerMenu.OUTPUT_SLOT).isEmpty(), "output filled");
		helper.succeed();
	}

	@GameTest
	public void tamperedPriceDesignAndCountAreIgnored(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		DustTunerMenu menu = tuner(helper, player);
		TunerSettings settings = new TunerSettings(Optional.of(style(helper, "pulsing")), false,
			Optional.of(new StyleParams(Map.of("periodTicks", new Value.Num(99999), "bogus", new Value.Num(1)))));
		// A client claims the two-material design costs what plain gold does: the server prices it itself.
		List<Integer> real = twoMaterials("gold");
		List<TunerBill.Row> claimed = rows(palette("gold"), settings, 1);
		stock(helper, claimed, 0);
		DustTuner.Result cheap = DustTuner.craft(player, menu, real, settings, 1);
		helper.assertTrue(!cheap.ok() && cheap.key().equals("missing"), "accepted a client's price: " + cheap.key());
		helper.assertTrue(count(helper, TrimsGaloreItems.STYLISH_GEM) == 1, "took items for a refused craft");
		// Bad counts and see-through shades are refused before anything is priced.
		helper.assertTrue(DustTuner.craft(player, menu, real, settings, 0).key().equals("bad_count"), "count 0");
		helper.assertTrue(DustTuner.craft(player, menu, real, settings, 65).key().equals("bad_count"), "count 65");
		List<Integer> clear = new ArrayList<>(real);
		clear.set(3, 0x00FFFFFF);
		helper.assertTrue(DustTuner.craft(player, menu, clear, settings, 1).key().equals("bad_design"), "transparent shade");
		// With the real bill stocked, the craft takes exactly that and clamps the params (lenient names, unknown dropped).
		List<TunerBill.Row> actual = rows(real, settings, 1);
		stock(helper, actual, 0);
		DustTuner.Result ok = DustTuner.craft(player, menu, real, settings, 1);
		helper.assertTrue(ok.ok(), "real bill refused: " + ok.key());
		TunedDust tuned = menu.getSlotItem(DustTunerMenu.OUTPUT_SLOT).get(TrimsGaloreComponents.TUNED);
		StyleParams params = tuned.params().orElseThrow();
		helper.assertTrue(params.number("period_ticks").orElse(0.0) == 2400 && !params.values().containsKey("bogus"), "params " + params);
		helper.succeed();
	}

	@GameTest
	public void modifyChargesOnlyWhatTheDesignAdds(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		DustTunerMenu menu = tuner(helper, player);
		ItemStack goldDust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST, 3);
		goldDust.set(TrimsGaloreComponents.DUST, DustComposition.of(TrimMaterials.GOLD));
		menu.setSlotItem(DustTunerMenu.DUST_SLOT, goldDust);
		put(chest(helper), new ItemStack(TrimsGaloreItems.STYLISH_GEM, 1));
		put(chest(helper), new ItemStack(Items.GOLD_INGOT, 5));
		put(chest(helper), new ItemStack(Items.BLAZE_POWDER, 3));
		put(barrel(helper), new ItemStack(Items.GLOW_INK_SAC, 3));
		TunerSettings pulsingGlow = new TunerSettings(Optional.of(style(helper, "pulsing")), true, Optional.empty());
		DustTuner.Result result = DustTuner.modify(player, menu, palette("gold"), pulsingGlow);
		helper.assertTrue(result.ok(), "modify refused: " + result.key());
		helper.assertTrue(count(helper, Items.BLAZE_POWDER) == 0 && count(helper, Items.GLOW_INK_SAC) == 0, "additive and ink not taken");
		helper.assertTrue(count(helper, Items.GOLD_INGOT) == 5, "charged gold the dust already had");
		helper.assertTrue(count(helper, TrimsGaloreItems.STYLISH_GEM) == 1, "charged a gem");
		ItemStack modified = menu.getSlotItem(DustTunerMenu.DUST_SLOT);
		helper.assertTrue(modified.getCount() == 3 && modified.has(TrimsGaloreComponents.TUNED) && !modified.has(TrimsGaloreComponents.DUST),
			"modified " + modified);
		// Again with the same settings: free. A second material: charged for it alone.
		helper.assertTrue(DustTuner.modify(player, menu, palette("gold"), pulsingGlow).ok(), "a no-change modify must be free");
		List<Integer> shades = twoMaterials("gold");
		DustBill bill = DustPricing.price(new DustDesign(shades, pulsingGlow.style(), true), 1);
		List<TunerBill.Row> added = TunerBill.modify(modified, bill, pulsingGlow, PigmentTable.current(),
			io.github.mackle449.trimsgalore.pricing.DustTuning.current());
		helper.assertTrue(added.size() == 1 && added.getFirst().kind() == TunerBill.Kind.MATERIAL && added.getFirst().count() == 3,
			"only the new material: " + added.size());
		helper.assertTrue(!DustTuner.modify(player, menu, shades, pulsingGlow).ok(), "new material without stock");
		put(barrel(helper), added.getFirst().icon().copyWithCount(3));
		helper.assertTrue(DustTuner.modify(player, menu, shades, pulsingGlow).ok(), "new material stocked");
		helper.assertTrue(count(helper, added.getFirst().icon().getItem()) == 0 && count(helper, Items.GOLD_INGOT) == 5, "charged wrong");
		helper.succeed();
	}

	@GameTest
	public void modifyKeepsASpecialDustSpecial(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper);
		DustTunerMenu menu = tuner(helper, player);
		ItemStack special = new ItemStack(TrimsGaloreItems.TRIMMING_DUST, 2);
		special.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(style(helper, "magmatic")));
		menu.setSlotItem(DustTunerMenu.DUST_SLOT, special);
		put(chest(helper), new ItemStack(Items.GLOW_INK_SAC, 2));
		put(chest(helper), new ItemStack(Items.TWISTING_VINES, 1)); // unrelated
		// Switching to another style would end the special: refused, nothing changes.
		TunerSettings other = new TunerSettings(Optional.of(style(helper, "twinkling")), false, Optional.empty());
		DustTuner.Result refused = DustTuner.modify(player, menu, palette("gold"), other);
		helper.assertTrue(!refused.ok() && refused.key().equals("style_locked"), "restyled special dust: " + refused.key());
		helper.assertTrue(ItemStack.matches(menu.getSlotItem(DustTunerMenu.DUST_SLOT), special), "refused modify changed the dust");
		// Its own style with new settings and glow: stays special (no palette, no composition), pays only the ink.
		TunerSettings own = new TunerSettings(Optional.of(style(helper, "magmatic")), true,
			Optional.of(new StyleParams(Map.of("speed", new Value.Num(2)))));
		DustTuner.Result ok = DustTuner.modify(player, menu, palette("gold"), own);
		helper.assertTrue(ok.ok(), "modify refused: " + ok.key());
		ItemStack out = menu.getSlotItem(DustTunerMenu.DUST_SLOT);
		TunedDust tuned = out.get(TrimsGaloreComponents.TUNED);
		helper.assertTrue(out.getCount() == 2 && TunedDust.isSpecial(out) && tuned != null && tuned.palette().isEmpty()
			&& !out.has(TrimsGaloreComponents.DUST), "no longer special: " + out);
		helper.assertTrue(out.get(TrimsGaloreComponents.STYLE).glow() && out.get(TrimsGaloreComponents.STYLE).style().get().is(TrimsGalore.id("magmatic")),
			"style/glow " + out.get(TrimsGaloreComponents.STYLE));
		helper.assertTrue(tuned.params().orElseThrow().number("speed").orElse(0.0) == 2, "params " + tuned.params());
		helper.assertTrue(count(helper, Items.GLOW_INK_SAC) == 0 && count(helper, Items.TWISTING_VINES) == 1, "charged wrong");
		helper.assertTrue(io.github.mackle449.trimsgalore.knowledge.KnowledgeGate.dustLevel(out)
			>= io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels.current().specialLevel(), "special level lost");
		TrimsGaloreTrim trim = DustTrimRecipe.dustTrim(out, new PatternSource.Vanilla(pattern(helper, TrimPatterns.SENTRY))).orElseThrow();
		helper.assertTrue(trim.palette() instanceof PaletteSource.None && trim.styleParams().isPresent(), "smithing " + trim);
		helper.succeed();
	}

	@GameTest
	public void tunedDustTrimsWithItsColorsAndParamsAndIsFinal(GameTestHelper helper) {
		TunerSettings settings = new TunerSettings(Optional.of(style(helper, "pulsing")), false,
			Optional.of(new StyleParams(Map.of("mode", new Value.Text("fade"),
				"stops", new Value.Pairs(List.of(new Value.Pair(0.2, 1), new Value.Pair(0.7, 4)))))));
		TrimPalette palette = TrimPalette.of(palette("gold").stream().mapToInt(Integer::intValue).toArray());
		ItemStack dust = DustTuner.tunedDust(palette, settings, 1);
		TrimsGaloreTrim trim = DustTrimRecipe.dustTrim(dust, new PatternSource.Vanilla(pattern(helper, TrimPatterns.SENTRY))).orElseThrow();
		helper.assertTrue(trim.palette().equals(new PaletteSource.Colors(palette)), "palette " + trim.palette());
		helper.assertTrue(trim.styleParams().orElseThrow().pairs("stops").orElseThrow().size() == 2, "stops lost");
		helper.assertTrue(dust.getHoverName().getString().equals("Tuned Dust"), "name " + dust.getHoverName().getString());
		helper.assertTrue(!dust.has(TrimsGaloreComponents.DUST), "tuned dust has a composition");
		helper.succeed();
	}
}
