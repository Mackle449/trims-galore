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
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Dev only, when system property {@code trimsgalore.sceneShots} names a folder: creates afresh (flat, seed 0, creative; an old one is deleted)
 * the world {@code a3b-scene}, runs {@code /trimsgalore dev_scene shaders}, freezes the world at a fixed game tick, saves
 * its shots there from fixed poses (the scene, each animated style close up at two ticks, a drawn trim shown and hidden,
 * the inventory, the journal, the station and tuner with and without the 3D panel, items in hand, in frames and dropped,
 * night, sprinting past Voided, the config screen and the mortar), then quits. The same on every loader and version, so
 * their shots compare side by side. Game time (so the style clock and Voided's stars) and entity ids (Echoing's idle
 * phase) are fixed.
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

	/** Stacks for the hand shots, filled server side by {@code extras}: {main hand, off hand} per shot. */
	private final List<ItemStack[]> hands = new java.util.concurrent.CopyOnWriteArrayList<>();
	private static final String[] HAND_SHOTS = {"hand_drawn_voided.png", "hand_slime_glow.png", "hand_dusts.png"};
	/** Entity id of the first dropped item: its spin follows from the id. */
	private static final int DROP_ID = 9400;
	private boolean sprinting;
	private boolean minimized;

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
			new Step(20, mc -> mc.setScreen(new InventoryScreen(mc.player))),
			new Step(SETTLE, mc -> shot(mc, "inventory.png"))));
		journalShot("journal_styles_contents.png", journal -> journal.goCategory("styles"));
		journalShot("journal_styles.png", journal -> journal.goEntry("styles", "slime"));
		journalShot("journal_dusts.png", JournalScreen::goDusts);
		// Both screens with the 3D panel open and items in their slots: the station remembers it, the tuner is toggled.
		steps.addAll(List.of(
			new Step(5, mc -> {
				mc.setScreen(null);
				GuiMemory.station().ifPresent(m -> GuiMemory.rememberStation(new GuiMemory.Station(m.editor(), m.name(), true, m.walk(), m.preview())));
				pose(mc, "creative", DevSceneCommand.STATION.getX() + 0.5, 0, DevSceneCommand.STATION.getZ() + 2.5, 180, 30);
			}),
			new Step(20, mc -> use(mc, DevSceneCommand.STATION)),
			new Step(20, mc -> fillMenu(mc, Map.of(
				0, () -> new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get()),
				1, () -> new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get())))),
			new Step(SETTLE, mc -> {
				expect(mc, TrimmingStationScreen.class);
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
				shot(mc, "tuner_3d.png");
			}),
			new Step(5, mc -> mc.player.closeContainer())));
		// The same looks 13 ticks later: they must have moved.
		atTick(SHOT_TICK + 13);
		styleShots("b");
		steps.addAll(List.of(
			new Step(5, mc -> pose(mc, "survival", 8.5, 0, DevSceneCommand.STANDS_Z + 4.5, 180, 30)),
			new Step(20, mc -> mc.setScreen(new InventoryScreen(mc.player))),
			new Step(SETTLE, mc -> shot(mc, "inventory_b.png")),
			new Step(5, mc -> {
				mc.setScreen(null);
				mc.options.hideGui = !mc.options.hideGui; // the hand is not drawn with the HUD hidden
				pose(mc, "creative", 8.5, 0, DevSceneCommand.STANDS_Z + 8.5, 180, 0);
			})));
		for (int i = 0; i < HAND_SHOTS.length; i++) {
			int n = i;
			steps.add(new Step(10, mc -> hold(mc, n)));
			steps.add(new Step(SETTLE, mc -> shot(mc, HAND_SHOTS[n])));
		}
		steps.addAll(List.of(
			new Step(5, mc -> {
				mc.options.hideGui = !mc.options.hideGui;
				pose(mc, "spectator", DevSceneCommand.FRAMES_X + 4, 0, DevSceneCommand.FRAMES_Z + 4.5, 180, 28);
			}),
			new Step(SETTLE, mc -> shot(mc, "frames.png")),
			new Step(5, mc -> pose(mc, "spectator", DevSceneCommand.FRAMES_X - 1.5, 0, DevSceneCommand.FRAMES_Z + 1.5, -90, 28)),
			new Step(SETTLE, mc -> shot(mc, "frames_side.png")),
			new Step(5, mc -> {
				pose(mc, "spectator", 0.15, 0, 9.5, 180, 34);
				pinDrops(mc);
			}),
			new Step(SETTLE, mc -> shot(mc, "dropped.png")),
			// 40 ticks (assumed) for a shader pack's temporal filters after the time jump.
			new Step(5, mc -> {
				mc.setScreen(null);
				pose(mc, "spectator", 8.5, 0, DevSceneCommand.STANDS_Z + 10.5, 180, 5);
				command(mc, "time set 18000");
			}),
			new Step(40, mc -> { }),
			new Step(SETTLE, mc -> shot(mc, "night_world.png")),
			new Step(5, mc -> pose(mc, "spectator", 20.5, 0, DevSceneCommand.STANDS_Z + 8.5, 180, 5)),
			new Step(SETTLE, mc -> shot(mc, "night_extra.png")),
			new Step(5, mc -> pose(mc, "spectator", 16.5, 0, DevSceneCommand.STANDS_Z + 2.5, 180, 10)),
			new Step(SETTLE, mc -> shot(mc, "night_voided_close.png")),
			// Voided on both sides of the view, at rest and then sprinting (a wider view than the FOV setting).
			new Step(5, mc -> pose(mc, "spectator", 19.5, 0, DevSceneCommand.STANDS_Z + 3.5, 180, 10)),
			new Step(SETTLE, mc -> shot(mc, "night_walk_voided.png")),
			new Step(5, mc -> sprinting = true),
			new Step(SETTLE, mc -> shot(mc, "night_sprint_voided.png")),
			new Step(5, mc -> sprinting = false),
			new Step(5, mc -> closeUp(mc, GLOW_X)),
			new Step(SETTLE, mc -> shot(mc, "night_glow.png")),
			new Step(5, mc -> command(mc, "time set 6000")),
			new Step(5, mc -> mc.setScreen(new ConfigScreen(new TitleScreen()))),
			new Step(SETTLE, mc -> shot(mc, "config.png")),
			// The filled mortar, HUD on: what a tooltip mod (dev -Pjade / -Pwthit) shows for it.
			new Step(5, mc -> {
				mc.setScreen(null);
				mc.options.hideGui = !mc.options.hideGui;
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
			mc.setScreen(journal);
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
			face(drawn);
			drawn.setId(9200);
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
			// Stands by x: the drawn one, untrimmed, vanilla, the seven styles (2..8 -> 3..9), glow, Voided gem and anchored.
			hands.add(new ItemStack[] {chest(stands, 0), chest(stands, 9)});
			hands.add(new ItemStack[] {chest(stands, 3), stands.get(10).getItemBySlot(EquipmentSlot.HEAD).copy()});
			hands.add(new ItemStack[] {frames.get(7).getItem().copy(), frames.get(2).getItem().copy()});
			// Armor icons in floor frames, a row south of the dusts.
			int[] framed = {0, 3, 4, 5, 6, 7, 8, 9};
			for (int i = 0; i < framed.length; i++) {
				ItemFrame frame = new ItemFrame(level, at.offset(DevSceneCommand.FRAMES_X + i, 0, DevSceneCommand.FRAMES_Z + 1), Direction.UP);
				frame.setId(9300 + i);
				frame.setItem(chest(stands, framed[i]), false);
				level.addFreshEntity(frame);
			}
			ItemStack[] dropped = {chest(stands, 0), chest(stands, 3), chest(stands, 9),
				stands.get(10).getItemBySlot(EquipmentSlot.HEAD).copy(), frames.get(2).getItem().copy(), frames.get(7).getItem().copy()};
			for (int i = 0; i < dropped.length; i++) {
				ItemEntity item = new ItemEntity(level, at.getX() - 1.6 + 0.7 * i, at.getY() + 0.1, at.getZ() + 7.5, dropped[i], 0, 0, 0);
				item.setId(DROP_ID + i);
				item.setNoGravity(true);
				item.setNeverPickUp();
				level.addFreshEntity(item);
			}
			TrimsGalore.LOGGER.info("Scene capture: {} stands and {} frames into the inventory", stands.size(), frames.size());
		});
	}

	private static ItemStack chest(List<ArmorStand> stands, int index) {
		return stands.get(index).getItemBySlot(EquipmentSlot.CHEST).copy();
	}

	/** South, head and body too: a new living entity starts at a random yaw. */
	private static void face(ArmorStand stand) {
		stand.setYRot(0);
		stand.setYHeadRot(0);
		stand.setYBodyRot(0);
	}

	/** Server side: puts hand shot {@code index}'s stacks into the first hotbar slot and the off hand. */
	private void hold(Minecraft mc, int index) {
		if (hands.size() <= index) {
			fail(mc, "No stacks for hand shot " + index);
			return;
		}
		mc.player.getInventory().setSelectedSlot(0);
		var server = mc.getSingleplayerServer();
		server.execute(() -> {
			var player = server.getPlayerList().getPlayers().getFirst();
			player.getInventory().setItem(0, hands.get(index)[0].copy());
			player.setItemInHand(InteractionHand.OFF_HAND, hands.get(index)[1].copy());
		});
	}

	/** Dropped items spin by their tick count plus a random phase: both fixed, so every run shows the same angles. */
	private void pinDrops(Minecraft mc) {
		int pinned = 0;
		try {
			var bob = ItemEntity.class.getDeclaredField("bobOffs");
			bob.setAccessible(true);
			for (Entity entity : mc.level.entitiesForRendering()) {
				if (entity instanceof ItemEntity item) {
					bob.setFloat(item, (item.getId() - DROP_ID) * 0.7f);
					item.tickCount = 0;
					pinned++;
				}
			}
		} catch (ReflectiveOperationException e) {
			fail(mc, "Cannot pin the dropped items: " + e);
			return;
		}
		if (pinned != 6) {
			fail(mc, "Expected 6 dropped items, found " + pinned);
		}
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
		Screen screen = mc.screen;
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

	private void expect(Minecraft mc, Class<? extends Screen> type) {
		if (!type.isInstance(mc.screen)) {
			fail(mc, "Expected " + type.getSimpleName() + ", open: " + mc.screen);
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
		neverGrabMouse(mc);
		parkCursor(mc);
		if (sprinting && mc.player != null) {
			mc.player.setSprinting(true); // the game stops it again each tick without a forward key
		}
		if (mc.screen instanceof PauseScreen) {
			TrimsGalore.LOGGER.warn("Scene capture: closing a pause screen (it stops the world, so no tick would pass)");
			mc.setScreen(null);
		}
		if (mc.getWindow().isIconified() != minimized) {
			minimized = !minimized;
			TrimsGalore.LOGGER.warn("Scene capture: window {}", minimized ? "minimized, waiting" : "back");
		}
		if (minimized) {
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

	/** An automated client must not lock the user's mouse: grabbing asks whether the window is active. */
	private static void neverGrabMouse(Minecraft mc) {
		mc.options.pauseOnLostFocus = false; // never active, so it must not stop at the pause menu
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
			new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.NORMAL, true,
				new GameRules(FeatureFlags.DEFAULT_FLAGS), WorldDataConfiguration.DEFAULT),
			new WorldOptions(0L, false, false), DevSceneCapture::sandWorld, new TitleScreen());
	}

	/**
	 * The later versions' test world, which this one lacks: a desert superflat with its surface at y 4, so the ground,
	 * sky and clouds of the shots match theirs.
	 */
	private static WorldDimensions sandWorld(HolderLookup.Provider registries) {
		var biomes = registries.lookupOrThrow(Registries.BIOME);
		var settings = FlatLevelGeneratorSettings.getDefault(biomes, registries.lookupOrThrow(Registries.STRUCTURE_SET),
			registries.lookupOrThrow(Registries.PLACED_FEATURE)).withBiomeAndLayers(
			List.of(new FlatLayerInfo(1, Blocks.BEDROCK), new FlatLayerInfo(67, Blocks.SANDSTONE)),
			Optional.of(HolderSet.direct()), biomes.getOrThrow(Biomes.DESERT));
		return WorldPresets.createFlatWorldDimensions(registries).replaceOverworldGenerator(registries, new FlatLevelSource(settings));
	}

	private void buildScene(Minecraft mc) {
		mc.options.fov().set(70);
		mc.options.guiScale().set(2);
		mc.resizeDisplay();
		if (!mc.options.hideGui) {
			mc.options.hideGui = !mc.options.hideGui;
		}
		origin = mc.player.blockPosition();
		command(mc, "gamerule send_command_feedback false"); // no chat in the HUD shots
		command(mc, "gamerule show_advancement_messages false");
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
		mc.getToastManager().clear();
		writing.incrementAndGet();
		Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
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
