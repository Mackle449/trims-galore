package io.github.mackle449.trimsgalore.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import io.github.mackle449.trimsgalore.command.DevSceneCommand;
import io.github.mackle449.trimsgalore.platform.ClientServices;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.lwjgl.glfw.GLFW;

/**
 * Dev only, when system property {@code trimsgalore.sceneShots} names a folder: creates afresh (flat, seed 0, creative;
 * an old one is deleted) the world {@code a3b-scene}, shows each page of {@code /trimsgalore dev_scene worn} and saves
 * {@code <page>.png} and {@code <page>_bare.png} (the same wearers without our trim) there from fixed poses, with the
 * style clock pinned, then quits. The {@code styles} page is shot at a second clock time too ({@code styles_later}), and
 * the {@code drawn} page once more with drawn trims switched off ({@code drawn_hidden}), and the {@code extras} page with
 * the glint moving ({@code extras_glint}, the one shot that depends on the wall clock). The same on every loader and
 * version, so their shots compare pixel by pixel. The shots of the screens and blocks come back with their slices.
 */
public final class DevSceneCapture {
	private static final String WORLD = "a3b-scene";
	/** Ticks each pose settles before its shot. */
	private static final int SETTLE = 60;
	/** The pinned style clock, in ticks: every shot, and the second styles shot. */
	private static final double CLOCK = 10, LATER = 47;

	private record Step(int delay, Consumer<Minecraft> action) {
	}

	private final Path dir;
	private final List<Step> steps = new ArrayList<>();
	private boolean worldRequested;
	private BlockPos origin;
	private int step;
	private int wait;

	private DevSceneCapture(Path dir) {
		this.dir = dir;
		// Spawn chunks render first.
		steps.add(new Step(100, this::setUp));
		for (String page : DevSceneCommand.WORN_PAGES) {
			shots(page, page, CLOCK, false);
			shots(page, page, CLOCK, true);
		}
		shots("styles", "styles_later", LATER, false);
		steps.add(new Step(5, mc -> TrimResolver.setShowDrawnTrims(false)));
		shots("drawn", "drawn_hidden", CLOCK, false);
		steps.add(new Step(5, mc -> TrimResolver.setShowDrawnTrims(true)));
		// A frozen glint samples a dark corner of its texture: once more with it running, to see that it draws over the trim.
		steps.add(new Step(5, mc -> mc.options.glintSpeed().set(0.5)));
		shots("extras", "extras_glint", CLOCK, false);
	}

	private void shots(String page, String name, double clock, boolean bare) {
		int count = DevSceneCommand.wornCount(page);
		steps.add(new Step(5, mc -> {
			StyleRenderer.overrideClock(clock);
			pose(mc, 0.5, 0.5); // the scene is built where the command runs
			mc.player.connection.sendCommand("trimsgalore dev_scene worn " + page + (bare ? " bare" : ""));
			// The row's middle, far enough that all of it shows.
			pose(mc, count - 0.5, DevSceneCommand.STANDS_Z + count / 1.2 + 1.3);
		}));
		steps.add(new Step(SETTLE, mc -> {
			int shown = 0;
			for (Entity entity : mc.level.entitiesForRendering()) {
				shown += entity instanceof ArmorStand || entity instanceof Zombie ? 1 : 0;
			}
			if (shown != count) {
				fail(mc, name + ": " + shown + " wearers, not " + count);
				return;
			}
			shot(mc, name + (bare ? "_bare" : "") + ".png");
		}));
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
		neverGrabMouse(mc);
		parkCursor(mc);
		if (mc.screen instanceof PauseScreen) {
			TrimsGalore.LOGGER.warn("Scene capture: closing a pause screen (it stops the world, so no tick would pass)");
			mc.setScreen(null);
		}
		if (GLFW.glfwGetWindowAttrib(mc.getWindow().getWindow(), GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE) {
			return; // a minimized window draws nothing: wait until it is back
		}
		if (mc.player == null || mc.level == null) {
			// The first screen once loading ends: the title, or on a first launch the accessibility onboarding.
			if (!worldRequested && mc.screen != null && mc.getOverlay() == null) {
				worldRequested = true;
				openWorld(mc);
			}
			return;
		}
		// A zombie's arms sway with its age: held at zero, so every shot has the same pose.
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (entity instanceof Zombie) {
				entity.tickCount = 0;
			}
		}
		if (step == steps.size()) {
			TrimsGalore.LOGGER.info("Scene shots saved to {}", dir.toAbsolutePath());
			step++;
			mc.stop();
			return;
		}
		if (step > steps.size() || ++wait < steps.get(step).delay()) {
			return;
		}
		wait = 0;
		steps.get(step++).action().accept(mc);
	}

	/** An automated client must not lock the user's mouse: the active flag starts true and a background window misses losing it. */
	private static void neverGrabMouse(Minecraft mc) {
		mc.options.pauseOnLostFocus = false; // an inactive window must not stop at the pause menu
		mc.setWindowActive(false);
	}

	/** The real cursor may rest over the window: kept off it, so no shot gets a hover highlight or tooltip. */
	private static void parkCursor(Minecraft mc) {
		try {
			for (String name : new String[] {"xpos", "ypos"}) {
				var field = net.minecraft.client.MouseHandler.class.getDeclaredField(name);
				field.setAccessible(true);
				field.setDouble(mc.mouseHandler, -100);
			}
		} catch (ReflectiveOperationException e) {
			TrimsGalore.LOGGER.error("Scene capture: cannot park the cursor", e);
		}
	}

	/** Writes {@code FAILED.txt} and quits. */
	private void fail(Minecraft mc, String why) {
		TrimsGalore.LOGGER.error("Scene capture failed: {}", why);
		try {
			Files.createDirectories(dir);
			Files.writeString(dir.resolve("FAILED.txt"), why);
		} catch (IOException e) {
			TrimsGalore.LOGGER.error("Could not write FAILED.txt", e);
		}
		step = steps.size() + 1; // no more steps
		mc.stop();
	}

	private static void openWorld(Minecraft mc) {
		// Reopening last run's world seems to hang the client, so every run starts from a fresh one.
		if (mc.getLevelSource().levelExists(WORLD)) {
			try (var access = mc.getLevelSource().createAccess(WORLD)) {
				access.deleteLevel();
			} catch (IOException e) {
				throw new java.io.UncheckedIOException("Could not delete the old " + WORLD + " world", e);
			}
		}
		GameRules rules = new GameRules();
		for (var rule : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_WEATHER_CYCLE, GameRules.RULE_DOMOBSPAWNING)) {
			rules.getRule(rule).set(false, null);
		}
		// Flat and seeded, so every loader's scene has the same surroundings.
		mc.createWorldOpenFlows().createFreshLevel(WORLD,
			new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
			new WorldOptions(0L, false, false), registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
				.getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
	}

	/** Nothing on screen that moves by itself (the window size comes from the run's arguments). */
	private void setUp(Minecraft mc) {
		mc.options.fov().set(70);
		mc.options.fovEffectScale().set(0.0);
		mc.options.cloudStatus().set(CloudStatus.OFF);
		mc.options.particles().set(ParticleStatus.MINIMAL);
		mc.options.glintSpeed().set(0.0);
		mc.options.hideGui = true;
		// Not where the player happened to spawn: every run builds on the same blocks.
		origin = new BlockPos(0, mc.player.blockPosition().getY(), 0);
		for (String command : new String[] {"gamemode spectator", "time set 6000", "weather clear"}) {
			mc.player.connection.sendCommand(command);
		}
	}

	/** Moves the player to {@code (x, 0, z)} from the origin, looking north and a little down. */
	private void pose(Minecraft mc, double x, double z) {
		mc.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f 180 8",
			origin.getX() + x, (double) origin.getY(), origin.getZ() + z));
	}

	private void shot(Minecraft mc, String name) {
		mc.getToasts().clear();
		try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
			Files.createDirectories(dir);
			image.writeToFile(dir.resolve(name));
		} catch (IOException e) {
			TrimsGalore.LOGGER.error("Could not save scene shot {}", name, e);
		}
	}
}
