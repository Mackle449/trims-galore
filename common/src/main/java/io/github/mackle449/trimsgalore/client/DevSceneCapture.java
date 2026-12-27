package io.github.mackle449.trimsgalore.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.config.ConfigScreen;
import io.github.mackle449.trimsgalore.client.render.IrisCompat;
import io.github.mackle449.trimsgalore.command.DevSceneCommand;
import io.github.mackle449.trimsgalore.platform.ClientServices;
import io.github.mackle449.trimsgalore.platform.Services;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * Dev only, when system property {@code trimsgalore.sceneShots} names a folder: creates afresh (flat, seed 0, creative; an old one is deleted)
 * the world {@code a3b-scene}, runs {@code /trimsgalore dev_scene}, saves {@code world.png}, {@code dusts.png},
 * {@code station.png}, {@code tuner.png} and, after any night shots, {@code config.png} (the config screen) and {@code mortar.png}
 * there from fixed poses, then quits. The same on every loader, so their shots
 * compare side by side.
 *
 * <p>When {@code trimsgalore.shaderpack} also names a zip (dev {@code -Pshaders}), the run first installs it into
 * {@code shaderpacks/} and turns it on through Iris's API (by reflection; the check that it loaded writes
 * {@code FAILED.txt} and quits if not), the scene adds {@code dev_scene shaders}' stands, and the four shots are
 * followed by {@code night_world.png}, {@code night_extra.png} and {@code night_voided_close.png} at midnight.
 */
public final class DevSceneCapture {
	private static final String WORLD = "a3b-scene";
	/** Ticks each pose settles before its shot. */
	private static final int SETTLE = 60;

	private record Step(int delay, Consumer<Minecraft> action) {
	}

	/** Extra shots after the scene's, by file name: each action opens a screen. Filled by optional integrations (JEI). */
	public static final Map<String, Consumer<Minecraft>> EXTRA_SHOTS = new LinkedHashMap<>();

	private final Path dir;
	private final boolean shaders;
	private final List<Step> steps = new ArrayList<>();
	private String failure;
	private final AtomicInteger writing = new AtomicInteger();
	private boolean worldRequested;
	private BlockPos origin;
	private int step;
	private int wait;

	private DevSceneCapture(Path dir, Path pack) {
		this.dir = dir;
		this.shaders = pack != null;
		if (shaders) {
			steps.add(new Step(20, mc -> installPack(mc, pack)));
			steps.add(new Step(200, this::checkPack));
		}
		// Spawn chunks render first.
		steps.add(new Step(100, this::buildScene));
		steps.addAll(List.of(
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
			new Step(SETTLE, mc -> shot(mc, "tuner.png"))));
		if (shaders) {
			steps.addAll(List.of(
				// 40 ticks (assumed) for the pack's temporal filters after the time jump.
				new Step(5, mc -> {
					pose(mc, "spectator", 8.5, 0, DevSceneCommand.STANDS_Z + 10.5, 180, 5);
					mc.player.connection.sendCommand("time set 18000");
				}),
				new Step(40, mc -> { }),
				new Step(SETTLE, mc -> shot(mc, "night_world.png")),
				new Step(5, mc -> pose(mc, "spectator", 20.5, 0, DevSceneCommand.STANDS_Z + 8.5, 180, 5)),
				new Step(SETTLE, mc -> shot(mc, "night_extra.png")),
				new Step(5, mc -> pose(mc, "spectator", 16.5, 0, DevSceneCommand.STANDS_Z + 2.5, 180, 10)),
				new Step(SETTLE, mc -> shot(mc, "night_voided_close.png"))));
		}
		steps.addAll(List.of(
			new Step(5, mc -> mc.player.closeContainer()),
			new Step(5, mc -> mc.gui.setScreen(new ConfigScreen(new TitleScreen()))),
			new Step(SETTLE, mc -> shot(mc, "config.png"))));
		// The filled mortar, HUD on: what a tooltip mod (dev -Pjade / -Pwthit) shows for it.
		steps.addAll(List.of(
			new Step(5, mc -> {
				mc.player.closeContainer(); // the tuner screen is still open without night shots
				mc.gui.hud.toggle();
				pose(mc, "creative", DevSceneCommand.MORTAR.getX() + 0.5, 0, DevSceneCommand.MORTAR.getZ() + 2.0, 180, 43);
				fillMortar(mc);
			}),
			new Step(SETTLE, mc -> shot(mc, "mortar.png"))));
	}

	/**
	 * REI's shots of the mortar tab: {@code open} shows its first page, scrolling turns pages (past the last
	 * one it wraps). Each page is shot twice, 3 seconds apart, so the alternation shows.
	 */
	// shortcut: REI drops a single scroll right after opening, so p2 repeats p1; click REI's arrows if p2 is ever needed.
	public static void mortarPages(String viewer, Consumer<Minecraft> open) {
		for (int page = 0; page < 11; page++) {
			int turns = page;
			EXTRA_SHOTS.put(viewer + "_mortar_p" + (page + 1) + ".png", mc -> {
				open.accept(mc);
				for (int i = 0; i < turns; i++) {
					mc.gui.screen().mouseScrolled(mc.getWindow().getGuiScaledWidth() / 2.0, mc.getWindow().getGuiScaledHeight() / 2.0, 0, -1);
				}
			});
			EXTRA_SHOTS.put(viewer + "_mortar_p" + (page + 1) + "_later.png", mc -> { });
		}
	}

	/** The {@code trimsgalore.sceneShots} folder, null outside a development environment: a release jar ignores the property. */
	public static String requestedDir() {
		return requestedDir(Services.PLATFORM.isDevelopmentEnvironment(), System.getProperty("trimsgalore.sceneShots"));
	}

	static String requestedDir(boolean development, String property) {
		return development ? property : null;
	}

	/** Registers the capture when {@link #requestedDir} names a folder. */
	public static void registerIfRequested() {
		String value = requestedDir();
		if (value != null && !value.isBlank()) {
			String pack = System.getProperty("trimsgalore.shaderpack");
			DevSceneCapture capture = new DevSceneCapture(Path.of(value), pack == null || pack.isBlank() ? null : Path.of(pack));
			ClientServices.EVENTS.onClientTickEnd(capture::tick);
		}
	}

	private void tick(Minecraft mc) {
		neverGrabMouse(mc);
		if (mc.player == null || mc.level == null) {
			// The first screen once loading ends: the title, or on a first launch the accessibility onboarding.
			if (!worldRequested && mc.gui.screen() != null && mc.gui.overlay() == null) {
				worldRequested = true;
				openWorld(mc);
			}
			return;
		}
		if (step == steps.size() && !EXTRA_SHOTS.isEmpty()) {
			EXTRA_SHOTS.forEach((name, open) -> {
				steps.add(new Step(5, open));
				steps.add(new Step(SETTLE, client -> shot(client, name)));
			});
			EXTRA_SHOTS.clear();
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

	/** An automated client must not lock the user's mouse: the focus flag starts true and NeoForge's early window misses losing it. */
	private static void neverGrabMouse(Minecraft mc) {
		mc.options.pauseOnLostFocus = false; // never focused, so it must not stop at the pause menu
		try {
			var field = com.mojang.blaze3d.platform.Window.class.getDeclaredField("focused");
			field.setAccessible(true);
			field.setBoolean(mc.getWindow(), false);
		} catch (ReflectiveOperationException e) {
			TrimsGalore.LOGGER.error("Scene capture: cannot mark the window unfocused", e);
		}
	}

	/** Copies the pack into {@code shaderpacks/} and enables it, as {@code ShaderGlowClientGameTest.installPack/setShaders}. */
	private void installPack(Minecraft mc, Path source) {
		try {
			Path target = mc.gameDirectory.toPath().resolve("shaderpacks").resolve(source.getFileName());
			Files.createDirectories(target.getParent());
			Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
			Object config = Class.forName("net.irisshaders.iris.Iris").getMethod("getIrisConfig").invoke(null);
			config.getClass().getMethod("setShaderPackName", String.class).invoke(config, target.getFileName().toString());
			Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			Object apiConfig = api.getMethod("getConfig").invoke(api.getMethod("getInstance").invoke(null));
			Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig")
				.getMethod("setShadersEnabledAndApply", boolean.class).invoke(apiConfig, true);
		} catch (IOException | ReflectiveOperationException | RuntimeException e) {
			failure = "Could not install the shader pack " + source + ": " + e;
			TrimsGalore.LOGGER.error(failure, e);
		}
	}

	/** Quits with {@code FAILED.txt} unless Iris is drawing with a pack. */
	private void checkPack(Minecraft mc) {
		if (failure == null && IrisCompat.state() != IrisCompat.State.PACK) {
			failure = "Iris state is " + IrisCompat.state() + ", not PACK, 200 ticks after enabling the pack";
		}
		if (failure != null) {
			TrimsGalore.LOGGER.error("Scene capture failed: {}", failure);
			try {
				Files.createDirectories(dir);
				Files.writeString(dir.resolve("FAILED.txt"), failure);
			} catch (IOException e) {
				TrimsGalore.LOGGER.error("Could not write FAILED.txt", e);
			}
			step = steps.size() + 1;
			mc.stop();
		}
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
		mc.player.connection.sendCommand(shaders ? "trimsgalore dev_scene shaders" : "trimsgalore dev_scene");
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

	/** Puts 8 items into the scene's mortar, 5 grind clicks in. */
	private void fillMortar(Minecraft mc) {
		BlockPos pos = origin.offset(DevSceneCommand.MORTAR);
		String[] ids = {"redstone", "gold_ingot", "emerald", "lapis_lazuli", "amethyst_shard", "diamond", "glow_ink_sac", "iron_ingot"};
		StringBuilder items = new StringBuilder();
		for (int i = 0; i < ids.length; i++) {
			items.append(i == 0 ? "" : ",").append("{Slot:").append(i).append("b,id:\"minecraft:").append(ids[i]).append("\",count:1}");
		}
		mc.player.connection.sendCommand("data merge block " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " {Items:[" + items + "],progress:5}");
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
