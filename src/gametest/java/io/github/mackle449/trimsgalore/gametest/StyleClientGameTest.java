package io.github.mackle449.trimsgalore.gametest;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.render.CustomTrimTextures;
import io.github.mackle449.trimsgalore.client.render.PixelImage;
import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;

/**
 * Glow pulse acceptance: pulsing and glowing trim styles render through the real paths (armor mixin, icon
 * wrappers), and unstyled trims are untouched. All shots are at midnight with no block light.
 *
 * <ul>
 *   <li>Worn (armor stand, gold dust on iron): pulsing at its peak (style clock pinned to 0) equals glowing pixel for
 *       pixel; at its trough (half a period) it equals the unstyled trim; a quarter period in it sits strictly
 *       between them (brighter than unstyled, darker than glowing).</li>
 *   <li>In the world (item frame, FIXED item path shared with held and dropped items): glowing armor and dust read
 *       back brighter than unstyled; pulsing equals glowing at the peak and unstyled at the trough.</li>
 *   <li>Inventory (GUI): items are always full-bright, so pulsing is a color pulse there (told apart by
 *       {@code ItemDisplayContext.GUI}): icons equal unstyled at the peak and are darker at the trough. A glowing
 *       icon equals unstyled (asserted).</li>
 * </ul>
 * The style clock is pinned with {@link StyleRenderer#overrideClock} so shots are deterministic.
 * Local only: it needs a real client, so it is not part of {@code ./gradlew build}.
 */
public class StyleClientGameTest implements FabricClientGameTest {
	private static final DustComposition GOLD = DustComposition.of(TrimMaterials.GOLD);
	/** Pulsing defaults: period 40 ticks, so 0 = peak, 10 = halfway, 20 = trough. */
	private static final double PEAK = 0;
	private static final double QUARTER = 10;
	private static final double TROUGH = 20;
	/** A brighter shot must have at least this many brighter pixels in the region (and a larger luminance sum). */
	private static final long MIN_BRIGHTER = 50;

	private final List<String> failures = new ArrayList<>();
	private final List<String> notes = new ArrayList<>();

	private record Styles(Holder<TrimPattern> sentry, Holder<TrimStyle> pulsing, Holder<TrimStyle> glowing) {
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			try {
				run(context, world);
			} finally {
				StyleRenderer.overrideClock(null);
				context.runOnClient(mc -> CustomTrimTextures.cache().clear());
			}
		}
		String report = String.join("; ", notes);
		System.out.println("[Style] " + report);
		if (!failures.isEmpty()) {
			throw new AssertionError("Style rendering FAILED: " + failures.size() + " problem(s). " + report + "\n  " + String.join("\n  ", failures));
		}
	}

	private void run(ClientGameTestContext context, TestSingleplayerContext world) {
		Path dir = FabricLoader.getInstance().getGameDir().resolve("style-screenshots");
		Styles styles = world.getServer().computeOnServer(s -> new Styles(
			s.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SENTRY),
			s.registryAccess().lookupOrThrow(TrimStyle.KEY).getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id("pulsing"))),
			s.registryAccess().lookupOrThrow(TrimStyle.KEY).getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id("glowing")))));
		Function<Optional<Holder<TrimStyle>>, Function<ItemStack, ItemStack>> trim = style -> stack -> {
			stack.set(TrimsGaloreComponents.TRIM, new TrimsGaloreTrim(styles.sentry(), new PaletteSource.Blend(GOLD), style));
			return stack;
		};
		Function<Optional<Holder<TrimStyle>>, ItemStack> dust = style -> {
			ItemStack stack = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
			stack.set(TrimsGaloreComponents.DUST, GOLD);
			style.ifPresent(s -> stack.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(s)));
			return stack;
		};
		Optional<Holder<TrimStyle>> none = Optional.empty();
		Optional<Holder<TrimStyle>> pulsing = Optional.of(styles.pulsing());
		Optional<Holder<TrimStyle>> glowing = Optional.of(styles.glowing());

		// Dark scene: midnight, clear, no light sources. Spectator keeps hands out of the picture.
		world.getServer().runCommand("time set midnight");
		world.getServer().runCommand("weather clear");
		world.getServer().runCommand("gamemode spectator @p");
		BlockPos origin = world.getServer().computeOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			double x = Math.floor(player.getX()) + 0.5;
			double y = Math.floor(player.getY());
			double z = Math.floor(player.getZ()) + 0.5;
			player.teleportTo(player.level(), x, y, z, Set.of(), 0f, 8f, false);
			ArmorStand stand = new ArmorStand(player.level(), x, y, z + 3.0);
			stand.setNoGravity(true);
			stand.setYRot(180f);
			player.level().addFreshEntity(stand);
			return BlockPos.containing(x, y, z);
		});
		context.runOnClient(mc -> {
			if (!mc.gui.hud.isHidden()) {
				mc.gui.hud.toggle();
			}
		});
		int blockLight = context.computeOnClient(mc -> mc.level.getBrightness(LightLayer.BLOCK, origin.offset(0, 1, 3)));
		notes.add("block light at the stand " + blockLight);
		if (blockLight != 0) {
			failures.add("scene is not dark: block light " + blockLight + " at the stand");
		}

		// ---- worn armor ----
		StyleRenderer.overrideClock(PEAK);
		PixelImage untrimmed = wornShot(context, world, dir, "worn_untrimmed", stack -> stack);
		int[] stand = {untrimmed.width() * 38 / 100, untrimmed.height() * 30 / 100, untrimmed.width() * 24 / 100, untrimmed.height() * 52 / 100};
		PixelImage plain = wornShot(context, world, dir, "worn_dust_gold_unstyled", trim.apply(none));
		requireChanged("worn: gold dust trim vs untrimmed", stand, untrimmed, plain);
		PixelImage glow = wornShot(context, world, dir, "worn_dust_gold_glowing_dark", trim.apply(glowing));
		requireBrighter("worn: glowing vs unstyled", stand, glow, plain);
		PixelImage peak = wornShot(context, world, dir, "worn_dust_gold_pulsing_peak_dark", trim.apply(pulsing));
		requireIdentical("worn: pulsing at peak vs glowing", stand, peak, glow);
		StyleRenderer.overrideClock(QUARTER);
		PixelImage quarter = wornShot(context, world, dir, "worn_dust_gold_pulsing_quarter_dark", trim.apply(pulsing));
		StyleRenderer.overrideClock(TROUGH);
		PixelImage trough = wornShot(context, world, dir, "worn_dust_gold_pulsing_trough_dark", trim.apply(pulsing));
		requireIdentical("worn: pulsing at trough vs unstyled", stand, trough, plain);
		requireBrighter("worn: pulsing halfway vs unstyled", stand, quarter, plain);
		requireBrighter("worn: glowing vs pulsing halfway", stand, glow, quarter);
		requireDiffers("worn: pulsing halfway vs peak", stand, quarter, peak);
		requireDiffers("worn: pulsing halfway vs trough", stand, quarter, trough);
		// Only trim pixels may change with style: wherever the unstyled trim equals the untrimmed armor, every style must too.
		requireOnlyTrimChanged("worn: glowing", stand, untrimmed, plain, glow);
		requireOnlyTrimChanged("worn: pulsing glow 1 (peak)", stand, untrimmed, plain, peak);
		requireOnlyTrimChanged("worn: pulsing glow 0.5 (halfway)", stand, untrimmed, plain, quarter);
		requireOnlyTrimChanged("worn: pulsing glow 0 (trough)", stand, untrimmed, plain, trough);
		StyleRenderer.overrideClock(PEAK);

		// ---- in the world: an item frame facing the camera (same item path as held and dropped items) ----
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			player.level().getEntitiesOfClass(ArmorStand.class, player.getBoundingBox().inflate(8)).forEach(ArmorStand::discard);
			player.level().setBlockAndUpdate(origin.offset(0, 1, 3), Blocks.STONE.defaultBlockState());
			ItemFrame frame = new ItemFrame(player.level(), origin.offset(0, 1, 2), Direction.NORTH);
			player.level().addFreshEntity(frame);
		});
		int[] center = {untrimmed.width() * 35 / 100, untrimmed.height() * 20 / 100, untrimmed.width() * 30 / 100, untrimmed.height() * 60 / 100};
		PixelImage frameBare = frameShot(context, world, dir, "frame_chestplate_untrimmed", new ItemStack(Items.IRON_CHESTPLATE));
		PixelImage frameArmor = frameShot(context, world, dir, "frame_chestplate_unstyled", trim.apply(none).apply(new ItemStack(Items.IRON_CHESTPLATE)));
		PixelImage frameArmorGlow = frameShot(context, world, dir, "frame_chestplate_glowing_dark",
			trim.apply(glowing).apply(new ItemStack(Items.IRON_CHESTPLATE)));
		requireBrighter("item frame: glowing chestplate vs unstyled", center, frameArmorGlow, frameArmor);
		PixelImage framePeak = frameShot(context, world, dir, "frame_chestplate_pulsing_peak_dark",
			trim.apply(pulsing).apply(new ItemStack(Items.IRON_CHESTPLATE)));
		requireIdentical("item frame: pulsing chestplate at peak vs glowing", center, framePeak, frameArmorGlow);
		StyleRenderer.overrideClock(TROUGH);
		PixelImage frameTrough = frameShot(context, world, dir, "frame_chestplate_pulsing_trough_dark",
			trim.apply(pulsing).apply(new ItemStack(Items.IRON_CHESTPLATE)));
		requireIdentical("item frame: pulsing chestplate at trough vs unstyled", center, frameTrough, frameArmor);
		StyleRenderer.overrideClock(QUARTER);
		PixelImage frameQuarter = frameShot(context, world, dir, "frame_chestplate_pulsing_quarter_dark",
			trim.apply(pulsing).apply(new ItemStack(Items.IRON_CHESTPLATE)));
		requireBrighter("item frame: pulsing chestplate halfway vs unstyled", center, frameQuarter, frameArmor);
		requireOnlyTrimChanged("item frame: glowing chestplate", center, frameBare, frameArmor, frameArmorGlow);
		requireOnlyTrimChanged("item frame: pulsing chestplate glow 1 (peak)", center, frameBare, frameArmor, framePeak);
		requireOnlyTrimChanged("item frame: pulsing chestplate glow 0.5 (halfway)", center, frameBare, frameArmor, frameQuarter);
		requireOnlyTrimChanged("item frame: pulsing chestplate glow 0 (trough)", center, frameBare, frameArmor, frameTrough);
		StyleRenderer.overrideClock(PEAK);
		PixelImage frameDust = frameShot(context, world, dir, "frame_dust_unstyled", dust.apply(none));
		PixelImage frameDustGlow = frameShot(context, world, dir, "frame_dust_glowing_dark", dust.apply(glowing));
		requireBrighter("item frame: glowing dust vs unstyled", center, frameDustGlow, frameDust);
		PixelImage frameDustPeak = frameShot(context, world, dir, "frame_dust_pulsing_peak_dark", dust.apply(pulsing));
		requireIdentical("item frame: pulsing dust at peak vs glowing", center, frameDustPeak, frameDustGlow);

		// ---- inventory icons ----
		world.getServer().runCommand("gamemode survival @p");
		context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
		context.getInput().setCursorPos(2, 2);
		int[] slots = context.computeOnClient(mc -> {
			int scale = (int) mc.getWindow().getGuiScale();
			int left = (mc.getWindow().getGuiScaledWidth() - 176) / 2;
			int top = (mc.getWindow().getGuiScaledHeight() - 166) / 2;
			return new int[] {(left + 7) * scale, (top + 83) * scale, 38 * scale, 18 * scale}; // inventory slots 9 and 10
		});
		PixelImage guiPlain = guiShot(context, world, dir, "inventory_unstyled", trim.apply(none), dust.apply(none));
		PixelImage guiPeak = guiShot(context, world, dir, "inventory_pulsing_peak_dark", trim.apply(pulsing), dust.apply(pulsing));
		requireIdentical("inventory: pulsing at peak vs unstyled", slots, guiPeak, guiPlain);
		StyleRenderer.overrideClock(TROUGH);
		PixelImage guiTrough = guiShot(context, world, dir, "inventory_pulsing_trough_dark", trim.apply(pulsing), dust.apply(pulsing));
		StyleRenderer.overrideClock(QUARTER);
		PixelImage guiQuarter = guiShot(context, world, dir, "inventory_pulsing_quarter_dark", trim.apply(pulsing), dust.apply(pulsing));
		int[] armorSlot = {slots[0], slots[1], slots[2] / 2, slots[3]};
		int[] dustSlot = {slots[0] + slots[2] / 2, slots[1], slots[2] / 2, slots[3]};
		requireBrighter("inventory: unstyled vs pulsing trough", slots, guiPlain, guiTrough);
		requireBrighter("inventory: pulsing chestplate icon peak vs trough", armorSlot, guiPeak, guiTrough);
		requireBrighter("inventory: pulsing dust icon peak vs trough", dustSlot, guiPeak, guiTrough);
		requireDiffers("inventory: pulsing trough vs quarter", slots, guiTrough, guiQuarter);
		StyleRenderer.overrideClock(PEAK);
		PixelImage guiGlow = guiShot(context, world, dir, "inventory_glowing", trim.apply(glowing), dust.apply(glowing));
		requireIdentical("inventory: glowing vs unstyled (GUI items are already full-bright)", slots, guiGlow, guiPlain);
		context.setScreen(() -> null);
		notes.add("screenshots in " + dir);
	}

	// ---- shots ----------------------------------------------------------------------------------------------

	private PixelImage wornShot(ClientGameTestContext context, TestSingleplayerContext world, Path dir, String name,
		Function<ItemStack, ItemStack> trim) {
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			ArmorStand stand = player.level().getEntitiesOfClass(ArmorStand.class, player.getBoundingBox().inflate(8)).get(0);
			stand.setItemSlot(EquipmentSlot.CHEST, trim.apply(new ItemStack(Items.IRON_CHESTPLATE)));
			stand.setItemSlot(EquipmentSlot.LEGS, trim.apply(new ItemStack(Items.IRON_LEGGINGS)));
		});
		context.waitTicks(10);
		// The horizon is in the compared region: let distant chunks finish rendering so it is the same in every shot.
		world.getConnection().waitForChunksRender();
		return shot(context, dir, name);
	}

	private PixelImage frameShot(ClientGameTestContext context, TestSingleplayerContext world, Path dir, String name, ItemStack item) {
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			player.level().getEntitiesOfClass(ItemFrame.class, player.getBoundingBox().inflate(8)).get(0).setItem(item.copy(), false);
		});
		context.waitTicks(10);
		world.getConnection().waitForChunksRender();
		return shot(context, dir, name);
	}

	private PixelImage guiShot(ClientGameTestContext context, TestSingleplayerContext world, Path dir, String name,
		Function<ItemStack, ItemStack> trim, ItemStack dust) {
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			player.getInventory().setItem(9, trim.apply(new ItemStack(Items.IRON_CHESTPLATE)));
			player.getInventory().setItem(10, dust.copy());
		});
		context.waitTicks(10);
		return shot(context, dir, name);
	}

	private static PixelImage shot(ClientGameTestContext context, Path dir, String name) {
		Path file = context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(dir));
		try (InputStream in = Files.newInputStream(file); NativeImage image = NativeImage.read(in)) {
			int[] argb = new int[image.getWidth() * image.getHeight()];
			for (int y = 0; y < image.getHeight(); y++) {
				for (int x = 0; x < image.getWidth(); x++) {
					argb[y * image.getWidth() + x] = image.getPixel(x, y);
				}
			}
			return new PixelImage(image.getWidth(), image.getHeight(), argb);
		} catch (IOException e) {
			throw new IllegalStateException("Cannot read screenshot " + file, e);
		}
	}

	// ---- checks ---------------------------------------------------------------------------------------------

	private static PixelImage.Diff region(int[] r, PixelImage a, PixelImage b) {
		return PixelImage.compareRegion(a, r[0], r[1], b, r[0], r[1], r[2], r[3]);
	}

	private static int luma(int argb) {
		return ((argb >> 16) & 0xFF) + ((argb >> 8) & 0xFF) + (argb & 0xFF);
	}

	private void requireIdentical(String what, int[] r, PixelImage a, PixelImage b) {
		PixelImage.Diff diff = region(r, a, b);
		notes.add(what + ": " + diff.describe());
		if (!diff.identical()) {
			failures.add(what + ": must be identical, " + diff.describe());
		}
	}

	private void requireDiffers(String what, int[] r, PixelImage a, PixelImage b) {
		long mismatches = region(r, a, b).mismatches();
		notes.add(what + ": " + mismatches + " px differ");
		if (mismatches == 0) {
			failures.add(what + ": must differ");
		}
	}

	private void requireChanged(String what, int[] r, PixelImage a, PixelImage b) {
		long mismatches = region(r, a, b).mismatches();
		notes.add(what + ": " + mismatches + " px differ");
		if (mismatches < 100) {
			failures.add(what + ": the trim must change >= 100 px, got " + mismatches);
		}
	}

	/**
	 * Only trim pixels may change with a style: the pixels where {@code plain} (unstyled trim) differs from
	 * {@code bare} (no trim) are the trim mask; every pixel outside it must be identical in {@code styled} and
	 * {@code plain} (the armor base keeps its lighting), and the mask must be non-trivial.
	 */
	private void requireOnlyTrimChanged(String what, int[] r, PixelImage bare, PixelImage plain, PixelImage styled) {
		long trim = 0;
		long outside = 0;
		for (int y = r[1]; y < r[1] + r[3]; y++) {
			for (int x = r[0]; x < r[0] + r[2]; x++) {
				int i = y * plain.width() + x;
				if (bare.argb()[i] != plain.argb()[i]) {
					trim++;
				} else if (styled.argb()[i] != plain.argb()[i]) {
					outside++;
				}
			}
		}
		notes.add(what + ": " + trim + " trim px, " + outside + " non-trim px changed");
		if (trim < 100) {
			failures.add(what + ": trim mask too small (" + trim + " px)");
		}
		if (outside != 0) {
			failures.add(what + ": " + outside + " non-trim px differ from the unstyled render");
		}
	}

	/** {@code bright} must have >= MIN_BRIGHTER brighter pixels than {@code dim}, more than it has darker ones, and a larger sum. */
	private void requireBrighter(String what, int[] r, PixelImage bright, PixelImage dim) {
		long brighter = 0;
		long darker = 0;
		long sumBright = 0;
		long sumDim = 0;
		for (int y = r[1]; y < r[1] + r[3]; y++) {
			for (int x = r[0]; x < r[0] + r[2]; x++) {
				int a = luma(bright.argb()[y * bright.width() + x]);
				int b = luma(dim.argb()[y * dim.width() + x]);
				sumBright += a;
				sumDim += b;
				if (a > b) {
					brighter++;
				} else if (a < b) {
					darker++;
				}
			}
		}
		notes.add(what + ": " + brighter + " px brighter, " + darker + " darker, luma sum " + sumBright + " vs " + sumDim);
		if (brighter < MIN_BRIGHTER || brighter <= darker || sumBright <= sumDim) {
			failures.add(what + ": must read back brighter (" + brighter + " px brighter, " + darker + " darker, sum "
				+ sumBright + " vs " + sumDim + ")");
		}
	}
}
