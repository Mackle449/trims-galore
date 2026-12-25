package io.github.mackle449.trimsgalore.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.config.ConfigScreen;
import io.github.mackle449.trimsgalore.client.render.IrisCompat;
import io.github.mackle449.trimsgalore.client.tuner.DustTunerScreen;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import io.github.mackle449.trimsgalore.client.render.echoing.EchoingTrims;
import io.github.mackle449.trimsgalore.command.DevSceneCommand;
import io.github.mackle449.trimsgalore.platform.ClientServices;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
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
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * Dev only, when system property {@code trimsgalore.sceneShots} names a folder: creates afresh (flat, seed 0, creative;
 * an old one is deleted) the world {@code a3b-scene}, shows each page of {@code /trimsgalore dev_scene worn} and saves
 * {@code <page>.png} and {@code <page>_bare.png} (the same wearers without our trim) there from fixed poses, with the
 * style clock pinned, then quits. The {@code styles} page is shot at a second clock time too ({@code styles_later}), and
 * the {@code drawn} page once more with drawn trims switched off ({@code drawn_hidden}), and the {@code extras} page with
 * the glint moving ({@code extras_glint}, which depends on the wall clock). Then {@code dev_scene items}: the inventory
 * ({@code icons}, {@code icons_later}, {@code icons_glint}, {@code icons_hidden}), first person ({@code hand},
 * {@code hand_dust}), {@code frames}, {@code dropped} and the mortars ({@code mortar}, {@code mortar_grind}; the
 * latter's particles are random). The {@code lit} page comes again at midnight ({@code lit_night}) and with a bloom on
 * its Echoing wearer ({@code lit_night_bloom}), followed by {@code dev_scene lit_items} in the inventory
 * ({@code lit_icons}), in frames and in hand, still at night. Then the Dust Tuner and config screens ({@code tuner*.png}, {@code config.png}, and
 * {@code small_*} in the smallest window). The same on every loader and version, so their shots compare pixel by pixel.
 * The station's and journal's shots come back with their slice.
 *
 * <p>When {@code trimsgalore.shaderpack} also names a zip (dev {@code -Pshaders}), the run installs it, turns it on
 * through Iris's API (by reflection; Oculus on Forge) and shoots only the {@code lit} scene, under the pack.
 */
public final class DevSceneCapture {
	private static final String WORLD = "a3b-scene";
	/** Ticks each pose settles before its shot. */
	private static final int SETTLE = 60;
	/** The pinned style clock, in ticks: every shot, and the second styles shot. */
	private static final double CLOCK = 10, LATER = 47;
	private static final String MIXED_DUST = "trimsgalore:trimming_dust{\"trimsgalore:dust\":["
		+ "{material:\"minecraft:gold\",weight:420},{material:\"minecraft:diamond\",weight:420}]}";
	private static final String[] STYLES = {"pulsing", "twinkling", "magmatic", "gateway", "voided", "echoing", "slime"};
	private static final double[] OFF_SCREEN = {-100, -100};

	private record Step(int delay, Consumer<Minecraft> action) {
	}

	private final Path dir;
	private final List<Step> steps = new ArrayList<>();
	private boolean worldRequested;
	private BlockPos origin;
	private int step;
	private int wait;
	/** Where the mouse is held, in GUI pixels. */
	private double[] cursor = OFF_SCREEN;

	private DevSceneCapture(Path dir, Path pack) {
		this.dir = dir;
		if (pack != null) {
			steps.add(new Step(20, mc -> installPack(mc, pack)));
			steps.add(new Step(200, this::checkPack));
			steps.add(new Step(100, this::setUp));
			shots("lit", "lit", CLOCK, false);
			shots("lit", "lit", CLOCK, true);
			litShots();
			return;
		}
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
		// Before the items scene, whose frames and dropped items the worn pages leave standing.
		litShots();
		itemShots();
		screenShots();
	}

	/** The {@code lit} page and its items at midnight. */
	private void litShots() {
		steps.add(new Step(5, mc -> {
			StyleRenderer.overrideClock(CLOCK);
			mc.options.glintSpeed().set(0.0);
			mc.options.hideGui = true;
			mc.player.connection.sendCommand("gamemode spectator");
			mc.player.connection.sendCommand("time set 18000");
		}));
		// A pack's temporal filters settle after the time jump.
		steps.add(new Step(40, mc -> { }));
		// Bare first: the bloom then goes on the page left standing.
		shots("lit", "lit_night", CLOCK, true);
		shots("lit", "lit_night", CLOCK, false);
		steps.add(new Step(5, mc -> {
			// A hit 12 ticks old on the chest, whatever else was heard.
			EchoingTrims.blooms().clear();
			EchoingTrims.blooms().hit(DevSceneCommand.ECHO_WEARER_ID, CLOCK - 12, 24, 24);
		}));
		steps.add(new Step(SETTLE, mc -> shot(mc, "lit_night_bloom.png")));
		steps.add(new Step(5, mc -> {
			EchoingTrims.blooms().clear();
			mc.options.guiScale().set(3);
			mc.resizeDisplay();
			pose(mc, 0.5, 0.5);
			mc.player.connection.sendCommand("trimsgalore dev_scene lit_items");
			mc.player.connection.sendCommand("gamemode survival");
		}));
		steps.add(new Step(20, mc -> mc.setScreen(new InventoryScreen(mc.player))));
		steps.add(new Step(SETTLE, mc -> {
			shot(mc, "lit_icons.png");
			mc.player.closeContainer();
			mc.player.connection.sendCommand("gamemode spectator");
			pose(mc, DevSceneCommand.FRAMES_X + 3.5, 2.5, DevSceneCommand.FRAMES_Z + 0.5, 90);
		}));
		steps.add(new Step(SETTLE, mc -> {
			shot(mc, "lit_frames.png");
			mc.player.connection.sendCommand("gamemode creative");
			mc.options.hideGui = false; // F1 hides the hand too
			mc.player.getInventory().selected = 0;
			pose(mc, 3.5, 0, 6.5, 0);
		}));
		steps.add(new Step(SETTLE, mc -> {
			shot(mc, "lit_hand.png");
			mc.options.hideGui = true;
			mc.player.connection.sendCommand("time set 6000");
		}));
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
			fail(mc, "Could not install the shader pack " + source + ": " + e);
		}
	}

	/** Fails the run unless Iris is drawing with a pack. */
	private void checkPack(Minecraft mc) {
		if (IrisCompat.state() != IrisCompat.State.PACK) {
			fail(mc, "Iris state is " + IrisCompat.state() + ", not PACK, 200 ticks after enabling the pack");
		}
	}

	/** Item icons, held, framed and dropped items and the mortar (see {@code dev_scene items}). */
	private void itemShots() {
		steps.add(new Step(5, mc -> {
			StyleRenderer.overrideClock(CLOCK);
			mc.options.glintSpeed().set(0.0);
			mc.options.guiScale().set(3);
			mc.resizeDisplay();
			pose(mc, 0.5, 0.5);
			mc.player.connection.sendCommand("trimsgalore dev_scene items");
			mc.player.connection.sendCommand("gamemode survival");
		}));
		steps.add(new Step(20, mc -> mc.setScreen(new InventoryScreen(mc.player))));
		steps.add(new Step(SETTLE, mc -> shot(mc, "icons.png")));
		steps.add(new Step(5, mc -> StyleRenderer.overrideClock(LATER)));
		steps.add(new Step(5, mc -> {
			shot(mc, "icons_later.png");
			StyleRenderer.overrideClock(CLOCK);
			mc.options.glintSpeed().set(0.5);
		}));
		steps.add(new Step(10, mc -> {
			shot(mc, "icons_glint.png");
			mc.options.glintSpeed().set(0.0);
			TrimResolver.setShowDrawnTrims(false);
		}));
		steps.add(new Step(5, mc -> {
			shot(mc, "icons_hidden.png");
			TrimResolver.setShowDrawnTrims(true);
			mc.player.closeContainer();
			mc.player.connection.sendCommand("gamemode creative");
			mc.options.hideGui = false; // F1 hides the hand too
			mc.options.glintSpeed().set(0.5);
			mc.player.getInventory().selected = 0;
			pose(mc, 3.5, 0, 6.5, 0);
		}));
		steps.add(new Step(SETTLE, mc -> {
			shot(mc, "hand.png");
			mc.player.getInventory().selected = 1;
		}));
		steps.add(new Step(SETTLE, mc -> {
			shot(mc, "hand_boots.png");
			mc.options.hideGui = true;
			mc.options.glintSpeed().set(0.0);
			mc.player.connection.sendCommand("gamemode spectator");
			pose(mc, DevSceneCommand.FRAMES_X + 4.5, 2.5, DevSceneCommand.FRAMES_Z + 0.5, 90);
		}));
		steps.add(new Step(SETTLE, mc -> {
			shot(mc, "frames.png");
			pose(mc, DevSceneCommand.DROPPED_X + 3, 0.3, DevSceneCommand.STANDS_Z + 4.5, 20);
		}));
		steps.add(new Step(SETTLE, mc -> {
			shot(mc, "dropped.png");
			pose(mc, DevSceneCommand.FULL_MORTAR.getX() + 0.5, 0, DevSceneCommand.FULL_MORTAR.getZ() + 1.7, 55);
		}));
		steps.add(new Step(SETTLE, mc -> {
			shot(mc, "mortar.png");
			// Real grinding: an empty hand clicks the full mortar, so it turns, sinks and throws particles.
			mc.options.particles().set(ParticleStatus.ALL);
			mc.player.connection.sendCommand("gamemode creative");
			mc.player.getInventory().selected = 8;
			mc.player.getInventory().setItem(8, ItemStack.EMPTY);
			mc.player.connection.sendCommand("item replace entity @s hotbar.8 with air");
		}));
		for (int click = 0; click < 3; click++) {
			steps.add(new Step(10, mc -> use(mc, DevSceneCommand.FULL_MORTAR)));
		}
		steps.add(new Step(3, mc -> shot(mc, "mortar_grind.png")));
	}

	/**
	 * The Dust Tuner and config screens (see {@code dev_scene}), at GUI scale 2 and again in the smallest window the GUI
	 * has (320 x 240 GUI pixels). Also clicks a slot where it should be drawn, with the 3D panel open and closed and after
	 * a resize: a miss fails the run.
	 */
	private void screenShots() {
		window(1280, 720);
		steps.add(new Step(5, mc -> {
			mc.options.hideGui = true;
			mc.player.connection.sendCommand("gamemode creative");
			pose(mc, 0.5, 0.5);
			mc.player.connection.sendCommand("clear @s");
			mc.player.connection.sendCommand("trimsgalore dev_scene");
		}));
		tunerShots("", false);
		window(640, 480);
		tunerShots("small_", true);
	}

	private void window(int width, int height) {
		steps.add(new Step(5, mc -> {
			mc.getWindow().setWindowed(width, height);
			mc.options.guiScale().set(2);
		}));
		steps.add(new Step(20, Minecraft::resizeDisplay));
	}

	private void tunerShots(String p, boolean small) {
		String[] items = {MIXED_DUST, "minecraft:gold_ingot 37", "minecraft:diamond 2", "minecraft:iron_chestplate", "minecraft:redstone 5"};
		steps.add(new Step(5, mc -> {
			mc.player.connection.sendCommand("gamemode creative");
			pose(mc, DevSceneCommand.TUNER.getX() + 0.5, 0, DevSceneCommand.TUNER.getZ() + 2.5, 30);
			mc.player.connection.sendCommand("clear @s");
			for (int i = 0; i < items.length; i++) {
				mc.player.connection.sendCommand("item replace entity @s hotbar." + i + " with " + items[i]);
			}
			mc.player.connection.sendCommand("gamemode survival");
			// A fresh tuner each time.
			GuiMemory.clear();
		}));
		steps.add(new Step(20, mc -> use(mc, DevSceneCommand.TUNER)));
		steps.add(new Step(SETTLE, mc -> shot(mc, p + "tuner.png")));
		steps.add(new Step(5, mc -> quickMove(mc, TrimsGaloreItems.TRIMMING_DUST.get())));
		steps.add(new Step(SETTLE, mc -> shot(mc, p + "tuner_dust.png")));
		steps.add(new Step(5, mc -> quickMove(mc, Items.GOLD_INGOT)));
		steps.add(new Step(5, mc -> quickMove(mc, Items.DIAMOND)));
		steps.add(new Step(SETTLE, mc -> shot(mc, p + "tuner_filled.png")));
		steps.add(new Step(5, mc -> tuner(mc).testSetLoadOpen(true)));
		steps.add(new Step(20, mc -> shot(mc, p + "tuner_load.png")));
		steps.add(new Step(5, mc -> tuner(mc).testSetLoadOpen(false)));
		for (String style : STYLES) {
			steps.add(new Step(5, mc -> {
				tuner(mc).testSelectStyle(style);
				tuner(mc).testOpenAdvanced();
			}));
			steps.add(new Step(20, mc -> shot(mc, p + "tuner_adv_" + style + ".png")));
		}
		steps.add(new Step(5, mc -> {
			mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0); // back to the main page
			tuner(mc).testSelectStyle("pulsing");
		}));
		slotUnderMouse(false);
		steps.add(new Step(10, DevSceneCapture::toggle3d));
		steps.add(new Step(SETTLE, mc -> shot(mc, p + "tuner_3d.png")));
		slotUnderMouse(true);
		steps.add(new Step(10, mc -> cursor = slotCenter(mc, slotOf(mc, Items.IRON_CHESTPLATE), true)));
		steps.add(new Step(10, mc -> shot(mc, p + "tuner_3d_hover.png")));
		// The pattern picker (the well's right corner button) over the panel, then an entry's tooltip over the picker.
		steps.add(new Step(5, mc -> {
			cursor = OFF_SCREEN;
			int[] gui = gui(mc, true);
			int panelW = ViewerLayout.panelWidth(mc.getWindow().getGuiScaledWidth(), 314);
			int panelX = ViewerLayout.panelX(mc.getWindow().getGuiScaledWidth(), gui[0], 314);
			int[] box = ViewerLayout.cornerBox(panelW, true);
			mc.screen.mouseClicked(panelX + box[0] + 9, gui[1] + box[1] + 9, 0);
		}));
		steps.add(new Step(20, mc -> shot(mc, p + "tuner_picker.png")));
		steps.add(new Step(5, mc -> mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0)));
		if (small) {
			// A resize with the panel open: to the big window and back.
			window(1280, 720);
			slotUnderMouse(true);
			window(640, 480);
			slotUnderMouse(true);
		}
		steps.add(new Step(10, DevSceneCapture::toggle3dOff));
		slotUnderMouse(false);
		steps.add(new Step(5, mc -> mc.player.closeContainer()));
		steps.add(new Step(5, mc -> mc.setScreen(new ConfigScreen(new TitleScreen()))));
		steps.add(new Step(SETTLE, mc -> shot(mc, p + "config.png")));
		steps.add(new Step(5, mc -> mc.setScreen(null)));
	}

	private static DustTunerScreen tuner(Minecraft mc) {
		return (DustTunerScreen) mc.screen;
	}

	private static Slot slotOf(Minecraft mc, Item item) {
		for (Slot slot : tuner(mc).getMenu().slots) {
			if (slot.getItem().is(item)) {
				return slot;
			}
		}
		throw new IllegalStateException("Scene capture: no " + item + " in the tuner's slots");
	}

	private static void quickMove(Minecraft mc, Item item) {
		mc.gameMode.handleInventoryMouseClick(tuner(mc).getMenu().containerId, slotOf(mc, item).index, 0, ClickType.QUICK_MOVE, mc.player);
	}

	/** The tuner's 314 x 240 GUI's top left, as {@link ViewerLayout} places it. */
	private static int[] gui(Minecraft mc, boolean open) {
		int width = mc.getWindow().getGuiScaledWidth();
		return new int[] {ViewerLayout.guiLeft(width, 314, (width - 314) / 2, open), (mc.getWindow().getGuiScaledHeight() - 240) / 2};
	}

	private static double[] slotCenter(Minecraft mc, Slot slot, boolean open) {
		int[] gui = gui(mc, open);
		return new double[] {gui[0] + slot.x + 8, gui[1] + slot.y + 8};
	}

	/** Picks the chestplate up by clicking where its slot should be drawn, then puts it back. */
	private void slotUnderMouse(boolean open) {
		steps.add(new Step(10, mc -> {
			double[] at = slotCenter(mc, slotOf(mc, Items.IRON_CHESTPLATE), open);
			mc.screen.mouseClicked(at[0], at[1], 0);
			mc.screen.mouseReleased(at[0], at[1], 0);
			if (!tuner(mc).getMenu().getCarried().is(Items.IRON_CHESTPLATE)) {
				fail(mc, "slot not under the mouse, 3D " + open + ", GUI width " + mc.getWindow().getGuiScaledWidth());
				return;
			}
			cursor = at;
		}));
		// Over 250 ms later, so it is no double click.
		steps.add(new Step(10, mc -> {
			mc.screen.mouseClicked(cursor[0], cursor[1], 0);
			mc.screen.mouseReleased(cursor[0], cursor[1], 0);
			cursor = OFF_SCREEN;
			if (!tuner(mc).getMenu().getCarried().isEmpty()) {
				fail(mc, "could not put the chestplate back, 3D " + open);
				return;
			}
			TrimsGalore.LOGGER.info("Scene capture: slot under the mouse, 3D {}, GUI width {}", open, mc.getWindow().getGuiScaledWidth());
		}));
	}

	/** Clicks the tuner's 3D toggle (top right of the GUI), with the panel closed. */
	private static void toggle3d(Minecraft mc) {
		clickToggle(mc, gui(mc, false));
	}

	/** The same toggle with the panel open. Over the GUI the panel hides it: the panel's own Close button then. */
	private static void toggle3dOff(Minecraft mc) {
		int[] gui = gui(mc, true);
		int width = mc.getWindow().getGuiScaledWidth();
		int panelX = ViewerLayout.panelX(width, gui[0], 314);
		if (ViewerLayout.overlays(panelX, gui[0], 314)) {
			int[] row = ViewerLayout.buttonRow(ViewerLayout.panelWidth(width, 314), true);
			mc.screen.mouseClicked(panelX + row[4] + 2, gui[1] + ViewerLayout.RESET_Y + 6, 0);
		} else {
			clickToggle(mc, gui);
		}
	}

	private static void clickToggle(Minecraft mc, int[] gui) {
		mc.screen.mouseClicked(gui[0] + ViewerLayout.toggleX(314) + 10, gui[1] + ViewerLayout.TOGGLE_Y + 6, 0);
	}

	/** Uses the block at {@code offset} from the origin with the held item. */
	private void use(Minecraft mc, BlockPos offset) {
		BlockPos pos = origin.offset(offset);
		mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
	}

	/** Dropped items bob and turn with their age from a random start: held still. */
	private static void hold(ItemEntity item) {
		try {
			for (String name : new String[] {"age", "bobOffs"}) {
				var field = ItemEntity.class.getDeclaredField(name);
				field.setAccessible(true);
				if (name.equals("age")) {
					field.setInt(item, 0);
				} else {
					field.setFloat(item, 0);
				}
			}
		} catch (ReflectiveOperationException e) {
			TrimsGalore.LOGGER.error("Scene capture: cannot hold a dropped item still", e);
		}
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
			String pack = System.getProperty("trimsgalore.shaderpack");
			DevSceneCapture capture = new DevSceneCapture(Path.of(value), pack == null || pack.isBlank() ? null : Path.of(pack));
			ClientServices.EVENTS.onClientTickEnd(capture::tick);
		}
	}

	private void tick(Minecraft mc) {
		neverGrabMouse(mc);
		parkCursor(mc, cursor);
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
			} else if (entity instanceof ItemEntity item) {
				hold(item);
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

	/** The real cursor may rest over the window: held off it (or where a shot wants a hover), so no shot gets a stray tooltip. */
	private static void parkCursor(Minecraft mc, double[] at) {
		double scale = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
		try {
			String[] names = {"xpos", "ypos"};
			for (int i = 0; i < 2; i++) {
				var field = net.minecraft.client.MouseHandler.class.getDeclaredField(names[i]);
				field.setAccessible(true);
				field.setDouble(mc.mouseHandler, at[i] < 0 ? at[i] : at[i] * scale);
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
		pose(mc, x, 0, z, 8);
	}

	private void pose(Minecraft mc, double x, double y, double z, double pitch) {
		mc.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f 180 %.1f",
			origin.getX() + x, origin.getY() + y, origin.getZ() + z, pitch));
	}

	private void shot(Minecraft mc, String name) {
		mc.getToasts().clear();
		mc.gui.getChat().clearMessages(false); // it would cover the hand shots
		try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
			Files.createDirectories(dir);
			image.writeToFile(dir.resolve(name));
		} catch (IOException e) {
			TrimsGalore.LOGGER.error("Could not save scene shot {}", name, e);
		}
	}
}
