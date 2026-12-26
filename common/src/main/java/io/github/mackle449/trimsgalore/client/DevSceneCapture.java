package io.github.mackle449.trimsgalore.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.station.TrimmingStationMenu;
import io.github.mackle449.trimsgalore.journal.Journal;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.client.station.TrimmingStationScreen;
import io.github.mackle449.trimsgalore.client.journal.JournalScreen;
import io.github.mackle449.trimsgalore.client.config.ConfigScreen;
import io.github.mackle449.trimsgalore.client.render.IrisCompat;
import io.github.mackle449.trimsgalore.client.tuner.DustTunerScreen;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import io.github.mackle449.trimsgalore.client.render.echoing.EchoingTrims;
import io.github.mackle449.trimsgalore.command.DevSceneCommand;
import io.github.mackle449.trimsgalore.platform.ClientServices;
import io.github.mackle449.trimsgalore.platform.Services;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Locale;
import java.util.Map;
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
import net.minecraft.world.item.armortrim.TrimMaterials;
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
 * Last, the station ({@code station*.png}), the journal ({@code journal_*.png}, one {@code journal_pNN} per
 * spread) and {@code grindstone*.png}. Then the compat shots: the mortar with the HUD on ({@code mortar_hud.png}, what a
 * tooltip mod shows), with LambDynamicLights a glow-trimmed and a plain stand at midnight ({@code ldl_night.png}), and
 * whatever {@link #EXTRA_SHOTS} the viewer plugins added. {@code trimsgalore.extraShotsOnly} skips everything before them.
 * Voided's shots come with {@code lit}: {@code lit_sprint}, {@code lit_hand_voided}, {@code lit_dropped},
 * {@code lit_tuner} and {@code lit_station}.
 *
 * <p>When {@code trimsgalore.shaderpack} also names a zip (dev {@code -Pshaders}), the run installs it, turns it on
 * through Iris's API (by reflection; Oculus on Forge) and shoots only the {@code lit} scene, under the pack, then
 * {@code pack_*.png} across a pack toggle, a resource reload and a window resize.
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

	/** Extra shots after the scene's, by file name: each action opens a screen. Filled by optional integrations (JEI). */
	public static final Map<String, Consumer<Minecraft>> EXTRA_SHOTS = new LinkedHashMap<>();

	private final Path dir;
	private final List<Step> steps = new ArrayList<>();
	private boolean worldRequested;
	private BlockPos origin;
	private int step;
	private int wait;
	/** Held sprinting: the player's own tick ends a sprint nobody is pressing forward in. */
	private boolean sprinting;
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
			packChangeShots();
			return;
		}
		// Spawn chunks render first.
		steps.add(new Step(100, this::setUp));
		if (!Boolean.getBoolean("trimsgalore.extraShotsOnly")) {
			sceneSteps();
		}
		compatShots();
	}

	private void sceneSteps() {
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

	/** What the optional mods add to the world (see the class comment); the viewers' pages follow, from {@link #EXTRA_SHOTS}. */
	private void compatShots() {
		window(1280, 720);
		steps.add(new Step(5, mc -> {
			StyleRenderer.overrideClock(CLOCK);
			mc.options.glintSpeed().set(0.0);
			mc.options.guiScale().set(2);
			mc.resizeDisplay();
			pose(mc, 0.5, 0.5);
			command(mc, "gamemode creative");
			command(mc, "clear @s");
			command(mc, "trimsgalore dev_scene");
		}));
		steps.add(new Step(20, mc -> {
			mc.options.hideGui = false;
			BlockPos pos = origin.offset(DevSceneCommand.MORTAR);
			// The 1.21.1 shot was taken in flight with FOV effects on: 70 x 1.1.
			mc.options.fov().set(77);
			pose(mc, DevSceneCommand.MORTAR.getX() + 0.5, 0, DevSceneCommand.MORTAR.getZ() + 2.0, 43);
			// A full mortar, part ground: eight items in the bowl (sunk) and the pestle.
			String[] ids = {"redstone", "gold_ingot", "emerald", "lapis_lazuli", "amethyst_shard", "diamond", "glow_ink_sac", "iron_ingot"};
			StringBuilder items = new StringBuilder();
			for (int i = 0; i < ids.length; i++) {
				items.append(i == 0 ? "" : ",").append("{Slot:").append(i).append("b,id:\"minecraft:").append(ids[i]).append("\",Count:1b}");
			}
			command(mc, "data merge block " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " {Items:[" + items + "],progress:5}");
		}));
		steps.add(new Step(SETTLE, mc -> shot(mc, "mortar_hud.png")));
		steps.add(new Step(5, mc -> {
			mc.options.hideGui = true;
			mc.options.fov().set(70);
			// The viewers open their pages over the survival inventory.
			command(mc, "gamemode survival");
		}));
		if (Services.PLATFORM.isModLoaded("lambdynlights")) {
			nightShot();
		}
	}

	/** On open grass at midnight: a glow-trimmed stand (left) and the same trim without glow, 8 blocks apart. */
	private void nightShot() {
		steps.add(new Step(5, mc -> {
			command(mc, "time set midnight");
			command(mc, "gamemode spectator");
			for (int i = 0; i < 2; i++) {
				String trim = "tag:{\"trimsgalore:trim\":{pattern:\"minecraft:silence\",palette:\"minecraft:trim/gold\""
					+ (i == 0 ? ",glow:1b" : "") + "}}";
				StringBuilder armor = new StringBuilder();
				for (String piece : new String[] {"boots", "leggings", "chestplate", "helmet"}) {
					armor.append(armor.length() == 0 ? "" : ",").append("{id:\"minecraft:iron_").append(piece).append("\",Count:1b,")
						.append(trim).append('}');
				}
				command(mc, String.format(Locale.ROOT, "summon minecraft:armor_stand %d %d %d {NoGravity:1b,ArmorItems:[%s]}",
					origin.getX() + 8 * i, origin.getY(), origin.getZ() + 30, armor));
			}
			pose(mc, 4.5, 4, 40, 25);
		}));
		// The light reaches the chunk meshes some ticks after the entity.
		steps.add(new Step(2 * SETTLE, mc -> shot(mc, "ldl_night.png")));
		steps.add(new Step(5, mc -> {
			command(mc, "time set 6000");
			command(mc, "gamemode survival");
		}));
	}

	/** REI's and EMI's shots of the mortar tab: {@code open} shows its first page, scrolling turns pages. Each twice. */
	// shortcut: REI ignores these scrolls, so its pages all repeat p1; click REI's arrows if a later one is ever needed.
	public static void mortarPages(String viewer, Consumer<Minecraft> open) {
		for (int page = 0; page < 11; page++) {
			int turns = page;
			EXTRA_SHOTS.put(viewer + "_mortar_p" + (page + 1) + ".png", mc -> {
				open.accept(mc);
				for (int i = 0; i < turns; i++) {
					mc.screen.mouseScrolled(mc.getWindow().getGuiScaledWidth() / 2.0, mc.getWindow().getGuiScaledHeight() / 2.0, -1);
				}
			});
			EXTRA_SHOTS.put(viewer + "_mortar_p" + (page + 1) + "_later.png", mc -> { });
		}
	}

	/** The {@code lit} page while sprinting, then it and its items at midnight, then the tuner and station with Voided. */
	private void litShots() {
		// A frame FOV wider than the setting's (sprinting, and flying as a spectator): Voided's stars must not stripe.
		steps.add(new Step(5, mc -> {
			mc.options.fovEffectScale().set(1.0);
			sprinting = true;
		}));
		shots("lit", "lit_sprint", CLOCK, false);
		steps.add(new Step(5, mc -> {
			sprinting = false;
			mc.options.fovEffectScale().set(0.0);
		}));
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
			mc.player.getInventory().selected = 7;
		}));
		steps.add(new Step(SETTLE, mc -> {
			shot(mc, "lit_hand_voided.png");
			mc.options.hideGui = true;
			mc.player.connection.sendCommand("gamemode spectator");
			pose(mc, DevSceneCommand.DROPPED_X + 1, 0.3, DevSceneCommand.STANDS_Z + 2.5, 30);
		}));
		steps.add(new Step(SETTLE, mc -> {
			shot(mc, "lit_dropped.png");
			mc.player.connection.sendCommand("time set 6000");
		}));
		previewShots();
	}

	/** The tuner's 3D view with Voided selected, and the station's with a Voided dust as its preview material. */
	private void previewShots() {
		steps.add(new Step(5, mc -> {
			GuiMemory.clear();
			command(mc, "gamemode creative");
			pose(mc, 0.5, 0.5);
			command(mc, "trimsgalore dev_scene");
			command(mc, "clear @s");
			command(mc, "item replace entity @s hotbar.0 with trimsgalore:blank_trim_template");
			command(mc, "item replace entity @s hotbar.1 with trimsgalore:trimming_dust{\"trimsgalore:dust\":"
				+ "[{material:\"minecraft:diamond\",weight:840}],\"trimsgalore:style\":\"trimsgalore:voided\"}");
			command(mc, "gamemode survival");
			pose(mc, DevSceneCommand.TUNER.getX() + 0.5, 0, DevSceneCommand.TUNER.getZ() + 2.5, 30);
		}));
		steps.add(new Step(20, mc -> use(mc, DevSceneCommand.TUNER)));
		steps.add(new Step(10, mc -> tuner(mc).testSelectStyle("voided")));
		steps.add(new Step(10, DevSceneCapture::toggle3d));
		steps.add(new Step(SETTLE, mc -> {
			shot(mc, "lit_tuner.png");
			mc.player.closeContainer();
			pose(mc, DevSceneCommand.STATION.getX() + 0.5, 0, DevSceneCommand.STATION.getZ() + 2.5, 30);
		}));
		steps.add(new Step(20, mc -> use(mc, DevSceneCommand.STATION)));
		steps.add(new Step(10, mc -> quickMove(mc, TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get())));
		steps.add(new Step(10, DevSceneCapture::loadButton));
		steps.add(new Step(10, mc -> click(mc, stationLeft(mc) + 40, stationTop(mc) + 76, LEFT))); // the first pattern
		steps.add(new Step(10, DevSceneCapture::stationToggle));
		steps.add(new Step(10, mc -> mc.player.closeContainer()));
		steps.add(new Step(10, mc -> {
			// The station reopens as remembered: the same view, now previewing the Voided dust.
			GuiMemory.Station last = GuiMemory.station().orElseThrow();
			GuiMemory.rememberStation(new GuiMemory.Station(last.editor(), last.name(), true, false,
				Optional.of(new GuiMemory.Preview(TrimMaterials.DIAMOND.location(), mc.player.getInventory().getItem(1),
					"Voided", 0, last.preview().orElseThrow().armor()))));
			use(mc, DevSceneCommand.STATION);
		}));
		steps.add(new Step(10, mc -> quickMove(mc, TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get())));
		steps.add(new Step(SETTLE, mc -> {
			shot(mc, "lit_station.png");
			mc.player.closeContainer();
			GuiMemory.clear();
		}));
	}

	/**
	 * Under a pack: the {@code lit} page after the pack is turned off and on again, after a resource reload (F3+T) and after
	 * a window resize, each through {@code VoidedStarTargets}' own release and rebuild.
	 */
	private void packChangeShots() {
		shots("lit", "pack_start", CLOCK, false);
		steps.add(new Step(5, mc -> setShaders(mc, false)));
		steps.add(new Step(SETTLE, mc -> shot(mc, "pack_off.png")));
		steps.add(new Step(5, mc -> setShaders(mc, true)));
		steps.add(new Step(200, this::checkPack));
		steps.add(new Step(SETTLE, mc -> shot(mc, "pack_on.png")));
		steps.add(new Step(5, Minecraft::reloadResourcePacks));
		steps.add(new Step(200, mc -> check(mc, mc.getOverlay() == null, "the reload is still running")));
		steps.add(new Step(SETTLE, mc -> shot(mc, "pack_reload.png")));
		window(960, 540);
		steps.add(new Step(SETTLE, mc -> shot(mc, "pack_resized.png")));
		window(1280, 720);
	}

	/** Iris's shaders on or off, by its API. */
	private void setShaders(Minecraft mc, boolean on) {
		try {
			Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			Object apiConfig = api.getMethod("getConfig").invoke(api.getMethod("getInstance").invoke(null));
			Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig")
				.getMethod("setShadersEnabledAndApply", boolean.class).invoke(apiConfig, on);
		} catch (ReflectiveOperationException | RuntimeException e) {
			fail(mc, "Could not turn shaders " + (on ? "on: " : "off: ") + e);
		}
	}

	/** Copies the pack into {@code shaderpacks/} and enables it through Iris. */
	private void installPack(Minecraft mc, Path source) {
		try {
			Path target = mc.gameDirectory.toPath().resolve("shaderpacks").resolve(source.getFileName());
			Files.createDirectories(target.getParent());
			Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
			Object config = Class.forName("net.irisshaders.iris.Iris").getMethod("getIrisConfig").invoke(null);
			config.getClass().getMethod("setShaderPackName", String.class).invoke(config, target.getFileName().toString());
			setShaders(mc, true);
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
		bookShots();
	}

	// ---- station, journal, grindstone hint ----------------------------------------------------------------------

	private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT, RIGHT = InputConstants.MOUSE_BUTTON_RIGHT;
	/** More than the journal has spreads; each one is shot, so wrapping compares page by page. */
	private static final int MAX_SPREADS = 60;
	/** The user's clipboard, put back after the share code round trip. */
	private String clipboard = "";

	private void bookShots() {
		window(1280, 720);
		steps.add(new Step(5, mc -> {
			GuiMemory.clear();
			command(mc, "gamemode creative");
			pose(mc, DevSceneCommand.STATION.getX() + 0.5, 0, DevSceneCommand.STATION.getZ() + 2.5, 30);
			command(mc, "clear @s");
			String[] items = {"trimsgalore:blank_trim_template", "minecraft:iron_chestplate", "minecraft:redstone 37", MIXED_DUST,
				"trimsgalore:trimming_journal"};
			for (int i = 0; i < items.length; i++) {
				command(mc, "item replace entity @s hotbar." + i + " with " + items[i]);
			}
			command(mc, "gamemode survival");
		}));
		stationShots();
		journalShots();
		grindstoneShots();
	}

	/** Empty, a pattern loaded and drawn on, the 3D view and its picker, the smallest window, drawn trims off; then Write. */
	private void stationShots() {
		steps.add(new Step(20, mc -> use(mc, DevSceneCommand.STATION)));
		steps.add(new Step(SETTLE, mc -> shot(mc, "station.png")));
		steps.add(new Step(5, mc -> quickMove(mc, TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get())));
		steps.add(new Step(10, DevSceneCapture::loadButton));
		steps.add(new Step(SETTLE, mc -> shot(mc, "station_load.png")));
		steps.add(new Step(5, mc -> click(mc, stationLeft(mc) + 40, stationTop(mc) + 76, LEFT))); // the first pattern
		steps.add(new Step(5, mc -> click(mc, stationLeft(mc) + 76, stationTop(mc) + 27, LEFT))); // the chest tab
		steps.add(new Step(5, DevSceneCapture::draw));
		steps.add(new Step(SETTLE, mc -> shot(mc, "station_drawn.png")));
		steps.add(new Step(5, mc -> {
			stationToggle(mc);
			cursor = station(mc).netCellCenter(1, 23, 24); // the outline on the model
		}));
		steps.add(new Step(SETTLE, mc -> shot(mc, "station_3d.png")));
		// The material picker over the panel and the slot items, with an entry's tooltip over it.
		steps.add(new Step(5, mc -> {
			cursor = OFF_SCREEN;
			int width = mc.getWindow().getGuiScaledWidth();
			int[] box = ViewerLayout.cornerBox(ViewerLayout.panelWidth(width, 304), true);
			click(mc, ViewerLayout.panelX(width, stationLeft(mc), 304) + box[0] + 9, stationTop(mc) + box[1] + 9, LEFT);
		}));
		steps.add(new Step(5, mc -> cursor = station(mc).pickerCellCenter(1)));
		steps.add(new Step(20, mc -> shot(mc, "station_picker.png")));
		steps.add(new Step(5, mc -> {
			cursor = OFF_SCREEN;
			mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
		}));
		stationSlotUnderMouse();
		steps.add(new Step(10, mc -> cursor = stationSlot(mc, Items.REDSTONE)));
		steps.add(new Step(10, mc -> shot(mc, "station_3d_hover.png")));
		steps.add(new Step(5, mc -> cursor = OFF_SCREEN));
		window(640, 480);
		stationSlotUnderMouse();
		steps.add(new Step(SETTLE, mc -> shot(mc, "small_station_3d.png")));
		steps.add(new Step(5, DevSceneCapture::stationToggle));
		stationSlotUnderMouse();
		steps.add(new Step(SETTLE, mc -> shot(mc, "small_station.png")));
		steps.add(new Step(5, DevSceneCapture::loadButton));
		steps.add(new Step(SETTLE, mc -> shot(mc, "small_station_load.png")));
		steps.add(new Step(5, DevSceneCapture::loadButton));
		window(1280, 720);
		steps.add(new Step(5, mc -> TrimsGaloreConfig.setSynced(false, true, true, true, false)));
		steps.add(new Step(SETTLE, mc -> shot(mc, "station_off.png")));
		steps.add(new Step(5, mc -> TrimsGaloreConfig.setSynced(false, true, true, true, true)));
		steps.add(new Step(5, mc -> click(mc, stationLeft(mc) + 256, stationTop(mc) + 125, LEFT))); // Write
		steps.add(new Step(20, mc -> mc.gameMode.handleInventoryMouseClick(station(mc).getMenu().containerId,
			TrimmingStationMenu.OUTPUT_SLOT, 40, ClickType.SWAP, mc.player)));
		steps.add(new Step(20, mc -> {
			check(mc, mc.player.getOffhandItem().is(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get()), "the station wrote no template");
			mc.player.closeContainer();
		}));
	}

	/** Opened by the item; the template and two dusts saved through its button, every spread, a saved dust's share code. */
	private void journalShots() {
		String dust = "item replace entity @s weapon.offhand with trimsgalore:trimming_dust{\"trimsgalore:dust\":[{material:\"minecraft:";
		steps.add(new Step(5, mc -> mc.player.getInventory().selected = 4));
		steps.add(new Step(5, mc -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND)));
		steps.add(new Step(20, mc -> journal(mc).pressSave()));
		steps.add(new Step(10, mc -> command(mc, dust + "gold\",weight:420},{material:\"minecraft:diamond\",weight:420}]}")));
		steps.add(new Step(10, mc -> journal(mc).pressSave()));
		steps.add(new Step(10, mc -> command(mc,
			dust + "amethyst\",weight:840}],\"trimsgalore:style\":\"trimsgalore:pulsing\"}")));
		steps.add(new Step(10, mc -> journal(mc).pressSave()));
		steps.add(new Step(20, mc -> {
			check(mc, Journal.data(mc.player).size() == 2 && Journal.data(mc.player).designs().size() == 1, "the journal saved "
				+ Journal.data(mc.player).size() + " dusts and " + Journal.data(mc.player).designs().size() + " designs");
			journal(mc).goHome();
		}));
		steps.add(new Step(SETTLE, mc -> shot(mc, "journal_contents.png")));
		for (int i = 1; i < MAX_SPREADS; i++) {
			int spread = i;
			steps.add(new Step(1, mc -> {
				if (spread < journal(mc).spreads()) {
					journal(mc).goSpread(spread);
				}
			}));
			steps.add(new Step(5, mc -> {
				if (spread < journal(mc).spreads()) {
					TrimsGalore.LOGGER.info("Scene capture: journal spread {} is {}", spread, journal(mc).view());
					shot(mc, String.format(Locale.ROOT, "journal_p%02d.png", spread));
				}
			}));
		}
		steps.add(new Step(5, mc -> journal(mc).goDusts()));
		steps.add(new Step(SETTLE, mc -> shot(mc, "journal_dusts.png")));
		steps.add(new Step(5, mc -> journal(mc).openEntry(1)));
		steps.add(new Step(10, mc -> {
			clipboard = mc.keyboardHandler.getClipboard();
			page(mc, 200, 134); // Copy code
		}));
		steps.add(new Step(10, mc -> shot(mc, "journal_entry.png")));
		// Rename, delete and paste the copied code back.
		steps.add(new Step(5, mc -> {
			page(mc, 176, 28);
			mc.screen.charTyped('!', 0);
			mc.screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
		}));
		steps.add(new Step(20, mc -> {
			check(mc, Journal.data(mc.player).entries().get(1).name().endsWith("!"), "rename did nothing");
			page(mc, 176, 42); // Delete
		}));
		steps.add(new Step(20, mc -> {
			check(mc, Journal.data(mc.player).size() == 1, "delete did nothing");
			journal(mc).goDusts();
			journal(mc).pressPaste();
		}));
		steps.add(new Step(20, mc -> {
			check(mc, Journal.data(mc.player).size() == 2, "paste saved nothing");
			shot(mc, "journal_pasted.png");
			if (!clipboard.isEmpty()) {
				mc.keyboardHandler.setClipboard(clipboard);
			}
		}));
		steps.add(new Step(5, mc -> journal(mc).goDesigns()));
		steps.add(new Step(SETTLE, mc -> shot(mc, "journal_designs.png")));
		steps.add(new Step(5, mc -> journal(mc).openDesign(0)));
		steps.add(new Step(SETTLE, mc -> shot(mc, "journal_design.png")));
		window(640, 480);
		steps.add(new Step(5, mc -> journal(mc).goHome()));
		steps.add(new Step(SETTLE, mc -> shot(mc, "small_journal.png")));
		window(1280, 720);
		// GUI scale 1 gives the book its scale 2.
		steps.add(new Step(5, mc -> {
			mc.options.guiScale().set(1);
			mc.resizeDisplay();
			journal(mc).goHome();
		}));
		steps.add(new Step(SETTLE, mc -> shot(mc, "journal_large.png")));
		steps.add(new Step(5, mc -> {
			mc.options.guiScale().set(2);
			mc.resizeDisplay();
			mc.setScreen(null);
			mc.player.getInventory().selected = 8;
			command(mc, "item replace entity @s weapon.offhand with trimsgalore:trimming_journal");
		}));
		steps.add(new Step(20, mc -> {
			mc.gameMode.useItem(mc.player, InteractionHand.OFF_HAND);
			check(mc, mc.screen instanceof JournalScreen, "the journal in the off hand did not open");
			mc.setScreen(null);
		}));
	}

	/** A trimmed chestplate, then a written template, in a grindstone, for the hint. */
	private void grindstoneShots() {
		BlockPos at = DevSceneCommand.STATION.offset(4, 0, 0);
		steps.add(new Step(5, mc -> {
			BlockPos pos = origin.offset(at);
			command(mc, "setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " minecraft:grindstone[face=floor]");
			command(mc, "clear @s minecraft:iron_chestplate");
			command(mc, "item replace entity @s hotbar.5 with minecraft:iron_chestplate{Trim:{pattern:\"minecraft:coast\",material:\"minecraft:gold\"}}");
			// The station wrote a design template: back into the off hand for the second shot.
			command(mc, "item replace entity @s weapon.offhand with trimsgalore:written_trim_template{\"trimsgalore:design\":"
				+ "{name:\"Pin\",cells:\"eNpjYBgFo2AwAEEgGA2FUTAKRsEooBcAAHsBAEU=\"}}");
			pose(mc, at.getX() + 0.5, 0, at.getZ() + 2.5, 30);
		}));
		steps.add(new Step(20, mc -> use(mc, at)));
		steps.add(new Step(20, mc -> quickMove(mc, Items.IRON_CHESTPLATE)));
		steps.add(new Step(SETTLE, mc -> shot(mc, "grindstone.png")));
		steps.add(new Step(5, mc -> quickMove(mc, Items.IRON_CHESTPLATE)));
		steps.add(new Step(10, mc -> mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, 0, 40,
			ClickType.SWAP, mc.player)));
		steps.add(new Step(SETTLE, mc -> shot(mc, "grindstone_template.png")));
		steps.add(new Step(5, mc -> mc.player.closeContainer()));
	}

	private static TrimmingStationScreen station(Minecraft mc) {
		return (TrimmingStationScreen) mc.screen;
	}

	private static JournalScreen journal(Minecraft mc) {
		return (JournalScreen) mc.screen;
	}

	/** The station GUI's corner, which moves when its 3D panel opens. */
	private static int stationLeft(Minecraft mc) {
		return station(mc).netRect()[0] - 8;
	}

	private static int stationTop(Minecraft mc) {
		return station(mc).netRect()[1] - 38;
	}

	private static void loadButton(Minecraft mc) {
		click(mc, stationLeft(mc) + 256, stationTop(mc) + 27, LEFT);
	}

	/** The station's 3D toggle; with the panel over the GUI, the panel's own Close button. */
	private static void stationToggle(Minecraft mc) {
		int width = mc.getWindow().getGuiScaledWidth();
		int left = stationLeft(mc);
		int panelX = ViewerLayout.panelX(width, left, 304);
		boolean open = station(mc).viewerOpen();
		if (open && ViewerLayout.overlays(panelX, left, 304)) {
			int[] row = ViewerLayout.buttonRow(ViewerLayout.panelWidth(width, 304), true);
			click(mc, panelX + row[4] + 2, stationTop(mc) + ViewerLayout.RESET_Y + 6, LEFT);
		} else {
			click(mc, left + ViewerLayout.toggleX(304) + 10, stationTop(mc) + ViewerLayout.TOGGLE_Y + 6, LEFT);
		}
	}

	/** A pencil stroke, an erased one and a pinned one on the chest's front, through the screen's mouse handlers. */
	private static void draw(Minecraft mc) {
		TrimmingStationScreen screen = station(mc);
		stroke(screen, LEFT, screen.netCellCenter(1, 20, 20), screen.netCellCenter(1, 27, 27));
		stroke(screen, RIGHT, screen.netCellCenter(1, 20, 27), screen.netCellCenter(1, 27, 20));
		double[] swatch = screen.swatchCenter(7);
		click(mc, swatch[0], swatch[1], LEFT);
		stroke(screen, LEFT, screen.netCellCenter(1, 20, 30), screen.netCellCenter(1, 27, 30));
	}

	private static void stroke(TrimmingStationScreen screen, int button, double[] from, double[] to) {
		screen.mouseClicked(from[0], from[1], button);
		screen.mouseDragged(to[0], to[1], button, to[0] - from[0], to[1] - from[1]);
		screen.mouseReleased(to[0], to[1], button);
	}

	private static double[] stationSlot(Minecraft mc, Item item) {
		for (Slot slot : station(mc).getMenu().slots) {
			if (slot.getItem().is(item)) {
				return new double[] {stationLeft(mc) + slot.x + 8, stationTop(mc) + slot.y + 8};
			}
		}
		throw new IllegalStateException("Scene capture: no " + item + " in the station's slots");
	}

	/** Picks the chestplate up by clicking where its slot should be drawn, then puts it back. */
	private void stationSlotUnderMouse() {
		steps.add(new Step(10, mc -> {
			double[] at = stationSlot(mc, Items.IRON_CHESTPLATE);
			click(mc, at[0], at[1], LEFT);
			check(mc, station(mc).getMenu().getCarried().is(Items.IRON_CHESTPLATE),
				"station slot not under the mouse, GUI width " + mc.getWindow().getGuiScaledWidth());
			cursor = at;
		}));
		// Over 250 ms later, so it is no double click.
		steps.add(new Step(10, mc -> {
			click(mc, cursor[0], cursor[1], LEFT);
			cursor = OFF_SCREEN;
			check(mc, station(mc).getMenu().getCarried().isEmpty(), "could not put the chestplate back");
		}));
	}

	/** Clicks the journal at ({@code x}, {@code y}) in book units. */
	private static void page(Minecraft mc, int x, int y) {
		double[] at = journal(mc).screenPos(x, y);
		click(mc, at[0], at[1], LEFT);
	}

	private static void click(Minecraft mc, double x, double y, int button) {
		mc.screen.mouseClicked(x, y, button);
		mc.screen.mouseReleased(x, y, button);
	}

	private static void command(Minecraft mc, String command) {
		mc.player.connection.sendCommand(command);
	}

	/** Shift-clicks the first {@code item} of the open menu. */
	private static void quickMove(Minecraft mc, Item item) {
		var menu = mc.player.containerMenu;
		for (Slot slot : menu.slots) {
			if (slot.getItem().is(item)) {
				mc.gameMode.handleInventoryMouseClick(menu.containerId, slot.index, 0, ClickType.QUICK_MOVE, mc.player);
				return;
			}
		}
		throw new IllegalStateException("Scene capture: no " + item + " to move");
	}

	private void check(Minecraft mc, boolean ok, String why) {
		if (!ok) {
			fail(mc, why);
		}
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
		if (sprinting) {
			mc.player.setSprinting(true);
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
