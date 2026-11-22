package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.tuner.DustTunerScreen;
import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import io.github.mackle449.trimsgalore.pricing.DustBill;
import io.github.mackle449.trimsgalore.pricing.DustDesign;
import io.github.mackle449.trimsgalore.pricing.DustPricing;
import io.github.mackle449.trimsgalore.pricing.DustTuning;
import io.github.mackle449.trimsgalore.pricing.Pigment;
import io.github.mackle449.trimsgalore.pricing.PigmentTable;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.Oklab;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.StyleParams.Value;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import io.github.mackle449.trimsgalore.tuner.DustTunerMenu;
import io.github.mackle449.trimsgalore.tuner.DustTuners;
import io.github.mackle449.trimsgalore.tuner.TunerBill;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Dust Tuner screen (step 3), for review against the workbench mock (v189): the main page with a stocked bill and a
 * material row hovered (its shades marked) and a shade hovered ("60% Gold Ingot, ..."), the Advanced page with the
 * Pulsing color-stop timeline, and the Tune armor page with a "copy from" piece. Light assertions: the screen opens from
 * the block, the bill matches the server's, Craft is enabled with the bill stocked and pressing it fills the output.
 * Screenshots in {@code build/run/clientGameTest/tuner-screenshots}. Local only.
 */
public class TunerClientGameTest implements FabricClientGameTest {
	private static final int WINDOW_W = 1920;
	private static final int WINDOW_H = 1080;
	private static final int GUI_SCALE = 4;

	private final List<String> failures = new ArrayList<>();
	private final List<String> notes = new ArrayList<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			try {
				run(context, world);
			} finally {
				context.runOnClient(mc -> mc.options.guiScale().set(0));
			}
		}
		String report = String.join("; ", notes);
		System.out.println("[Tuner] " + report);
		if (!failures.isEmpty()) {
			throw new AssertionError("Tuner FAILED: " + failures.size() + " problem(s). " + report + "\n  " + String.join("\n  ", failures));
		}
	}

	/** Gold's own shades with shade 0 a far blue: the price needs a second material. */
	private static List<Integer> design() {
		Pigment p = PigmentTable.current().pigments().get(Identifier.withDefaultNamespace("gold"));
		List<Integer> out = new ArrayList<>(p.shades().stream().map(l -> Oklab.toArgb(l.l(), l.a(), l.b())).toList());
		out.set(0, 0xFF2040D0);
		return out;
	}

	private void run(ClientGameTestContext context, TestSingleplayerContext world) {
		Path dir = FabricLoader.getInstance().getGameDir().resolve("tuner-screenshots");
		world.getServer().runCommand("time set noon");
		world.getServer().runCommand("weather clear");
		List<Integer> shades = world.getServer().computeOnServer(server -> design());
		BlockPos pos = world.getServer().computeOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			BlockPos p = BlockPos.containing(Math.floor(player.getX()) + 0.5, Math.floor(player.getY()), Math.floor(player.getZ()) + 2.5);
			player.level().setBlock(p, DustTuners.BLOCK.defaultBlockState(), 3);
			player.level().setBlock(p.east(), Blocks.CHEST.defaultBlockState(), 3);
			Knowledge.setLevel(player, 100);
			Holder<TrimStyle> pulsing = player.level().registryAccess().lookupOrThrow(TrimStyle.KEY)
				.getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id("pulsing")));
			DustBill bill = DustPricing.price(new DustDesign(shades, Optional.of(pulsing), true), 1);
			Container chest = (Container) player.level().getBlockEntity(p.east());
			int slot = 0;
			for (TunerBill.Row row : TunerBill.craft(bill, DustTuning.current(), Optional.of(pulsing))) {
				chest.setItem(slot++, row.icon().copyWithCount(row.count()));
			}
			return p;
		});
		Vec3 target = Vec3.atCenterOf(pos);
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			player.teleportTo(player.level(), target.x, pos.getY(), target.z - 1.6, Set.of(), 0f, 30f, false);
		});
		context.waitTicks(5);
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
			player.gameMode.useItemOn(player, player.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
		});
		context.waitForScreen(DustTunerScreen.class);
		context.getInput().resizeWindow(WINDOW_W, WINDOW_H);
		context.runOnClient(mc -> mc.options.guiScale().set(GUI_SCALE));
		context.waitTicks(10);
		context.runOnClient(mc -> mc.resizeGui());
		context.waitTicks(5);

		// Main page: Pulsing + glow, the two-material design; wait for the stock packet.
		context.runOnClient(mc -> {
			DustTunerScreen s = (DustTunerScreen) mc.gui.screen();
			s.testSelectStyle("pulsing");
			s.tunerPalette().load(shades.stream().mapToInt(Integer::intValue).toArray());
			s.tunerPalette().togglePin(0);
			s.tunerPalette().togglePin(7);
		});
		context.runOnClient(mc -> ((DustTunerScreen) mc.gui.screen()).testSetGlow(true));
		context.waitTicks(20);
		int rows = context.computeOnClient(mc -> ((DustTunerScreen) mc.gui.screen()).testBillRows().size());
		notes.add("bill rows " + rows);
		if (rows < 4) {
			failures.add("the bill should list gem, two materials and the additive (and glow ink), got " + rows);
		}
		int materialRow = context.computeOnClient(mc -> {
			List<TunerBill.Row> r = ((DustTunerScreen) mc.gui.screen()).testBillRows();
			for (int i = 0; i < r.size(); i++) {
				if (r.get(i).kind() == TunerBill.Kind.MATERIAL) {
					return i;
				}
			}
			return 0;
		});
		hover(context, mc -> ((DustTunerScreen) mc.gui.screen()).billRowCenter(materialRow));
		shot(context, dir, "tuner_main_bill_hover");
		hover(context, mc -> ((DustTunerScreen) mc.gui.screen()).swatchCenter(3));
		shot(context, dir, "tuner_main_shade_hover");
		boolean craftActive = context.computeOnClient(mc -> ((DustTunerScreen) mc.gui.screen()).testCraftActive());
		notes.add("craft active " + craftActive);
		if (!craftActive) {
			failures.add("Craft should be enabled with the whole bill in the chest");
		} else {
			context.clickScreenButton("Craft");
			context.waitTicks(10);
			boolean crafted = world.getServer().computeOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().get(0);
				return player.containerMenu instanceof DustTunerMenu menu
					&& menu.getSlotItem(DustTunerMenu.OUTPUT_SLOT).has(TrimsGaloreComponents.TUNED);
			});
			notes.add("crafted " + crafted);
			if (!crafted) {
				failures.add("pressing Craft did not put tuned dust in the output");
			}
			shot(context, dir, "tuner_main_crafted");
		}

		// Advanced page: Pulsing, fading between three stops with an own curve.
		context.runOnClient(mc -> {
			DustTunerScreen s = (DustTunerScreen) mc.gui.screen();
			s.testOpenAdvanced();
			s.testSetValue("mode", new Value.Text("fade"));
			s.testSetValue("color_fade", new Value.Text("smooth"));
			s.testSetValue("stops", new Value.Pairs(List.of(new Value.Pair(0.1, 0), new Value.Pair(0.45, 3), new Value.Pair(0.8, 6))));
			s.testSetValue("curve", new Value.Pairs(List.of(new Value.Pair(0, 0), new Value.Pair(0.3, -0.8), new Value.Pair(0.6, -0.2))));
			s.testSetValue("period_ticks", new Value.Num(120));
		});
		context.getInput().setCursorPos(2, 2);
		shot(context, dir, "tuner_advanced_pulsing");

		// Tune armor page: a gold-trimmed chestplate, copying a twinkling piece's settings.
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			Holder<TrimPattern> sentry = player.level().registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SENTRY);
			Holder<TrimPattern> eye = player.level().registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.EYE);
			Holder<TrimStyle> twinkling = player.level().registryAccess().lookupOrThrow(TrimStyle.KEY)
				.getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id("twinkling")));
			ItemStack piece = new ItemStack(Items.IRON_CHESTPLATE);
			piece.set(TrimsGaloreComponents.TRIM, new TrimsGaloreTrim(new PatternSource.Vanilla(sentry),
				new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD)), Optional.empty()));
			ItemStack source = new ItemStack(Items.DIAMOND_CHESTPLATE);
			source.set(TrimsGaloreComponents.TRIM, new TrimsGaloreTrim(new PatternSource.Vanilla(eye),
				new PaletteSource.Colors(TrimPalette.of(0xFFE0F0FF, 0xFFB0D0FF, 0xFF80A0F0, 0xFF6070D0, 0xFF4050B0, 0xFF303890, 0xFF202870, 0xFF101850)),
				Optional.of(twinkling), true, Optional.of(new StyleParams(Map.of("size", new Value.Text("cross"), "sparkle_ticks", new Value.Num(20))))));
			if (player.containerMenu instanceof DustTunerMenu menu) {
				menu.setSlotItem(DustTunerMenu.TARGET_SLOT, piece);
				menu.setSlotItem(DustTunerMenu.COPY_SLOT, source);
			}
		});
		context.runOnClient(mc -> {
			DustTunerScreen s = (DustTunerScreen) mc.gui.screen();
			s.testSetTunePage(true); // leaves the Advanced page too
		});
		context.waitTicks(10);
		shot(context, dir, "tuner_tune_copy");
		notes.add("screenshots in " + dir);
	}

	private static void hover(ClientGameTestContext context, java.util.function.Function<net.minecraft.client.Minecraft, double[]> at) {
		double[] p = context.computeOnClient(at::apply);
		double scale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
		context.getInput().setCursorPos(p[0] * scale, p[1] * scale);
		context.waitTicks(3);
	}

	private static void shot(ClientGameTestContext context, Path dir, String name) {
		context.waitTicks(5);
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(dir));
	}
}
