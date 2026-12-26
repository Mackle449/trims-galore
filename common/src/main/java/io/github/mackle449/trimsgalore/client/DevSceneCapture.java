package io.github.mackle449.trimsgalore.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.config.ConfigScreen;
import io.github.mackle449.trimsgalore.client.journal.JournalScreen;
import io.github.mackle449.trimsgalore.client.render.IrisCompat;
import io.github.mackle449.trimsgalore.client.station.TrimmingStationScreen;
import io.github.mackle449.trimsgalore.client.tuner.DustTunerScreen;
import io.github.mackle449.trimsgalore.command.DevSceneCommand;
import io.github.mackle449.trimsgalore.item.TrimmingJournalItem;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.station.TrimmingStationMenu;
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
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Dev only, when system property {@code trimsgalore.sceneShots} names a folder: creates afresh (flat, seed 0, creative; an old one is deleted)
 * the world {@code a3b-scene}, runs {@code /trimsgalore dev_scene}, saves {@code world.png}, {@code dusts.png}, the
 * station's ({@code station.png}, {@code station_load.png}, {@code station_drawn.png}, {@code station_3d.png}), the
 * journal's ({@code journal_*.png}), {@code grindstone.png}, the tuner's ({@code tuner.png}, {@code tuner_dust.png}, {@code tuner_load.png},
 * {@code tuner_advanced.png}, {@code tuner_3d.png}), {@code config.png} and {@code mortar.png} there from fixed poses,
 * then quits. The same on every loader and version, so their shots compare side by side.
 *
 * <p>When {@code trimsgalore.shaderpack} also names a zip (dev {@code -Pshaders}), the run first installs it into
 * {@code shaderpacks/} and turns it on through Iris's API (by reflection; the check that it loaded writes
 * {@code FAILED.txt} and quits if not), the scene adds {@code dev_scene shaders}' stands, and the tuner shots are
 * followed by {@code night_world.png}, {@code night_extra.png} and {@code night_voided_close.png} at midnight.
 */
public final class DevSceneCapture {
	private static final String WORLD = "a3b-scene";
	private static final String MIXED_DUST = "trimsgalore:trimming_dust[trimsgalore:dust=["
		+ "{material:\"minecraft:gold\",weight:420},{material:\"minecraft:diamond\",weight:420}]]";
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
			new Step(SETTLE, mc -> shot(mc, "station.png"))));
		stationSteps();
		journalSteps();
		grindstoneSteps();
		steps.addAll(List.of(
			new Step(5, mc -> pose(mc, "creative", DevSceneCommand.TUNER.getX() + 0.5, 0, DevSceneCommand.TUNER.getZ() + 2.5, 180, 30)),
			new Step(20, mc -> use(mc, DevSceneCommand.TUNER)),
			new Step(SETTLE, mc -> shot(mc, "tuner.png")),
			// The tuner with a mixed dust loaded, its Load picker, the Pulsing advanced page and the 3D view beside it.
			new Step(5, mc -> mc.player.connection.sendCommand("item replace entity @s hotbar.0 with " + MIXED_DUST)),
			new Step(20, this::loadDust),
			new Step(SETTLE, mc -> shot(mc, "tuner_dust.png")),
			new Step(5, mc -> tuner(mc).testSetLoadOpen(true)),
			new Step(SETTLE, mc -> shot(mc, "tuner_load.png")),
			new Step(5, mc -> {
				tuner(mc).testSetLoadOpen(false);
				tuner(mc).testSelectStyle("pulsing");
				tuner(mc).testOpenAdvanced();
			}),
			new Step(SETTLE, mc -> shot(mc, "tuner_advanced.png")),
			new Step(5, DevSceneCapture::toggle3d),
			new Step(SETTLE, mc -> shot(mc, "tuner_3d.png"))));
		if (shaders) {
			steps.addAll(List.of(
				new Step(5, mc -> mc.player.closeContainer()),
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
			new Step(5, mc -> mc.setScreen(new ConfigScreen(new TitleScreen()))),
			new Step(SETTLE, mc -> shot(mc, "config.png"))));
		// The filled mortar, HUD on: what a tooltip mod (dev -Pjade / -Pwthit) shows for it.
		steps.addAll(List.of(
			new Step(5, mc -> {
				mc.player.closeContainer(); // closes the config screen
				mc.options.hideGui = false;
				pose(mc, "creative", DevSceneCommand.MORTAR.getX() + 0.5, 0, DevSceneCommand.MORTAR.getZ() + 2.0, 180, 43);
				fillMortar(mc);
			}),
			new Step(SETTLE, mc -> shot(mc, "mortar.png"))));
	}

	/** A blank template in, a pattern from the Load popup, strokes on the net, the 3D view, then Write (to the offhand). */
	private void stationSteps() {
		steps.addAll(List.of(
			new Step(5, mc -> command(mc, "item replace entity @s hotbar.1 with trimsgalore:blank_trim_template")),
			new Step(20, mc -> quickMove(mc, TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get())),
			new Step(10, mc -> click(mc, netLeft(mc) + 216 + 40, netTop(mc) + 21 + 6, InputConstants.MOUSE_BUTTON_LEFT)), // Load design
			new Step(SETTLE, mc -> shot(mc, "station_load.png")),
			new Step(5, mc -> click(mc, netLeft(mc) + 8 + 4 + 18 + 10, netTop(mc) + 36 + 32 + 8, InputConstants.MOUSE_BUTTON_LEFT)), // the first design
			new Step(5, mc -> click(mc, netLeft(mc) + 8 + 46 + 22, netTop(mc) + 20 + 7, InputConstants.MOUSE_BUTTON_LEFT)), // the chest tab
			new Step(5, DevSceneCapture::draw),
			new Step(SETTLE, mc -> shot(mc, "station_drawn.png")),
			new Step(5, mc -> {
				click(mc, netLeft(mc) + ViewerLayout.toggleX(304) + 10, netTop(mc) + ViewerLayout.TOGGLE_Y + 6, InputConstants.MOUSE_BUTTON_LEFT);
				double[] cell = station(mc).netCellCenter(1, 23, 24);
				mouse(mc, cell[0], cell[1]); // the outline on the model
			}),
			new Step(SETTLE, mc -> shot(mc, "station_3d.png")),
			new Step(5, mc -> {
				mouse(mc, 0, 0);
				click(mc, netLeft(mc) + ViewerLayout.toggleX(304) + 10, netTop(mc) + ViewerLayout.TOGGLE_Y + 6, InputConstants.MOUSE_BUTTON_LEFT);
			}),
			new Step(5, mc -> click(mc, netLeft(mc) + 216 + 40, netTop(mc) + 118 + 7, InputConstants.MOUSE_BUTTON_LEFT)), // Write
			new Step(20, mc -> mc.gameMode.handleInventoryMouseClick(station(mc).getMenu().containerId,
				TrimmingStationMenu.OUTPUT_SLOT, 40, ClickType.SWAP, mc.player)),
			new Step(10, mc -> mc.player.closeContainer())));
	}

	/** A pencil stroke, an erased one and a pinned one on the chest's front, through the screen's mouse handlers. */
	private static void draw(Minecraft mc) {
		TrimmingStationScreen screen = station(mc);
		stroke(screen, InputConstants.MOUSE_BUTTON_LEFT, screen.netCellCenter(1, 20, 20), screen.netCellCenter(1, 27, 27));
		stroke(screen, InputConstants.MOUSE_BUTTON_RIGHT, screen.netCellCenter(1, 20, 27), screen.netCellCenter(1, 27, 20));
		double[] swatch = screen.swatchCenter(7);
		click(mc, swatch[0], swatch[1], InputConstants.MOUSE_BUTTON_LEFT);
		stroke(screen, InputConstants.MOUSE_BUTTON_LEFT, screen.netCellCenter(1, 20, 30), screen.netCellCenter(1, 27, 30));
	}

	/** The written design and two dusts saved through the journal's own button, then its pages. */
	private void journalSteps() {
		String dust = "item replace entity @s weapon.offhand with trimsgalore:trimming_dust[trimsgalore:dust=[{material:\"minecraft:";
		steps.addAll(List.of(
			new Step(5, mc -> TrimmingJournalItem.clientOpener.run()),
			new Step(20, mc -> journal(mc).pressSave()), // the written template
			new Step(10, mc -> command(mc, dust + "gold\",weight:420},{material:\"minecraft:diamond\",weight:420}]]")),
			new Step(10, mc -> journal(mc).pressSave()),
			new Step(10, mc -> command(mc, dust + "amethyst\",weight:840}],trimsgalore:style=\"trimsgalore:pulsing\"]")),
			new Step(10, mc -> journal(mc).pressSave()),
			new Step(20, mc -> journal(mc).goHome()),
			new Step(SETTLE, mc -> shot(mc, "journal_contents.png")),
			new Step(5, mc -> journal(mc).goEntry("dust", "mortar")),
			new Step(SETTLE, mc -> shot(mc, "journal_recipe.png")),
			new Step(5, mc -> journal(mc).goEntry("shards", "grind")),
			new Step(SETTLE, mc -> shot(mc, "journal_grind.png")),
			new Step(5, mc -> journal(mc).goDusts()),
			new Step(SETTLE, mc -> shot(mc, "journal_dusts.png")),
			new Step(5, mc -> journal(mc).openEntry(1)),
			new Step(10, mc -> {
				double[] copy = journal(mc).screenPos(200, 134); // Copy code
				click(mc, copy[0], copy[1], InputConstants.MOUSE_BUTTON_LEFT);
			}),
			new Step(10, mc -> shot(mc, "journal_entry.png")),
			new Step(5, mc -> journal(mc).goDesigns()),
			new Step(SETTLE, mc -> shot(mc, "journal_designs.png")),
			// GUI scale 1 gives the book its scale 2.
			new Step(5, mc -> {
				guiScale(mc, 1);
				journal(mc).goHome();
			}),
			new Step(SETTLE, mc -> shot(mc, "journal_large.png")),
			new Step(5, mc -> {
				guiScale(mc, 2);
				mc.setScreen(null);
			})));
	}

	/** A trimmed chestplate in a grindstone, for the hint. */
	private void grindstoneSteps() {
		BlockPos at = DevSceneCommand.STATION.offset(4, 0, 0);
		steps.addAll(List.of(
			new Step(5, mc -> {
				BlockPos pos = origin.offset(at);
				command(mc, "setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " minecraft:grindstone[face=floor]");
				command(mc, "item replace entity @s hotbar.2 with minecraft:iron_chestplate[minecraft:trim="
					+ "{pattern:\"minecraft:coast\",material:\"minecraft:gold\"}]");
				pose(mc, "creative", at.getX() + 0.5, 0, at.getZ() + 2.5, 180, 30);
			}),
			new Step(20, mc -> use(mc, at)),
			new Step(20, mc -> quickMove(mc, Items.IRON_CHESTPLATE)),
			new Step(SETTLE, mc -> shot(mc, "grindstone.png")),
			new Step(5, mc -> mc.player.closeContainer())));
	}

	private static TrimmingStationScreen station(Minecraft mc) {
		return (TrimmingStationScreen) mc.screen;
	}

	private static JournalScreen journal(Minecraft mc) {
		return (JournalScreen) mc.screen;
	}

	/** The station GUI's corner, which moves when its 3D panel opens. */
	private static int netLeft(Minecraft mc) {
		return station(mc).netRect()[0] - 8;
	}

	private static int netTop(Minecraft mc) {
		return station(mc).netRect()[1] - 38;
	}

	private static void command(Minecraft mc, String command) {
		mc.player.connection.sendCommand(command);
	}

	private static void click(Minecraft mc, double x, double y, int button) {
		mc.screen.mouseClicked(x, y, button);
		mc.screen.mouseReleased(x, y, button);
	}

	private static void stroke(TrimmingStationScreen screen, int button, double[] from, double[] to) {
		screen.mouseClicked(from[0], from[1], button);
		screen.mouseDragged(to[0], to[1], button, to[0] - from[0], to[1] - from[1]);
		screen.mouseReleased(to[0], to[1], button);
	}

	/** Shift-clicks the first {@code item} of the open menu (from the inventory into the station or grindstone). */
	private static void quickMove(Minecraft mc, Item item) {
		var menu = mc.player.containerMenu;
		for (Slot slot : menu.slots) {
			if (slot.getItem().is(item)) {
				mc.gameMode.handleInventoryMouseClick(menu.containerId, slot.index, 0, ClickType.QUICK_MOVE, mc.player);
				return;
			}
		}
		TrimsGalore.LOGGER.error("Scene capture: no {} to move", item);
	}

	/** Where the shots want the mouse (GUI coordinates); re-applied every tick, as the real cursor moves it. */
	private static double hoverX, hoverY;

	private static void mouse(Minecraft mc, double x, double y) {
		hoverX = x;
		hoverY = y;
		pinMouse(mc);
	}

	/** Where the screens see the mouse; the OS cursor is left alone. */
	private static void pinMouse(Minecraft mc) {
		var window = mc.getWindow();
		try {
			for (var e : Map.of("xpos", hoverX * window.getScreenWidth() / window.getGuiScaledWidth(),
				"ypos", hoverY * window.getScreenHeight() / window.getGuiScaledHeight()).entrySet()) {
				var field = net.minecraft.client.MouseHandler.class.getDeclaredField(e.getKey());
				field.setAccessible(true);
				field.setDouble(mc.mouseHandler, e.getValue());
			}
		} catch (ReflectiveOperationException e) {
			TrimsGalore.LOGGER.error("Scene capture: cannot place the mouse", e);
		}
	}

	private static void guiScale(Minecraft mc, int scale) {
		mc.options.guiScale().set(scale);
		mc.resizeDisplay();
	}

	/** A full mortar, part ground, so the shot shows eight items in the bowl (sunk) and the pestle. */
	private void fillMortar(Minecraft mc) {
		BlockPos pos = origin.offset(DevSceneCommand.MORTAR);
		String[] ids = {"redstone", "gold_ingot", "emerald", "lapis_lazuli", "amethyst_shard", "diamond", "glow_ink_sac", "iron_ingot"};
		StringBuilder items = new StringBuilder();
		for (int i = 0; i < ids.length; i++) {
			items.append(i == 0 ? "" : ",").append("{Slot:").append(i).append("b,id:\"minecraft:").append(ids[i]).append("\",count:1}");
		}
		mc.player.connection.sendCommand("data merge block " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " {Items:[" + items + "],progress:5}");
	}

	private static DustTunerScreen tuner(Minecraft mc) {
		return (DustTunerScreen) mc.screen;
	}

	/** Shift-clicks the dust in the inventory into the tuner's dust slot. */
	private void loadDust(Minecraft mc) {
		var menu = tuner(mc).getMenu();
		for (Slot slot : menu.slots) {
			if (slot.getItem().is(io.github.mackle449.trimsgalore.item.TrimsGaloreItems.TRIMMING_DUST.get())) {
				mc.gameMode.handleInventoryMouseClick(menu.containerId, slot.index, 0, ClickType.QUICK_MOVE, mc.player);
				return;
			}
		}
		TrimsGalore.LOGGER.error("Scene capture: no dust to load");
	}

	/** Clicks the tuner's 3D toggle (top right of the 314 x 240 GUI, {@link ViewerLayout}), with the panel closed. */
	private static void toggle3d(Minecraft mc) {
		int left = (mc.getWindow().getGuiScaledWidth() - 314) / 2;
		int top = (mc.getWindow().getGuiScaledHeight() - 240) / 2;
		mc.screen.mouseClicked(left + ViewerLayout.toggleX(314) + 10, top + ViewerLayout.TOGGLE_Y + 6, 0);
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
					mc.screen.mouseScrolled(mc.getWindow().getGuiScaledWidth() / 2.0, mc.getWindow().getGuiScaledHeight() / 2.0, 0, -1);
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
		// The window-active flag starts true and NeoForge's early window misses a focus loss: a background world would grab the mouse.
		mc.setWindowActive(false);
		mc.options.pauseOnLostFocus = false; // an inactive window must not stop at the pause menu
		if (mc.player == null || mc.level == null) {
			// The first screen once loading ends: the title, or on a first launch the accessibility onboarding.
			if (!worldRequested && mc.screen != null && mc.getOverlay() == null) {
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
			TrimsGalore.LOGGER.info("Scene shots saved to {}", dir.toAbsolutePath());
			step++;
			mc.stop();
			return;
		}
		pinMouse(mc);
		if (step > steps.size() || ++wait < steps.get(step).delay()) {
			return;
		}
		wait = 0;
		steps.get(step++).action().accept(mc);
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
			new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
			new WorldOptions(0L, false, false), registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
				.getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), new TitleScreen());
	}

	private void buildScene(Minecraft mc) {
		mc.options.fov().set(70);
		mc.options.guiScale().set(2);
		mc.resizeDisplay();
		mc.options.hideGui = true;
		mouse(mc, 0, 0); // no stray hover in the shots
		origin = mc.player.blockPosition();
		mc.player.connection.sendCommand(shaders ? "trimsgalore dev_scene shaders" : "trimsgalore dev_scene");
	}

	/** Copies the pack into {@code shaderpacks/} and enables it through Iris. */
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
		mc.getToasts().clear();
		try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
			Files.createDirectories(dir);
			image.writeToFile(dir.resolve(name));
		} catch (IOException e) {
			TrimsGalore.LOGGER.error("Could not save scene shot {}", name, e);
		}
	}
}
