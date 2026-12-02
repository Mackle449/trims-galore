package io.github.mackle449.trimsgalore.client.station;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.mackle449.trimsgalore.client.GuiMemory;
import io.github.mackle449.trimsgalore.client.PreviewStand;
import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.client.render.design.DesignShader;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.journal.Journal;
import io.github.mackle449.trimsgalore.journal.JournalData;
import io.github.mackle449.trimsgalore.station.TrimmingStationMenu;
import io.github.mackle449.trimsgalore.station.WriteDesignPayload;
import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.CoalMaterial;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.PieceRegions.Region;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;

/**
 * The trimming station's flat editor. All editing state lives in {@link DesignEditor}; this class lays the current
 * piece's {@link Region}s out as a net at their sheet positions, turns mouse input into paints, shows a live shaded
 * preview ({@link DesignShader} + a preview material's palette, never stored) and sends the Write packet.
 *
 * <p>Layout (screen-relative, {@link #imageWidth} x {@link #imageHeight}): piece tabs and name field on top, the net
 * under them on the left ({@link #NET_X}, {@link #NET_Y}), the shade picker and undo row below it, and on the right
 * the preview, material button, the menu's input and output slots, the Write button, the status line and, in the
 * free column beside the inventory, the controls help. Left mouse draws, right mouse erases, dragging paints.
 * The net and the preview are both colored with the preview material's palette and drawn over a vanilla armor sheet (the {@link #ARMORS} button picks which), so the
 * player sees the armor they are drawing on; the sheet is read from the client's resources, never shipped.
 *
 * <p>A written template appearing in the input slot loads its design into the editor (loading consumes nothing); Write
 * is enabled only with a blank or written template in the input (a written one is rewritten), an empty output and a
 * drawing the server would accept.
 *
 * <p>The load popup lists the journal's saved designs, then every registered trim pattern ({@link VanillaDesigns});
 * loading replaces only the ticked pieces and consumes nothing.
 *
 * <p>"3D: On" opens a panel to the right of the GUI ({@link StationViewer}): an armor stand wearing only the selected
 * tab's piece of the selected armor with its part of the unsaved design (preview material palette, never stored or
 * sent), and the texel under the net's hover cell outlined on the model. The GUI moves left so both fit; a window too narrow lays the panel over
 * the screen's right edge instead. Panel clicks never reach the net or the slots.
 */
public class TrimmingStationScreen extends AbstractContainerScreen<TrimmingStationMenu> {
	private static final int WIDTH = 304;
	private static final int HEIGHT = 240;

	private static final int NET_X = 8;
	private static final int NET_Y = 38;
	private static final int NET_W = 200;
	private static final int NET_H = 80;
	private static final int NET_SCALE = 5;

	private static final int PREVIEW_X = 216;
	private static final int PREVIEW_Y = 38;
	private static final int PREVIEW_W = 80;
	private static final int PREVIEW_H = 38;
	private static final int PREVIEW_SCALE = 2;

	/** Top of the controls help: right column below the status line (whose longest text wraps to 4 lines). */
	private static final int HELP_Y = 184;

	private static final int SWATCH_X = 80;
	private static final int SWATCH_Y = 121;
	private static final int SWATCH_SIZE = 12;
	private static final int SWATCH_STEP = 14;

	/** The load popup over the net: header, the piece tick boxes, then {@link #POPUP_ROWS} rows of two design buttons. */
	private static final int POPUP_X = 8;
	private static final int POPUP_Y = 36;
	private static final int POPUP_W = 200;
	private static final int POPUP_H = 113;
	private static final int POPUP_TICKS_Y = POPUP_Y + 15;
	private static final int POPUP_LIST_Y = POPUP_Y + 32;
	private static final int POPUP_ROWS = 5;
	private static final int POPUP_BUTTON_W = 94;
	private static final int POPUP_BUTTON_H = 16;

	private static final int PANEL = 0xFFC6C6C6;
	private static final int PANEL_LIGHT = 0xFFFFFFFF;
	private static final int PANEL_DARK = 0xFF555555;
	private static final int WELL = 0xFF2A2A30;
	private static final int CHECKER_A = 0xFF4A4A52;
	private static final int CHECKER_B = 0xFF42424A;
	private static final int PIN_MARK = 0xFFFFAA00;
	private static final int TEXT_DARK = 0xFF404040;
	private static final int TEXT_GRAY = 0xFF606060;

	/** Preview materials (the palette comes from the client's registry, so packs recolor them). */
	private static final List<ResourceKey<TrimMaterial>> PREVIEW_MATERIALS = List.of(
		TrimMaterials.IRON, TrimMaterials.COPPER, TrimMaterials.GOLD, TrimMaterials.DIAMOND, TrimMaterials.EMERALD,
		TrimMaterials.AMETHYST, TrimMaterials.REDSTONE, TrimMaterials.LAPIS, TrimMaterials.QUARTZ, TrimMaterials.NETHERITE,
		TrimMaterials.RESIN, CoalMaterial.KEY);
	private static final String[] PIECE_KEYS = {"head", "chest", "legs", "feet"};
	/** Armor sheets shown under the drawing: the equipment textures (layer 1) and leggings (layer 2). */
	private static final List<String> ARMORS = DesignEditor.ARMORS;
	/** Vanilla's undyed leather color, tinting the leather sheet. */
	private static final int LEATHER_TINT = 0xFFA06540;
	private static final int SHEET_W = 64;
	private static final int SHEET_H = 32;

	/** The 3D toggle in the free bottom of the right column. */
	private static final int VIEW_BUTTON_X = 216;
	private static final int VIEW_BUTTON_Y = 224;
	/** The 3D panel: beside the GUI ({@link #PANEL_GAP} apart), the view well and the Reset and Walk buttons (panel-relative). */
	private static final int PANEL_W = 160;
	private static final int PANEL_GAP = 4;
	private static final int VIEW_X = 6;
	private static final int VIEW_Y = 6;
	private static final int VIEW_W = 148;
	private static final int VIEW_H = 208;
	private static final int RESET_Y = 220;
	private static final int RESET_W = 48;
	private static final int WALK_W = 64;
	/** The 3D stand's piece by {@link #ARMORS} name (helmet, chestplate, leggings, boots; turtle: helmet only). */
	private static final Map<String, Item[]> ARMOR_SETS = Map.of(
		"iron", new Item[] {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS},
		"chainmail", new Item[] {Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS},
		"copper", new Item[] {Items.COPPER_HELMET, Items.COPPER_CHESTPLATE, Items.COPPER_LEGGINGS, Items.COPPER_BOOTS},
		"gold", new Item[] {Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS},
		"diamond", new Item[] {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS},
		"netherite", new Item[] {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS},
		"leather", new Item[] {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS},
		"turtle", new Item[] {Items.TURTLE_HELMET, null, null, null});

	private final DesignEditor editor = new DesignEditor();
	private final Button[] tabs = new Button[DesignEditor.PIECES.length];
	private Button advancedButton;
	private Button undoButton;
	private Button redoButton;
	private Button clearButton;
	private Button materialButton;
	private Button armorButton;
	private Button writeButton;
	private Button journalButton;
	private Button viewButton;
	/** In the 3D panel; drawn by {@link #drawView}, above the panel (not a renderable). */
	private Button resetButton;
	private Button walkButton;
	private final StationViewer viewer = new StationViewer();
	/** The 3D panel is open (remembered for the session in {@link GuiMemory.Station}). */
	private boolean view3d;
	/** Screen x of the 3D panel (set by {@link #init}). */
	private int panelX;
	private boolean viewDragging;
	private final LoadPopupWidgets.DesignButton[] popupButtons = new LoadPopupWidgets.DesignButton[POPUP_ROWS * 2];
	private final LoadPopupWidgets.TickBox[] tickBoxes = new LoadPopupWidgets.TickBox[DesignEditor.PIECES.length];
	/** The pieces a load replaces: all of them at first, kept while this screen is open. */
	private final Set<EquipmentSlot> loadPieces = EnumSet.copyOf(List.of(DesignEditor.PIECES));
	private boolean popupOpen;
	/** The registered trim patterns in registry order, listed after the saved designs (read when the popup opens). */
	private List<Holder.Reference<TrimPattern>> patterns = List.of();
	/** Rows scrolled off the top of the popup (mouse wheel). */
	private int popupScroll;
	private EditBox nameBox;

	private int materialIndex = 2;
	private int armorIndex;
	private Optional<TrimPalette> palette = Optional.empty();
	private boolean paletteResolved;

	/** Shaded grayscale of each layer (alpha 0 = empty), rebuilt when {@link DesignEditor#version()} changes. */
	private int[] shaded1 = new int[Cells.COUNT];
	private int[] shaded2 = new int[Cells.COUNT];
	private int shadedVersion = -1;
	private boolean designValid;

	/** The design last loaded from a written template in the input (null while the input has none). */
	private TrimDesign loadedFromInput;
	/** The GUI memory is applied once per screen (a resize re-runs init and keeps the live editor). */
	private boolean memoryRestored;

	private int dragButton = -1;
	private double lastMouseX;
	private double lastMouseY;

	public TrimmingStationScreen(TrimmingStationMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, WIDTH, HEIGHT);
		titleLabelX = 8;
		titleLabelY = 6;
		inventoryLabelX = TrimmingStationMenu.INVENTORY_X;
		inventoryLabelY = TrimmingStationMenu.INVENTORY_Y - 10;
		view3d = GuiMemory.station().map(GuiMemory.Station::view3d).orElse(false);
		viewer.setWalking(GuiMemory.station().map(GuiMemory.Station::walk).orElse(false));
	}

	@Override
	protected void init() {
		super.init();
		int total = imageWidth + PANEL_GAP + PANEL_W;
		if (view3d && width >= total) {
			leftPos = (width - total) / 2;
		}
		// Too narrow for both: the panel lies over the screen's right edge (over the GUI if it must).
		panelX = Math.max(0, Math.min(leftPos + imageWidth + PANEL_GAP, width - PANEL_W));
		for (int i = 0; i < tabs.length; i++) {
			EquipmentSlot piece = DesignEditor.PIECES[i];
			tabs[i] = addRenderableWidget(Button.builder(pieceName(PIECE_KEYS[i]),
				b -> {
				editor.setPiece(piece);
				if (!DesignEditor.armorOk(armor(), piece)) {
					armorIndex = 0;
				}
			}).bounds(leftPos + 8 + i * 46, topPos + 20, 44, 14).build());
		}
		nameBox = addRenderableWidget(new EditBox(font, leftPos + 120, topPos + 4, 176, 14, Component.translatable("screen.trimsgalore.station.name")));
		nameBox.setHint(Component.translatable("screen.trimsgalore.station.name"));
		nameBox.setMaxLength(TrimDesign.MAX_NAME_LENGTH);
		nameBox.setValue(editor.name().orElse(""));
		nameBox.setResponder(editor::setName);
		if (!memoryRestored) {
			memoryRestored = true;
			// A written template in the input wins (containerTick loads it); the memory only fills an otherwise empty editor.
			if (!menu.getInput().is(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE)) {
				GuiMemory.station().ifPresent(m -> {
					editor.restore(m.editor());
					nameBox.setValue(m.name());
				});
			}
		}

		advancedButton = addRenderableWidget(Button.builder(Component.empty(), b -> editor.setAdvanced(!editor.advanced()))
			.bounds(leftPos + 8, topPos + 121, 66, 12)
			.tooltip(Tooltip.create(Component.translatable("screen.trimsgalore.station.advanced.tooltip"))).build());
		undoButton = addRenderableWidget(Button.builder(Component.translatable("screen.trimsgalore.station.undo"), b -> editor.undo())
			.bounds(leftPos + 8, topPos + 135, 40, 12).build());
		redoButton = addRenderableWidget(Button.builder(Component.translatable("screen.trimsgalore.station.redo"), b -> editor.redo())
			.bounds(leftPos + 52, topPos + 135, 40, 12).build());
		clearButton = addRenderableWidget(Button.builder(Component.translatable("screen.trimsgalore.station.clear"), b -> editor.clearPiece())
			.bounds(leftPos + 96, topPos + 135, 40, 12).build());
		armorButton = addRenderableWidget(Button.builder(Component.empty(), b -> cycleArmor(1))
			.bounds(leftPos + 140, topPos + 135, 68, 12)
			.tooltip(Tooltip.create(Component.translatable("screen.trimsgalore.station.armor.tooltip"))).build());

		materialButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			materialIndex = (materialIndex + 1) % PREVIEW_MATERIALS.size();
			paletteResolved = false;
		}).bounds(leftPos + PREVIEW_X, topPos + 79, PREVIEW_W, 12).build());
		writeButton = addRenderableWidget(Button.builder(Component.translatable("screen.trimsgalore.station.write"), b -> write())
			.bounds(leftPos + PREVIEW_X, topPos + 118, PREVIEW_W, 14).build());
		journalButton = addRenderableWidget(Button.builder(Component.translatable("screen.trimsgalore.station.journal"), b -> toggleJournal())
			.bounds(leftPos + PREVIEW_X, topPos + 21, PREVIEW_W, 12).build());
		viewButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			view3d = !view3d;
			viewDragging = false;
			rebuildWidgets();
		}).bounds(leftPos + VIEW_BUTTON_X, topPos + VIEW_BUTTON_Y, PREVIEW_W, 12).build());
		resetButton = addWidget(Button.builder(Component.translatable("screen.trimsgalore.station.view3d.reset"), b -> viewer.reset())
			.bounds(panelX + VIEW_X, topPos + RESET_Y, RESET_W, 12).build());
		walkButton = addWidget(Button.builder(Component.empty(), b -> viewer.setWalking(!viewer.walking()))
			.bounds(panelX + VIEW_X + RESET_W + 4, topPos + RESET_Y, WALK_W, 12).build());
		int tickGap = POPUP_W - 8;
		for (String key : PIECE_KEYS) {
			tickGap -= LoadPopupWidgets.TickBox.width(pieceName(key));
		}
		tickGap /= PIECE_KEYS.length - 1;
		int tickX = leftPos + POPUP_X + 4;
		for (int i = 0; i < tickBoxes.length; i++) {
			EquipmentSlot piece = DesignEditor.PIECES[i];
			tickBoxes[i] = addRenderableWidget(new LoadPopupWidgets.TickBox(tickX, topPos + POPUP_TICKS_Y, pieceName(PIECE_KEYS[i]),
				() -> loadPieces.contains(piece), () -> {
				if (!loadPieces.remove(piece)) {
					loadPieces.add(piece);
				}
			}));
			tickX += tickBoxes[i].getWidth() + tickGap;
		}
		for (int i = 0; i < popupButtons.length; i++) {
			int slot = i;
			popupButtons[i] = addRenderableWidget(new LoadPopupWidgets.DesignButton(
				leftPos + POPUP_X + 4 + (i % 2) * (POPUP_BUTTON_W + 2), topPos + POPUP_LIST_Y + (i / 2) * POPUP_BUTTON_H,
				POPUP_BUTTON_W, POPUP_BUTTON_H, b -> loadEntry(popupScroll * 2 + slot)));
		}
		syncWidgets();
	}

	private static Component pieceName(String key) {
		return Component.translatable("screen.trimsgalore.station.piece." + key);
	}

	/** Shows or hides the load popup (the journal's design list, synced to the player, then the trim patterns). */
	private void toggleJournal() {
		popupOpen = !popupOpen;
		popupScroll = 0;
		if (popupOpen) {
			patterns = minecraft.level.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).listElements().toList();
		}
	}

	private List<TrimDesign> saved() {
		return Journal.data(minecraft.player).designs();
	}

	private int entryCount() {
		return saved().size() + patterns.size();
	}

	/** Loads popup entry {@code index} (a saved design, then a pattern) onto the ticked pieces and closes the popup. */
	private void loadEntry(int index) {
		List<TrimDesign> designs = saved();
		if (index < 0 || index >= entryCount() || loadPieces.isEmpty()) {
			return;
		}
		Optional<TrimDesign> design = index < designs.size()
			? Optional.of(designs.get(index))
			: VanillaDesigns.load(minecraft.getResourceManager(), patterns.get(index - designs.size()).value());
		design.ifPresent(d -> {
			editor.load(d, loadPieces);
			// The box's responder hands its text to the editor; a partial load leaves the typed name alone.
			if (loadPieces.size() == DesignEditor.PIECES.length) {
				nameBox.setValue(d.name().orElse(""));
			}
			popupOpen = false;
		});
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		if (inView(mx, my)) {
			viewer.scroll(scrollY);
			return true;
		}
		if (popupOpen) {
			int rows = (entryCount() + 1) / 2;
			popupScroll = Math.max(0, Math.min(popupScroll - (int) Math.signum(scrollY), Math.max(0, rows - POPUP_ROWS)));
			return true;
		}
		return super.mouseScrolled(mx, my, scrollX, scrollY);
	}

	// ---- test hooks (client GameTests drive the real mouse handlers through these positions) --------------

	/** Test hook: the editor, for assertions. */
	public DesignEditor designEditor() {
		return editor;
	}

	/** Test hook: screen position of the center of net cell ({@code layer}, {@code x}, {@code y}) of the current piece. */
	public double[] netCellCenter(int layer, int x, int y) {
		int[] b = bounds();
		for (Region r : editor.regions()) {
			if (r.layer() == layer && x >= r.x() && x < r.x() + r.w() && y >= r.y() && y < r.y() + r.h()) {
				return new double[] {
					leftPos + netPos(NET_X, NET_W, b[2], NET_SCALE, x, b[0]) + NET_SCALE / 2.0,
					topPos + netPos(NET_Y, NET_H, b[3], NET_SCALE, y, b[1]) + NET_SCALE / 2.0};
			}
		}
		throw new IllegalArgumentException("cell not on the current net: " + layer + " " + x + " " + y);
	}

	/** Test hook: screen position of the center of shade swatch {@code shade}. */
	public double[] swatchCenter(int shade) {
		return new double[] {leftPos + SWATCH_X + shade * SWATCH_STEP + SWATCH_SIZE / 2.0, topPos + SWATCH_Y + SWATCH_SIZE / 2.0};
	}

	/** Test hook: the net well as {left, top, width, height} in screen coordinates. */
	public int[] netRect() {
		return new int[] {leftPos + NET_X, topPos + NET_Y, NET_W, NET_H};
	}

	// ---- state ------------------------------------------------------------------------------------------

	private ResourceKey<TrimMaterial> material() {
		return PREVIEW_MATERIALS.get(materialIndex);
	}

	private String armor() {
		return ARMORS.get(armorIndex);
	}

	/** Next armor in the cycle ({@code step} +-1), skipping the turtle on pieces other than the helmet. */
	private void cycleArmor(int step) {
		int n = ARMORS.size();
		do {
			armorIndex = ((armorIndex + step) % n + n) % n;
		} while (!DesignEditor.armorOk(armor(), editor.piece()));
	}

	/** The armor's texture for a design layer (1 = outer armor, 2 = leggings) and a file name ({@code turtle_scute}). */
	private static Identifier armorSheet(String name, int layer) {
		String folder = layer == 2 ? "humanoid_leggings/" : "humanoid/";
		return Identifier.withDefaultNamespace("textures/entity/equipment/" + folder + name + ".png");
	}

	/** Draws region {@code r} of the current armor sheet at screen ({@code x}, {@code y}), {@code scale} px per texel. */
	private void drawArmor(GuiGraphicsExtractor g, Region r, int x, int y, int scale) {
		String armor = armor();
		boolean leather = "leather".equals(armor);
		String name = "turtle".equals(armor) ? "turtle_scute" : armor;
		g.blit(RenderPipelines.GUI_TEXTURED, armorSheet(name, r.layer()), x, y, r.x(), r.y(), r.w() * scale, r.h() * scale,
			r.w(), r.h(), SHEET_W, SHEET_H, leather ? LEATHER_TINT : 0xFFFFFFFF);
		if (leather) {
			g.blit(RenderPipelines.GUI_TEXTURED, armorSheet("leather_overlay", r.layer()), x, y, r.x(), r.y(), r.w() * scale, r.h() * scale,
				r.w(), r.h(), SHEET_W, SHEET_H);
		}
	}

	private Optional<TrimPalette> palette() {
		if (!paletteResolved) {
			palette = BlendPaletteResolver.resolve(DustComposition.of(material()), Optional.empty());
			paletteResolved = true;
		}
		return palette;
	}

	/** Color of palette shade 0-7 in the preview material (the key gray if the palette is not available). */
	private int shadeColor(int shade) {
		return palette().map(p -> 0xFF000000 | p.color(shade)).orElseGet(() -> DesignShader.argb(shade));
	}

	private void refreshShading() {
		if (shadedVersion != editor.version()) {
			shaded1 = DesignShader.shade(editor.layer(1), 1);
			shaded2 = DesignShader.shade(editor.layer(2), 2);
			designValid = editor.design().validate().isSuccess();
			shadedVersion = editor.version();
		}
	}

	private int[] shaded(int layer) {
		return layer == 1 ? shaded1 : shaded2;
	}

	private enum Status {
		READY("ready"), REWRITE("rewrite"), NO_INPUT("no_input"), TAKE_OUTPUT("take_output"), EMPTY("empty");

		final String key;

		Status(String key) {
			this.key = key;
		}
	}

	private Status status() {
		ItemStack input = menu.getInput();
		if (!menu.getOutput().isEmpty()) {
			return Status.TAKE_OUTPUT;
		}
		if (input.isEmpty()) {
			return Status.NO_INPUT;
		}
		if (!designValid) {
			return Status.EMPTY;
		}
		return input.is(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE) ? Status.REWRITE : Status.READY;
	}

	private boolean canWrite() {
		Status status = status();
		return status == Status.READY || status == Status.REWRITE;
	}

	private void syncWidgets() {
		refreshShading();
		for (int i = 0; i < tabs.length; i++) {
			tabs[i].active = DesignEditor.PIECES[i] != editor.piece();
		}
		advancedButton.setMessage(Component.translatable("screen.trimsgalore.station." + (editor.advanced() ? "advanced.on" : "advanced.off")));
		// These lie under the popup.
		advancedButton.visible = !popupOpen;
		undoButton.visible = !popupOpen;
		redoButton.visible = !popupOpen;
		clearButton.visible = !popupOpen;
		armorButton.visible = !popupOpen;
		undoButton.active = editor.canUndo();
		redoButton.active = editor.canRedo();
		armorButton.setMessage(Component.translatable("screen.trimsgalore.station.armor." + armor()));
		materialButton.setMessage(Component.translatable("screen.trimsgalore.station.preview",
			Component.translatable(material().identifier().toLanguageKey("trim_material"))));
		writeButton.active = canWrite();
		viewButton.setMessage(Component.translatable("screen.trimsgalore.station.view3d." + (view3d ? "on" : "off")));
		resetButton.visible = view3d;
		walkButton.visible = view3d;
		walkButton.setMessage(Component.translatable("screen.trimsgalore.station.view3d." + (viewer.walking() ? "walk.on" : "walk.off")));
		for (LoadPopupWidgets.TickBox box : tickBoxes) {
			box.visible = popupOpen;
		}
		List<TrimDesign> designs = saved();
		for (int i = 0; i < popupButtons.length; i++) {
			int index = popupScroll * 2 + i;
			popupButtons[i].visible = popupOpen && index < entryCount();
			popupButtons[i].active = popupButtons[i].visible && !loadPieces.isEmpty();
			if (!popupButtons[i].visible) {
				continue;
			}
			if (index < designs.size()) {
				popupButtons[i].setMessage(Component.literal(designs.get(index).name().orElse("")));
				popupButtons[i].setIcon(new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE));
			} else {
				Holder.Reference<TrimPattern> pattern = patterns.get(index - designs.size());
				popupButtons[i].setMessage(pattern.value().description());
				popupButtons[i].setIcon(BuiltInRegistries.ITEM.getOptional(VanillaDesigns.templateItemId(pattern.key().identifier()))
					.map(ItemStack::new).orElse(ItemStack.EMPTY));
			}
		}
	}

	/** Loads the design of a written template that has just appeared in the input. */
	@Override
	protected void containerTick() {
		ItemStack input = menu.getInput();
		TrimDesign design = input.is(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE)
			? input.get(TrimsGaloreComponents.DESIGN) : null;
		if (design == null) {
			loadedFromInput = null;
		} else if (!design.equals(loadedFromInput)) {
			loadedFromInput = design;
			editor.load(design);
			nameBox.setValue(design.name().orElse(""));
		}
	}

	private void write() {
		if (canWrite()) {
			ClientPlayNetworking.send(new WriteDesignPayload(editor.design()));
		}
	}

	// ---- net layout -------------------------------------------------------------------------------------

	/** Left, top, width and height (in cells) of the current piece's net: the bounding box of its regions. */
	private int[] bounds() {
		int minX = Integer.MAX_VALUE;
		int minY = Integer.MAX_VALUE;
		int maxX = 0;
		int maxY = 0;
		for (Region r : editor.regions()) {
			minX = Math.min(minX, r.x());
			minY = Math.min(minY, r.y());
			maxX = Math.max(maxX, r.x() + r.w());
			maxY = Math.max(maxY, r.y() + r.h());
		}
		return new int[] {minX, minY, maxX - minX, maxY - minY};
	}

	/** Screen x of sheet column {@code x} in a net drawn at {@code scale} inside the box starting at {@code boxX}. */
	private static int netPos(int boxStart, int boxSize, int cells, int scale, int cell, int cellMin) {
		return boxStart + (boxSize - cells * scale) / 2 + (cell - cellMin) * scale;
	}

	/** The editor cell under a screen position: {layer, x, y}, or null if it is not on one of the net's regions. */
	private int[] cellAt(double mx, double my) {
		if (popupOpen || inPanel(mx, my)) {
			return null;
		}
		int[] b = bounds();
		for (Region r : editor.regions()) {
			int rx = leftPos + netPos(NET_X, NET_W, b[2], NET_SCALE, r.x(), b[0]);
			int ry = topPos + netPos(NET_Y, NET_H, b[3], NET_SCALE, r.y(), b[1]);
			if (mx >= rx && my >= ry && mx < rx + r.w() * NET_SCALE && my < ry + r.h() * NET_SCALE) {
				return new int[] {r.layer(), r.x() + (int) ((mx - rx) / NET_SCALE), r.y() + (int) ((my - ry) / NET_SCALE)};
			}
		}
		return null;
	}

	// ---- input ------------------------------------------------------------------------------------------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int button = event.button();
		if (inPanel(event.x(), event.y())) {
			if (resetButton.mouseClicked(event, doubleClick) || walkButton.mouseClicked(event, doubleClick)) {
				return true;
			}
			if (button == InputConstants.MOUSE_BUTTON_LEFT && inView(event.x(), event.y())) {
				viewDragging = true;
				setFocused(null);
			}
			return true; // the panel may lie over the GUI: nothing under it gets the click
		}
		if (button == InputConstants.MOUSE_BUTTON_LEFT || button == InputConstants.MOUSE_BUTTON_RIGHT) { // 26.3: LEFT=1, RIGHT=3
			if (cellAt(event.x(), event.y()) != null) {
				dragButton = button;
				lastMouseX = event.x();
				lastMouseY = event.y();
				editor.beginStroke();
				paintBetween(event.x(), event.y(), event.x(), event.y());
				setFocused(null);
				return true;
			}
			int swatch = swatchAt(event.x(), event.y());
			if (swatch >= 0 && button == InputConstants.MOUSE_BUTTON_LEFT) {
				editor.setShade(swatch);
				editor.setAdvanced(true);
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (viewDragging) {
			viewer.drag(dx, dy);
			return true;
		}
		if (dragButton >= 0) {
			paintBetween(lastMouseX, lastMouseY, event.x(), event.y());
			lastMouseX = event.x();
			lastMouseY = event.y();
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (viewDragging) {
			viewDragging = false;
			return true;
		}
		if (dragButton >= 0) {
			editor.endStroke();
			dragButton = -1;
			return true;
		}
		return super.mouseReleased(event);
	}

	/** The panel counts as inside the GUI, so a click there never drops the carried stack. */
	@Override
	protected boolean hasClickedOutside(double mx, double my, int xo, int yo) {
		return super.hasClickedOutside(mx, my, xo, yo) && !inPanel(mx, my);
	}

	private boolean inPanel(double mx, double my) {
		return view3d && mx >= panelX && mx < panelX + PANEL_W && my >= topPos && my < topPos + imageHeight;
	}

	private boolean inView(double mx, double my) {
		return view3d && mx >= panelX + VIEW_X && mx < panelX + VIEW_X + VIEW_W && my >= topPos + VIEW_Y && my < topPos + VIEW_Y + VIEW_H;
	}

	/** True when the panel could not fit beside the GUI and lies over the screen. */
	private boolean panelOverlays() {
		return panelX < leftPos + imageWidth + PANEL_GAP;
	}

	/** Paints every cell along the segment (a fast drag would otherwise skip cells). */
	private void paintBetween(double x0, double y0, double x1, double y1) {
		double distance = Math.hypot(x1 - x0, y1 - y0);
		int steps = Math.max(1, (int) Math.ceil(distance / (NET_SCALE / 2.0)));
		for (int i = 0; i <= steps; i++) {
			double t = (double) i / steps;
			int[] cell = cellAt(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t);
			if (cell != null) {
				editor.paint(cell[0], cell[1], cell[2], dragButton == InputConstants.MOUSE_BUTTON_RIGHT);
			}
		}
	}

	private int swatchAt(double mx, double my) {
		if (popupOpen || inPanel(mx, my)) {
			return -1;
		}
		for (int i = 0; i < 8; i++) {
			int sx = leftPos + SWATCH_X + i * SWATCH_STEP;
			int sy = topPos + SWATCH_Y;
			if (mx >= sx && my >= sy && mx < sx + SWATCH_SIZE && my < sy + SWATCH_SIZE) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isEscape()) {
			minecraft.player.closeContainer();
			return true;
		}
		if (!nameBox.isFocused() && event.hasControlDown()) {
			if (event.key() == InputConstants.KEY_Z) {
				if (event.hasShiftDown()) {
					editor.redo();
				} else {
					editor.undo();
				}
				return true;
			}
			if (event.key() == InputConstants.KEY_Y) {
				editor.redo();
				return true;
			}
		}
		// Typing in the name box must not trigger inventory keys.
		return nameBox.keyPressed(event) || nameBox.canConsumeInput() || super.keyPressed(event);
	}

	@Override
	public void removed() {
		editor.endStroke();
		GuiMemory.rememberStation(
			new GuiMemory.Station(editor.memory(), nameBox.getValue(), view3d, viewer.walking()));
		super.removed();
	}

	// ---- drawing ----------------------------------------------------------------------------------------

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		syncWidgets();
		drawPanel(g);
		drawNet(g, mouseX, mouseY);
		drawSwatches(g);
		drawPreview(g);
		drawSlots(g);
		if (popupOpen) {
			drawPopup(g); // after the swatches it covers; its buttons are widgets, which draw after the background
		}
		g.textWithWordWrap(font, Component.translatable("screen.trimsgalore.station.status." + status().key),
			leftPos + PREVIEW_X, topPos + 136, PREVIEW_W, TEXT_GRAY, false);
		g.textWithWordWrap(font, Component.translatable("screen.trimsgalore.station.help"),
			leftPos + PREVIEW_X, topPos + HELP_Y, PREVIEW_W, TEXT_GRAY, false);
		if (view3d && !panelOverlays()) {
			drawView(g, mouseX, mouseY, partialTick);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		if (view3d && panelOverlays()) {
			drawView(g, mouseX, mouseY, partialTick); // after the GUI it lies over
		}
	}

	/** The 3D panel: vanilla panel look, the dark view well with the stand, and the Reset and Walk buttons. */
	private void drawView(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		int x = panelX;
		int y = topPos;
		g.fill(x, y, x + PANEL_W, y + imageHeight, PANEL_LIGHT);
		g.fill(x + 1, y + 1, x + PANEL_W, y + imageHeight, PANEL_DARK);
		g.fill(x + 1, y + 1, x + PANEL_W - 1, y + imageHeight - 1, PANEL);
		int vx = x + VIEW_X;
		int vy = y + VIEW_Y;
		g.fill(vx - 1, vy - 1, vx + VIEW_W + 1, vy + VIEW_H + 1, PANEL_DARK);
		g.fill(vx, vy, vx + VIEW_W + 1, vy + VIEW_H + 1, PANEL_LIGHT);
		g.fill(vx, vy, vx + VIEW_W, vy + VIEW_H, WELL);
		viewer.dress(List.of(editor.version(), materialIndex, armorIndex, editor.piece()), this::standPieces);
		viewer.draw(g, vx, vy, vx + VIEW_W, vy + VIEW_H, editor.piece(), cellAt(mouseX, mouseY), partialTick);
		resetButton.extractRenderState(g, mouseX, mouseY, partialTick);
		walkButton.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	/**
	 * The 3D stand's pieces: only the selected tab's piece of the selected armor (user, 2026-12-02: the other slots stay
	 * bare), wearing its part of the editor's design in the preview material's palette (as smithing would make it;
	 * built for the preview only, never stored or sent).
	 */
	private ItemStack[] standPieces() {
		Item[] set = ARMOR_SETS.getOrDefault(armor(), ARMOR_SETS.get("iron"));
		TrimDesign design = editor.design();
		Optional<Identifier> paletteId = minecraft.level.registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL).get(material())
			.map(h -> h.value().paletteId());
		ItemStack[] pieces = new ItemStack[PreviewStand.PIECES.length];
		for (int i = 0; i < pieces.length; i++) {
			Item item = set[i];
			if (item == null || PreviewStand.PIECES[i] != editor.piece()) {
				pieces[i] = ItemStack.EMPTY;
				continue;
			}
			Optional<TrimDesign> part = design.partFor(PreviewStand.PIECES[i]);
			pieces[i] = part.isPresent() && paletteId.isPresent()
				? PreviewStand.trimmed(item, new TrimsGaloreTrim(new PatternSource.Design(part.get()), new PaletteSource.Ref(paletteId.get()), Optional.empty()))
				: new ItemStack(item);
		}
		return pieces;
	}

	private void drawPanel(GuiGraphicsExtractor g) {
		g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, PANEL_LIGHT);
		g.fill(leftPos + 1, topPos + 1, leftPos + imageWidth, topPos + imageHeight, PANEL_DARK);
		g.fill(leftPos + 1, topPos + 1, leftPos + imageWidth - 1, topPos + imageHeight - 1, PANEL);
	}

	private void drawWell(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(leftPos + x - 1, topPos + y - 1, leftPos + x + w + 1, topPos + y + h + 1, PANEL_DARK);
		g.fill(leftPos + x, topPos + y, leftPos + x + w + 1, topPos + y + h + 1, PANEL_LIGHT);
		g.fill(leftPos + x, topPos + y, leftPos + x + w, topPos + y + h, WELL);
	}

	private void drawNet(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		drawWell(g, NET_X, NET_Y, NET_W, NET_H);
		int[] b = bounds();
		for (Region r : editor.regions()) {
			int rx = leftPos + netPos(NET_X, NET_W, b[2], NET_SCALE, r.x(), b[0]);
			int ry = topPos + netPos(NET_Y, NET_H, b[3], NET_SCALE, r.y(), b[1]);
			int[] shaded = shaded(r.layer());
			for (int cy = 0; cy < r.h(); cy++) {
				for (int cx = 0; cx < r.w(); cx++) {
					int px = rx + cx * NET_SCALE;
					int py = ry + cy * NET_SCALE;
					g.fill(px, py, px + NET_SCALE, py + NET_SCALE, (cx + cy) % 2 == 0 ? CHECKER_A : CHECKER_B);
				}
			}
			drawArmor(g, r, rx, ry, NET_SCALE);
			for (int cy = 0; cy < r.h(); cy++) {
				for (int cx = 0; cx < r.w(); cx++) {
					int sx = r.x() + cx;
					int sy = r.y() + cy;
					int px = rx + cx * NET_SCALE;
					int py = ry + cy * NET_SCALE;
					int pixel = shaded[sy * Cells.WIDTH + sx];
					if ((pixel >>> 24) != 0) {
						int shade = Math.max(DesignShader.shadeOf(pixel & 0xFF), 0);
						g.fill(px, py, px + NET_SCALE, py + NET_SCALE, shadeColor(shade));
					}
					if (editor.cell(r.layer(), sx, sy) >= 2) {
						g.fill(px, py, px + 2, py + 2, PIN_MARK);
					}
				}
			}
			g.outline(rx - 1, ry - 1, r.w() * NET_SCALE + 2, r.h() * NET_SCALE + 2, 0xFF8A8A96);
		}
		int[] hover = cellAt(mouseX, mouseY);
		if (hover != null) {
			int px = leftPos + netPos(NET_X, NET_W, b[2], NET_SCALE, hover[1], b[0]);
			int py = topPos + netPos(NET_Y, NET_H, b[3], NET_SCALE, hover[2], b[1]);
			g.outline(px, py, NET_SCALE, NET_SCALE, 0xFFFFFFFF);
		}
	}

	private void drawPopup(GuiGraphicsExtractor g) {
		drawWell(g, POPUP_X, POPUP_Y, POPUP_W, POPUP_H);
		g.text(font, Component.translatable("screen.trimsgalore.station.saved_designs", saved().size(), JournalData.MAX_DESIGNS),
			leftPos + POPUP_X + 4, topPos + POPUP_Y + 3, 0xFFFFFFFF, false);
	}

	private void drawSwatches(GuiGraphicsExtractor g) {
		for (int i = 0; i < 8; i++) {
			int sx = leftPos + SWATCH_X + i * SWATCH_STEP;
			int sy = topPos + SWATCH_Y;
			boolean selected = editor.advanced() && editor.shade() == i;
			g.fill(sx - 1, sy - 1, sx + SWATCH_SIZE + 1, sy + SWATCH_SIZE + 1, selected ? 0xFFFFFFFF : PANEL_DARK);
			int color = shadeColor(i);
			g.fill(sx, sy, sx + SWATCH_SIZE, sy + SWATCH_SIZE, editor.advanced() ? color : dim(color));
		}
	}

	private static int dim(int argb) {
		int r = ((argb >> 16) & 0xFF) / 2 + 64;
		int gr = ((argb >> 8) & 0xFF) / 2 + 64;
		int b = (argb & 0xFF) / 2 + 64;
		return 0xFF000000 | (r << 16) | (gr << 8) | b;
	}

	private void drawPreview(GuiGraphicsExtractor g) {
		drawWell(g, PREVIEW_X, PREVIEW_Y, PREVIEW_W, PREVIEW_H);
		int[] b = bounds();
		for (Region r : editor.regions()) {
			int rx = leftPos + netPos(PREVIEW_X, PREVIEW_W, b[2], PREVIEW_SCALE, r.x(), b[0]);
			int ry = topPos + netPos(PREVIEW_Y, PREVIEW_H, b[3], PREVIEW_SCALE, r.y(), b[1]);
			drawArmor(g, r, rx, ry, PREVIEW_SCALE);
			int[] shaded = shaded(r.layer());
			for (int cy = 0; cy < r.h(); cy++) {
				for (int cx = 0; cx < r.w(); cx++) {
					int pixel = shaded[(r.y() + cy) * Cells.WIDTH + r.x() + cx];
					// Worn, a design draws every cell, over the armor's holes too.
					if ((pixel >>> 24) == 0) {
						continue;
					}
					int shade = DesignShader.shadeOf(pixel & 0xFF);
					int px = rx + cx * PREVIEW_SCALE;
					int py = ry + cy * PREVIEW_SCALE;
					g.fill(px, py, px + PREVIEW_SCALE, py + PREVIEW_SCALE, shadeColor(Math.max(shade, 0)));
				}
			}
		}
	}

	private void drawSlots(GuiGraphicsExtractor g) {
		for (Slot slot : menu.slots) {
			g.fill(leftPos + slot.x - 1, topPos + slot.y - 1, leftPos + slot.x + 17, topPos + slot.y + 17, PANEL_DARK);
			g.fill(leftPos + slot.x, topPos + slot.y, leftPos + slot.x + 17, topPos + slot.y + 17, PANEL_LIGHT);
			g.fill(leftPos + slot.x, topPos + slot.y, leftPos + slot.x + 16, topPos + slot.y + 16, 0xFF8B8B8B);
		}
		g.text(font, ">", leftPos + 246, topPos + TrimmingStationMenu.INPUT_Y + 4, TEXT_DARK, false);
	}
}
