package io.github.mackle449.trimsgalore.gametest;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.config.TrimsGaloreClientConfig;
import io.github.mackle449.trimsgalore.client.render.PixelImage;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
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
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;

/**
 * The "reduce trim effects" client option and pause-screen animation. Worn Twinkling and Voided armor: normal = animated
 * (two times differ), reduced = static and the same as the unstyled trim. The advancements screen (a singleplayer pause
 * screen) with our tab: styled dust icons animate (two times differ), and stop when reduced. Screenshots go to
 * {@code reduce-effects-screenshots/}. Local only, like the other client GameTests.
 */
public class ReduceEffectsClientGameTest implements FabricClientGameTest {
	private static final TrimPalette RED = TrimPalette.of(
		0xFFFFA0A0, 0xFFFF7070, 0xFFF04848, 0xFFD83030, 0xFFC02020, 0xFFA01414, 0xFF800C0C, 0xFF600808);

	private static final long SAME_TOLERANCE_PX = 50;

	private final List<String> failures = new ArrayList<>();
	private final List<String> notes = new ArrayList<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			run(context, world);
		} finally {
			context.runOnClient(mc -> TrimsGaloreClientConfig.setReduceEffects(false));
		}
		String report = String.join("; ", notes);
		System.out.println("[ReduceEffects] " + report);
		if (!failures.isEmpty()) {
			throw new AssertionError("Reduce effects FAILED: " + failures.size() + " problem(s). " + report + "\n  " + String.join("\n  ", failures));
		}
	}

	private void run(ClientGameTestContext context, TestSingleplayerContext world) {
		Path dir = FabricLoader.getInstance().getGameDir().resolve("reduce-effects-screenshots");
		Holder<TrimPattern> sentry = world.getServer().computeOnServer(s ->
			s.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SENTRY));
		Optional<Holder<TrimStyle>> twinkling = Optional.of(style(world, "twinkling"));
		Optional<Holder<TrimStyle>> voided = Optional.of(style(world, "voided"));
		PaletteSource red = new PaletteSource.Colors(RED);
		Function<Optional<Holder<TrimStyle>>, Function<ItemStack, ItemStack>> trim = st -> stack -> {
			stack.set(TrimsGaloreComponents.TRIM, new TrimsGaloreTrim(sentry, red, st));
			return stack;
		};

		world.getServer().runCommand("time set noon");
		world.getServer().runCommand("weather clear");
		world.getServer().runCommand("gamemode spectator @p");
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			double x = Math.floor(player.getX()) + 0.5;
			double y = Math.floor(player.getY());
			double z = Math.floor(player.getZ()) + 0.5;
			player.teleportTo(player.level(), x, y, z, Set.of(), 0f, 8f, false);
			ArmorStand stand = new ArmorStand(player.level(), x, y, z + 3.0);
			stand.setNoGravity(true);
			stand.setYRot(180f);
			player.level().addFreshEntity(stand);
		});
		hud(context, false);

		// ---- worn, normal: animated ----
		PixelImage plain = wornShot(context, world, dir, "worn_red_unstyled", trim.apply(Optional.empty()));
		PixelImage twinkleA = wornShot(context, world, dir, "worn_twinkling_normal_t0", trim.apply(twinkling));
		context.waitTicks(23);
		PixelImage twinkleB = wornShot(context, world, dir, "worn_twinkling_normal_t1", trim.apply(twinkling));
		PixelImage voidA = wornShot(context, world, dir, "worn_voided_normal_t0", trim.apply(voided));
		requireDiffers("normal twinkling t0 vs t1", twinkleA, twinkleB);
		requireDiffers("normal voided vs unstyled", voidA, plain);

		// ---- worn, reduced: static, drawn as the plain colored trim ----
		context.runOnClient(mc -> TrimsGaloreClientConfig.setReduceEffects(true));
		// The unstyled reference is retaken now: daylight drifts over ~100 ticks and shifts every pixel slightly.
		PixelImage rPlain = wornShot(context, world, dir, "worn_red_unstyled_reduced", trim.apply(Optional.empty()));
		PixelImage rTwinkleA = wornShot(context, world, dir, "worn_twinkling_reduced_t0", trim.apply(twinkling));
		context.waitTicks(23);
		PixelImage rTwinkleB = wornShot(context, world, dir, "worn_twinkling_reduced_t1", trim.apply(twinkling));
		PixelImage rVoid = wornShot(context, world, dir, "worn_voided_reduced", trim.apply(voided));
		requireSame("reduced twinkling t0 vs t1", rTwinkleA, rTwinkleB);
		requireSame("reduced twinkling vs unstyled", rTwinkleA, rPlain);
		requireSame("reduced voided vs unstyled", rVoid, rPlain);
		context.runOnClient(mc -> TrimsGaloreClientConfig.setReduceEffects(false));

		// ---- advancements screen (pauses singleplayer): styled dust icons animate ----
		world.getServer().runCommand("advancement grant @p everything");
		// The written template icon glints (vanilla, real time); a still glint keeps the shots comparable.
		double glintSpeed = context.computeOnClient(mc -> mc.options.glintSpeed().get());
		context.runOnClient(mc -> mc.options.glintSpeed().set(0.0));
		context.waitTicks(10);
		context.setScreen(() -> new AdvancementsScreen(Minecraft.getInstance().player.connection.getAdvancements()));
		context.runOnClient(mc -> {
			AdvancementHolder root = mc.player.connection.getAdvancements().get(TrimsGalore.id("root"));
			if (root == null) {
				failures.add("client has no trimsgalore:root advancement");
			} else {
				mc.player.connection.getAdvancements().setSelectedTab(root, true);
			}
		});
		context.waitTicks(5);
		notes.add("advancements screen paused the game: " + context.computeOnClient(Minecraft::isPaused));
		PixelImage advA = screenShot(context, dir, "advancements_normal_t0");
		context.waitTicks(23);
		PixelImage advB = screenShot(context, dir, "advancements_normal_t1");
		requireDiffers("advancements normal t0 vs t1", advA, advB);
		context.runOnClient(mc -> TrimsGaloreClientConfig.setReduceEffects(true));
		PixelImage rAdvA = screenShot(context, dir, "advancements_reduced_t0");
		context.waitTicks(23);
		PixelImage rAdvB = screenShot(context, dir, "advancements_reduced_t1");
		requireSame("advancements reduced t0 vs t1", rAdvA, rAdvB);
		context.runOnClient(mc -> TrimsGaloreClientConfig.setReduceEffects(false));
		context.setScreen(() -> null);
		context.runOnClient(mc -> mc.options.glintSpeed().set(glintSpeed));
	}

	private static Holder<TrimStyle> style(TestSingleplayerContext world, String id) {
		return world.getServer().computeOnServer(s ->
			s.registryAccess().lookupOrThrow(TrimStyle.KEY).getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id(id))));
	}

	private static void hud(ClientGameTestContext context, boolean shown) {
		context.runOnClient(mc -> {
			if (mc.gui.hud.isHidden() == shown) {
				mc.gui.hud.toggle();
			}
		});
	}

	private PixelImage wornShot(ClientGameTestContext context, TestSingleplayerContext world, Path dir, String name,
		Function<ItemStack, ItemStack> trim) {
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			ArmorStand stand = player.level().getEntitiesOfClass(ArmorStand.class, player.getBoundingBox().inflate(12)).get(0);
			stand.setItemSlot(EquipmentSlot.HEAD, trim.apply(new ItemStack(Items.IRON_HELMET)));
			stand.setItemSlot(EquipmentSlot.CHEST, trim.apply(new ItemStack(Items.IRON_CHESTPLATE)));
			stand.setItemSlot(EquipmentSlot.LEGS, trim.apply(new ItemStack(Items.IRON_LEGGINGS)));
			stand.setItemSlot(EquipmentSlot.FEET, trim.apply(new ItemStack(Items.IRON_BOOTS)));
		});
		context.waitTicks(10);
		world.getConnection().waitForChunksRender();
		return shot(context, dir, name);
	}

	/** A screen shot with no toasts (the grant queues many; they would differ between shots). */
	private static PixelImage screenShot(ClientGameTestContext context, Path dir, String name) {
		context.runOnClient(mc -> mc.gui.toastManager().clear());
		context.waitTicks(1);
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

	private long mismatches(PixelImage a, PixelImage b) {
		return PixelImage.compareRegion(a, 0, 0, b, 0, 0, a.width(), a.height()).mismatches();
	}

	private void requireDiffers(String what, PixelImage a, PixelImage b) {
		long n = mismatches(a, b);
		notes.add(what + ": " + n + " px differ");
		if (n == 0) {
			failures.add(what + ": must differ");
		}
	}

	/** Identical up to {@link #SAME_TOLERANCE_PX} (stray non-trim noise; an animated trim changes far more). */
	private void requireSame(String what, PixelImage a, PixelImage b) {
		long n = mismatches(a, b);
		notes.add(what + ": " + n + " px differ");
		if (n > SAME_TOLERANCE_PX) {
			failures.add(what + ": must be identical");
		}
	}
}
