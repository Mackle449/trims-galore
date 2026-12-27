package io.github.mackle449.trimsgalore.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.config.ConfigScreen;
import io.github.mackle449.trimsgalore.client.config.TrimsGaloreClientConfig;
import io.github.mackle449.trimsgalore.client.journal.JournalScreen;
import io.github.mackle449.trimsgalore.client.render.IrisCompat;
import io.github.mackle449.trimsgalore.client.station.TrimmingStationScreen;
import io.github.mackle449.trimsgalore.client.tuner.DustTunerScreen;
import io.github.mackle449.trimsgalore.command.DevSceneCommand;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.journal.Journal;
import io.github.mackle449.trimsgalore.platform.ClientServices;
import io.github.mackle449.trimsgalore.platform.Services;
import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.PieceRegions;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Dev only, when system property {@code trimsgalore.sceneShots} names a folder: creates afresh (flat, seed 0, creative; an old one is deleted)
 * the world {@code a3b-scene}, runs {@code /trimsgalore dev_scene shaders}, freezes the world at a fixed game tick, saves
 * its shots there from fixed poses (the scene, each animated style close up at two ticks, a drawn trim shown and hidden,
 * the inventory, the journal, the station and tuner with and without the 3D panel, night, the config screen and the
 * mortar), then quits. The same on every loader and version, so their shots compare side by side.
 *
 * <p>When {@code trimsgalore.shaderpack} also names a zip (dev {@code -Pshaders}), the run first installs it into
 * {@code shaderpacks/} and turns it on through Iris's API (by reflection; the check that it loaded writes
 * {@code FAILED.txt} and quits if not).
 */
public final class DevSceneCapture {
	private static final String WORLD = "a3b-scene";
	/** Ticks each pose settles before its shot. */
	private static final int SETTLE = 60;

	private record Step(int delay, Consumer<Minecraft> action) {
	}

	/** Extra shots after the scene's, by file name: each action opens a screen. Filled by optional integrations (JEI). */
	public static final Map<String, Consumer<Minecraft>> EXTRA_SHOTS = new LinkedHashMap<>();

	/** The one game tick the poses are shot at, so two versions' frames match. */
	private static final long SHOT_TICK = 600;
	/** The dev scene's animated styles, in stand order from stand 2 (stand i at x 2i). */
	private static final String[] STYLES = {"oozing", "pulsing", "twinkling", "magmatic", "echoing", "gateway", "voided"};
	/** Stand centers from the origin: the drawn trim's (added here) and the dev scene's glow stand. */
	private static final double DRAWN_X = -1.5, GLOW_X = 18.5;

	private final Path dir;
	private final List<Step> steps = new ArrayList<>();
	private String failure;
	private final AtomicInteger writing = new AtomicInteger();
	private boolean worldRequested;
	private BlockPos origin;
	private int step;
	private int wait;

	private DevSceneCapture(Path dir, Path pack) {
		this.dir = dir;
		// Frozen as soon as the world opens (a shader pack loads long enough to pass the shot tick), then stepped to it,
		// so every animated look is the same frame on every version and loader.
		steps.add(new Step(5, mc -> command(mc, "tick freeze")));
		if (pack != null) {
			steps.add(new Step(20, mc -> installPack(mc, pack)));
			steps.add(new Step(200, this::checkPack));
		}
		// Spawn chunks render first. The shader stands (glow, the two Voided looks) are part of every run.
		// The same blocks in every run (the spawn point is random): floor textures and clouds match too.
		steps.add(new Step(100, mc -> command(mc, "tp @s 0.5 ~ 0.5")));
		steps.add(new Step(40, this::buildScene));
		steps.add(new Step(20, this::extras));
		atTick(SHOT_TICK);
		steps.addAll(List.of(
			new Step(20, mc -> pose(mc, "spectator", 8.5, 0, DevSceneCommand.STANDS_Z + 10.5, 180, 5)),
			new Step(SETTLE, mc -> shot(mc, "world.png")),
			new Step(5, mc -> pose(mc, "spectator", DevSceneCommand.FRAMES_X + 4, 2, DevSceneCommand.FRAMES_Z + 0.5, 180, 90)),
			new Step(SETTLE, mc -> shot(mc, "dusts.png")),
			new Step(5, mc -> pose(mc, "creative", DevSceneCommand.STATION.getX() + 0.5, 0, DevSceneCommand.STATION.getZ() + 2.5, 180, 30)),
			new Step(20, mc -> use(mc, DevSceneCommand.STATION)),
			new Step(SETTLE, mc -> {
				expect(mc, TrimmingStationScreen.class);
				shot(mc, "station.png");
			}),
			new Step(5, mc -> mc.player.closeContainer()),
			new Step(5, mc -> pose(mc, "creative", DevSceneCommand.TUNER.getX() + 0.5, 0, DevSceneCommand.TUNER.getZ() + 2.5, 180, 30)),
			new Step(20, mc -> use(mc, DevSceneCommand.TUNER)),
			new Step(SETTLE, mc -> {
				expect(mc, DustTunerScreen.class);
				shot(mc, "tuner.png");
			}),
			new Step(5, mc -> mc.player.closeContainer())));
		styleShots("a");
		// The drawn trim's stand, shown and then hidden by the client option.
		steps.addAll(List.of(
			new Step(5, mc -> closeUp(mc, DRAWN_X)),
			new Step(SETTLE, mc -> shot(mc, "drawn_shown.png")),
			new Step(5, mc -> showDrawnTrims(false)),
			new Step(SETTLE, mc -> shot(mc, "drawn_hidden.png")),
			new Step(5, mc -> showDrawnTrims(true))));
		// Armor and dust icons.
		steps.addAll(List.of(
			new Step(5, mc -> pose(mc, "survival", 8.5, 0, DevSceneCommand.STANDS_Z + 4.5, 180, 30)),
			new Step(20, mc -> mc.gui.setScreen(new InventoryScreen(mc.player))),
			new Step(SETTLE, mc -> shot(mc, "inventory.png"))));
		journalShot("journal_styles_contents.png", journal -> journal.goCategory("styles"));
		journalShot("journal_styles.png", journal -> journal.goEntry("styles", "slime"));
		journalShot("journal_dusts.png", JournalScreen::goDusts);
		// Both screens with the 3D panel open and items in their slots: the station remembers it, the tuner is toggled.
		steps.addAll(List.of(
			new Step(5, mc -> {
				mc.gui.setScreen(null);
				GuiMemory.station().ifPresent(m -> GuiMemory.rememberStation(new GuiMemory.Station(m.editor(), m.name(), true, m.walk(), m.preview())));
				pose(mc, "creative", DevSceneCommand.STATION.getX() + 0.5, 0, DevSceneCommand.STATION.getZ() + 2.5, 180, 30);
			}),
			new Step(20, mc -> use(mc, DevSceneCommand.STATION)),
			new Step(20, mc -> fillMenu(mc, Map.of(
				0, () -> new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get()),
				1, () -> new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get())))),
			new Step(SETTLE, mc -> {
				expect(mc, TrimmingStationScreen.class);
				checkSlots(mc, "station_3d.png");
				shot(mc, "station_3d.png");
			}),
			new Step(5, mc -> mc.player.closeContainer()),
			new Step(5, mc -> pose(mc, "creative", DevSceneCommand.TUNER.getX() + 0.5, 0, DevSceneCommand.TUNER.getZ() + 2.5, 180, 30)),
			new Step(20, mc -> use(mc, DevSceneCommand.TUNER)),
			new Step(20, this::toggle3d),
			new Step(20, mc -> fillMenu(mc, Map.of(
				0, () -> new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get()),
				2, () -> new ItemStack(Items.GOLD_INGOT, 16),
				3, () -> new ItemStack(Items.REDSTONE, 16)))),
			new Step(SETTLE, mc -> {
				expect(mc, DustTunerScreen.class);
				checkSlots(mc, "tuner_3d.png");
				shot(mc, "tuner_3d.png");
			}),
			new Step(5, mc -> mc.player.closeContainer())));
		// The same looks 13 ticks later: they must have moved.
		atTick(SHOT_TICK + 13);
		styleShots("b");
		steps.addAll(List.of(
			new Step(5, mc -> pose(mc, "survival", 8.5, 0, DevSceneCommand.STANDS_Z + 4.5, 180, 30)),
			new Step(20, mc -> mc.gui.setScreen(new InventoryScreen(mc.player))),
			new Step(SETTLE, mc -> shot(mc, "inventory_b.png")),
			// 40 ticks (assumed) for a shader pack's temporal filters after the time jump.
			new Step(5, mc -> {
				mc.gui.setScreen(null);
				pose(mc, "spectator", 8.5, 0, DevSceneCommand.STANDS_Z + 10.5, 180, 5);
				command(mc, "time set 18000");
			}),
			new Step(40, mc -> { }),
			new Step(SETTLE, mc -> shot(mc, "night_world.png")),
			new Step(5, mc -> pose(mc, "spectator", 20.5, 0, DevSceneCommand.STANDS_Z + 8.5, 180, 5)),
			new Step(SETTLE, mc -> shot(mc, "night_extra.png")),
			new Step(5, mc -> pose(mc, "spectator", 16.5, 0, DevSceneCommand.STANDS_Z + 2.5, 180, 10)),
			new Step(SETTLE, mc -> shot(mc, "night_voided_close.png")),
			new Step(5, mc -> closeUp(mc, GLOW_X)),
			new Step(SETTLE, mc -> shot(mc, "night_glow.png")),
			new Step(5, mc -> command(mc, "time set 6000")),
			new Step(5, mc -> mc.gui.setScreen(new ConfigScreen(new TitleScreen()))),
			new Step(SETTLE, mc -> shot(mc, "config.png")),
			// The filled mortar, HUD on: what a tooltip mod (dev -Pjade / -Pwthit) shows for it.
			new Step(5, mc -> {
				mc.gui.setScreen(null);
				mc.gui.hud.toggle();
				pose(mc, "creative", DevSceneCommand.MORTAR.getX() + 0.5, 0, DevSceneCommand.MORTAR.getZ() + 2.0, 180, 43);
			}),
			new Step(SETTLE, mc -> shot(mc, "mortar.png"))));
	}

	/** Waits until the frozen world is exactly at game tick {@code target}, on the server and the client. */
	private void atTick(long target) {
		boolean[] sent = {false};
		int[] polls = {0};
		steps.add(new Step(40, mc -> {
			long now = mc.getSingleplayerServer().overworld().getGameTime();
			if (!sent[0]) {
				if (now >= target) {
					fail(mc, "Game tick " + now + " is already past " + target);
					return;
				}
				sent[0] = true;
				command(mc, "tick step " + (target - now));
				step--; // this step runs again until the tick is reached
			} else if (now != target || mc.level.getGameTime() != target) {
				if (++polls[0] > 60) {
					fail(mc, "Game tick " + now + " / client " + mc.level.getGameTime() + " never reached " + target);
					return;
				}
				step--;
			} else {
				TrimsGalore.LOGGER.info("Scene capture: at game tick {}", target);
			}
		}));
	}

	/** A close shot of each animated style's stand. */
	private void styleShots(String suffix) {
		for (int i = 0; i < STYLES.length; i++) {
			double x = 2 * (i + 2) + 0.5;
			String name = "style_" + STYLES[i] + "_" + suffix + ".png";
			steps.add(new Step(5, mc -> closeUp(mc, x)));
			steps.add(new Step(SETTLE, mc -> shot(mc, name)));
		}
	}

	/** Two blocks in front of the armor stand at {@code x}. */
	private void closeUp(Minecraft mc, double x) {
		pose(mc, "spectator", x, 0, DevSceneCommand.STANDS_Z + 2.5, 180, 18);
	}

	private void journalShot(String name, Consumer<JournalScreen> page) {
		steps.add(new Step(5, mc -> {
			JournalScreen journal = new JournalScreen();
			mc.gui.setScreen(journal);
			page.accept(journal);
		}));
		steps.add(new Step(SETTLE, mc -> shot(mc, name)));
	}

	/**
	 * Server side: a stand with a drawn trim west of the scene's, every stand's armor and every frame's dust in the
	 * inventory (icons), the dusts saved in the journal, and the mortar filled.
	 */
	private void extras(Minecraft mc) {
		fillMortar(mc);
		var server = mc.getSingleplayerServer();
		BlockPos at = origin;
		server.execute(() -> {
			var player = server.getPlayerList().getPlayers().getFirst();
			var level = server.overworld();
			AABB area = new AABB(at).inflate(32);
			ArmorStand drawn = new ArmorStand(level, at.getX() + DRAWN_X, at.getY(), at.getZ() + DevSceneCommand.STANDS_Z + 0.5);
			drawn.setYRot(0);
			drawn.setNoGravity(true);
			TrimsGaloreTrim trim = new TrimsGaloreTrim(new PatternSource.Design(drawnDesign()),
				new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD)), Optional.empty(), false, Optional.empty());
			Item[] diamond = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
			EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
			for (int i = 0; i < slots.length; i++) {
				ItemStack armor = new ItemStack(diamond[i]);
				armor.set(TrimsGaloreComponents.TRIM.get(), trim);
				drawn.setItemSlot(slots[i], armor);
			}
			List<ArmorStand> stands = new ArrayList<>(level.getEntitiesOfClass(ArmorStand.class, area));
			stands.add(drawn);
			level.addFreshEntity(drawn);
			stands.sort(Comparator.comparingDouble(ArmorStand::getX));
			for (int i = 0; i < stands.size(); i++) {
				player.getInventory().setItem(9 + i, stands.get(i).getItemBySlot(EquipmentSlot.CHEST).copy());
				if (i < 9) {
					player.getInventory().setItem(27 + i, stands.get(i).getItemBySlot(EquipmentSlot.HEAD).copy());
				}
			}
			List<ItemFrame> frames = new ArrayList<>(level.getEntitiesOfClass(ItemFrame.class, area));
			frames.sort(Comparator.comparingDouble(ItemFrame::getX));
			for (int i = 0; i < frames.size(); i++) {
				ItemStack dust = frames.get(i).getItem();
				player.setItemInHand(InteractionHand.OFF_HAND, dust.copy());
				Journal.saveHeld(player);
				player.getInventory().setItem(i, dust.copy());
			}
			player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			TrimsGalore.LOGGER.info("Scene capture: {} stands and {} frames into the inventory", stands.size(), frames.size());
		});
	}

	/** Diagonal stripes on every piece. */
	private static TrimDesign drawnDesign() {
		Cells[] layers = {Cells.empty(), Cells.empty()};
		for (PieceRegions.Region r : PieceRegions.all()) {
			for (int y = r.y(); y < r.y() + r.h(); y++) {
				for (int x = r.x(); x < r.x() + r.w(); x++) {
					if ((x + y) % 4 < 2) {
						layers[r.layer() - 1] = layers[r.layer() - 1].with(x, y, Cells.DRAWN);
					}
				}
			}
		}
		return TrimDesign.of(layers[0], layers[1]);
	}

	private static void showDrawnTrims(boolean show) {
		var o = TrimsGaloreClientConfig.options();
		TrimsGaloreClientConfig.set(new TrimsGaloreClientConfig.Options(o.animateStyles(), o.twinklingSparkles(), o.echoingBlooms(),
			o.voidedEffect(), o.shaderGlowStrength(), o.trimItemIcons(), show));
	}

	/** Server side: puts stacks into the open menu's slots. */
	private static void fillMenu(Minecraft mc, Map<Integer, Supplier<ItemStack>> stacks) {
		var server = mc.getSingleplayerServer();
		server.execute(() -> {
			var menu = server.getPlayerList().getPlayers().getFirst().containerMenu;
			stacks.forEach((slot, stack) -> menu.getSlot(slot).set(stack.get()));
			menu.broadcastChanges();
		});
	}

	/** Clicks the open screen's 3D button, as a player does. */
	private void toggle3d(Minecraft mc) {
		Screen screen = mc.gui.screen();
		int x = guiInt(screen, "leftPos") + ViewerLayout.toggleX(guiInt(screen, "imageWidth")) + 4;
		int y = guiInt(screen, "topPos") + ViewerLayout.TOGGLE_Y + 4;
		screen.mouseClicked(new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
	}

	private static int guiInt(Screen screen, String name) {
		try {
			var field = AbstractContainerScreen.class.getDeclaredField(name);
			field.setAccessible(true);
			return field.getInt(screen);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/**
	 * Every slot widget (26.4; 26.3 has none and draws slots from the GUI's position) sits where the GUI draws its slot,
	 * so what is drawn is what takes the click.
	 */
	private void checkSlots(Minecraft mc, String shot) {
		Screen screen = mc.gui.screen();
		int left = guiInt(screen, "leftPos");
		int top = guiInt(screen, "topPos");
		int checked = 0;
		for (GuiEventListener group : screen.children()) {
			if (!(group instanceof ContainerEventHandler container)) {
				continue;
			}
			for (GuiEventListener child : container.children()) {
				if (!(child instanceof AbstractWidget widget)) {
					continue;
				}
				Slot slot;
				try {
					slot = (Slot) child.getClass().getMethod("slot").invoke(child);
				} catch (NoSuchMethodException e) {
					continue;
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}
				if (!slot.isActive()) {
					continue;
				}
				if (widget.getX() != left + slot.x - 1 || widget.getY() != top + slot.y - 1 || !widget.isMouseOver(left + slot.x + 8, top + slot.y + 8)) {
					fail(mc, shot + ": slot " + slot.index + " is drawn at " + (left + slot.x) + "," + (top + slot.y) + " but clicks at " + (widget.getX() + 1) + "," + (widget.getY() + 1));
					return;
				}
				checked++;
			}
		}
		TrimsGalore.LOGGER.info("Scene capture: {}: GUI moved {} px for the 3D panel, {} slot widgets where their slots are drawn",
			shot, (screen.width - guiInt(screen, "imageWidth")) / 2 - left, checked);
	}

	private void expect(Minecraft mc, Class<? extends Screen> type) {
		if (!type.isInstance(mc.gui.screen())) {
			fail(mc, "Expected " + type.getSimpleName() + ", open: " + mc.gui.screen());
		}
	}

	private static void command(Minecraft mc, String command) {
		mc.player.connection.sendCommand(command);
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
		parkCursor(mc);
		if (mc.gui.screen() instanceof PauseScreen) {
			TrimsGalore.LOGGER.warn("Scene capture: closing a pause screen (it stops the world, so no tick would pass)");
			mc.gui.setScreen(null);
		}
		if (mc.getWindow().isIconified()) {
			return; // a minimized window draws nothing: wait until it is back
		}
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
			fail(mc, failure);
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
		step = Integer.MAX_VALUE - 1; // no more steps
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
		command(mc, "trimsgalore dev_scene shaders");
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
