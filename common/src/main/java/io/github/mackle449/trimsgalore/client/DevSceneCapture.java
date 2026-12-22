package io.github.mackle449.trimsgalore.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.command.DevSceneCommand;
import io.github.mackle449.trimsgalore.platform.ClientServices;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Dev only, when system property {@code trimsgalore.sceneShots} names a folder: opens (or creates: flat, seed 0, creative)
 * the world {@code a3b-scene}, runs {@code /trimsgalore dev_scene}, saves {@code world.png}, {@code dusts.png},
 * {@code station.png} and {@code tuner.png} there from fixed poses, then quits. The same on every loader, so their shots
 * compare side by side.
 */
public final class DevSceneCapture {
	private static final String WORLD = "a3b-scene";
	/** Ticks each pose settles before its shot. */
	private static final int SETTLE = 60;

	private record Step(int delay, Consumer<Minecraft> action) {
	}

	private final Path dir;
	private final List<Step> steps;
	private final AtomicInteger writing = new AtomicInteger();
	private boolean worldRequested;
	private BlockPos origin;
	private int step;
	private int wait;

	private DevSceneCapture(Path dir) {
		this.dir = dir;
		this.steps = List.of(
			// Spawn chunks render first.
			new Step(100, this::buildScene),
			new Step(20, mc -> pose(mc, "spectator", 8.5, 0, DevSceneCommand.STANDS_Z + 10.5, 180, 5)),
			new Step(SETTLE, mc -> shot(mc, "world.png")),
			new Step(5, mc -> pose(mc, "spectator", DevSceneCommand.FRAMES_X + 4, 2, DevSceneCommand.FRAMES_Z + 0.5, 180, 90)),
			new Step(SETTLE, mc -> shot(mc, "dusts.png")),
			new Step(5, mc -> pose(mc, "creative", DevSceneCommand.STATION.getX() + 0.5, 0, DevSceneCommand.STATION.getZ() + 2.5, 180, 30)),
			new Step(20, mc -> use(mc, DevSceneCommand.STATION)),
			new Step(SETTLE, mc -> shot(mc, "station.png")),
			new Step(5, mc -> mc.player.closeContainer()),
			new Step(5, mc -> pose(mc, "creative", DevSceneCommand.TUNER.getX() + 0.5, 0, DevSceneCommand.TUNER.getZ() + 2.5, 180, 30)),
			new Step(20, mc -> use(mc, DevSceneCommand.TUNER)),
			new Step(SETTLE, mc -> shot(mc, "tuner.png")));
	}

	/** Registers the capture when {@code trimsgalore.sceneShots} is set. */
	public static void registerIfRequested() {
		String value = System.getProperty("trimsgalore.sceneShots");
		if (value != null && !value.isBlank()) {
			DevSceneCapture capture = new DevSceneCapture(Path.of(value));
			ClientServices.EVENTS.onClientTickEnd(capture::tick);
		}
	}

	private void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null) {
			// The first screen once loading ends: the title, or on a first launch the accessibility onboarding.
			if (!worldRequested && mc.gui.screen() != null && mc.gui.overlay() == null) {
				worldRequested = true;
				openWorld(mc);
			}
			return;
		}
		if (step == steps.size()) {
			if (writing.get() == 0) {
				TrimsGalore.LOGGER.info("Scene shots saved to {}", dir.toAbsolutePath());
				step++;
				mc.stop();
			}
			return;
		}
		if (step > steps.size() || ++wait < steps.get(step).delay()) {
			return;
		}
		wait = 0;
		steps.get(step++).action().accept(mc);
	}

	private static void openWorld(Minecraft mc) {
		if (mc.getLevelSource().levelExists(WORLD)) {
			mc.createWorldOpenFlows().openWorld(WORLD, () -> mc.gui.setScreen(new TitleScreen()));
			return;
		}
		// Flat and seeded, so every loader's scene has the same surroundings.
		mc.createWorldOpenFlows().createFreshLevel(WORLD,
			new LevelSettings(WORLD, GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT),
			new WorldOptions(0L, false, false), WorldPresets::createTestWorldDimensions, new TitleScreen());
	}

	private void buildScene(Minecraft mc) {
		mc.options.fov().set(70);
		mc.options.guiScale().set(2);
		mc.resizeGui();
		if (!mc.gui.hud.isHidden()) {
			mc.gui.hud.toggle();
		}
		origin = mc.player.blockPosition();
		mc.player.connection.sendCommand("trimsgalore dev_scene");
	}

	/** Moves the player to {@code (x, y, z)} from the origin, looking along {@code yaw}/{@code pitch}. */
	private void pose(Minecraft mc, String gameMode, double x, double y, double z, float yaw, float pitch) {
		mc.player.connection.sendCommand("gamemode " + gameMode);
		mc.player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f",
			origin.getX() + x, origin.getY() + y, origin.getZ() + z, yaw, pitch));
	}

	/** Uses the block at {@code offset} from the origin with an empty hand (opens its screen). */
	private void use(Minecraft mc, BlockPos offset) {
		BlockPos pos = origin.offset(offset);
		mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
	}

	private void shot(Minecraft mc, String name) {
		mc.gui.toastManager().clear();
		writing.incrementAndGet();
		Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> {
			try (NativeImage owned = image) {
				Files.createDirectories(dir);
				owned.writeToFile(dir.resolve(name));
			} catch (IOException e) {
				TrimsGalore.LOGGER.error("Could not save scene shot {}", name, e);
			} finally {
				writing.decrementAndGet();
			}
		});
	}
}
