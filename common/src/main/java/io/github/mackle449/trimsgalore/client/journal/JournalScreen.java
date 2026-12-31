package io.github.mackle449.trimsgalore.client.journal;

import io.github.mackle449.trimsgalore.platform.ClientServices;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.google.gson.JsonParser;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.DustCodes;
import io.github.mackle449.trimsgalore.client.UiSounds;
import io.github.mackle449.trimsgalore.client.journal.JournalLayout.Laid;
import io.github.mackle449.trimsgalore.client.journal.JournalChapters.Recipe;
import io.github.mackle449.trimsgalore.client.journal.JournalChapters.Slot;
import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.client.render.ScaledGuiItems;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.journal.DeleteJournalDesignPayload;
import io.github.mackle449.trimsgalore.journal.DeleteJournalEntryPayload;
import io.github.mackle449.trimsgalore.journal.Journal;
import io.github.mackle449.trimsgalore.journal.JournalData;
import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.journal.RenameJournalDesignPayload;
import io.github.mackle449.trimsgalore.journal.RenameJournalEntryPayload;
import io.github.mackle449.trimsgalore.journal.SaveHeldDustPayload;
import io.github.mackle449.trimsgalore.journal.SaveSharedDesignPayload;
import io.github.mackle449.trimsgalore.journal.SaveSharedDustPayload;
import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The trimming journal: one continuous two-page book (mocked in the workbench's Journal tab). The pages are, in order:
 * the home contents (links to the chapters), then for every unlocked chapter its own contents page (links to its
 * entries) and its entries' pages (from the data file {@link JournalBook#FILE}), then the player's saved dusts and
 * designs. Next/previous walk that whole list; locked chapters and entries are skipped. It only shows player data (knowledge and the journal attachment) and sends the save, rename and delete
 * packets, so it needs no menu. Categories, entries and recipes above the player's level show as ??? (levels come from
 * the synced {@link KnowledgeLevels}). Drawn in 320x214 "book units" scaled by a whole number to fit the window; the
 * hit areas are recorded while drawing and used by {@link #mouseClicked}.
 */
public class JournalScreen extends Screen {
	public static final int W = 320;
	public static final int H = 214;
	/** Saved dusts per page. */
	private static final int PER_PAGE = 6;
	/** Saved designs per page (one row each). */
	private static final int DESIGNS_PER_PAGE = 9;
	private static final ResourceLocation SPREAD = TrimsGalore.id("textures/gui/journal_spread.png");

	private static final int INK = 0xFF000000;
	private static final int TITLE = 0xFF3A2A14;
	private static final int FAINT = 0xFF7A6A4A;
	private static final int MUTED = 0xFF5A4A2A;
	private static final int LOCKED = 0xFF9A8F78;
	private static final int RULE = 0xFFCBB98F;
	private static final int LINK = 0xFF1F2F8A;
	private static final int LINK_HOT = 0xFF2A4FD6;
	private static final int RED = 0xFFB0302A;

	/** One two-page view of the book; the book is the list of these, in reading order. */
	sealed interface View {
		/** The home contents: the chapter links. */
		record Home() implements View {
		}

		/** A chapter's contents page: its intro and the links to its entries. */
		record Chapter(int category) implements View {
		}

		/** Spread {@code spread} of the run of entries starting at entry {@code first} of a chapter. */
		record Entries(int category, int first, int spread) implements View {
		}

		record Dusts(int page) implements View {
		}

		record Designs(int page) implements View {
		}
	}

	/** An unlocked run of entries (entry indexes within the chapter) and its laid-out pages. */
	private record RunPages(List<Integer> entries, JournalLayout.Run run) {
	}

	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private JournalBook book = new JournalBook(List.of());
	private Map<String, Recipe> recipes = Map.of();
	private KnowledgeLevels recipesFor;
	private RegistryAccess recipesRegistries;
	private final Map<JournalBook.Pic, ItemStack> pics = new HashMap<>();
	private final Map<JournalBook.Icon, ItemStack> icons = new HashMap<>();
	/** The home page's showcase chestplates (styles and colors the player knows); null = rebuild. */
	private List<ItemStack> samples;
	private int samplesKnowledge = -1;

	/** Every view of the book in reading order; null = rebuild (knowledge, saved items or levels changed). */
	private List<View> views;
	private int viewsKnowledge = -1;
	private int viewsDusts = -1;
	private int viewsDesigns = -1;
	private final Map<Integer, RunPages> runs = new HashMap<>();
	private final Map<String, Integer> entryViews = new HashMap<>();
	private final Map<String, Integer> categoryViews = new HashMap<>();
	private int dustsView;
	private int designsView;
	/** The index in {@link #views} being read. */
	private int pos;
	/** The saved dust (or design, see {@link #selectedDesign}) being viewed (detail page), or -1 for the book. */
	private int selected = -1;
	private boolean selectedDesign;
	private boolean renaming;
	private EditBox nameBox;
	private final List<Hit> hits = new ArrayList<>();
	private Component tip;
	/** A Copy or Paste result, shown on the page until {@link #noteUntil}. */
	private Component note;
	private long noteUntil;
	private int scale = 1;
	private int left;
	private int top;
	private int mouseX = -1000;
	private int mouseY = -1000;

	public JournalScreen() {
		super(Component.translatable("screen.trimsgalore.journal.title"));
		book = loadBook(Minecraft.getInstance().getResourceManager());
	}

	/** Reads {@link JournalBook#FILE}; a missing or broken file gives an empty book (logged), never a crash. */
	static JournalBook loadBook(ResourceManager manager) {
		try (var reader = manager.openAsReader(JournalBook.FILE)) {
			return JournalBook.parse(JsonParser.parseReader(reader).getAsJsonObject(), msg -> TrimsGalore.LOGGER.warn("[Journal] {}", msg));
		} catch (IOException | RuntimeException e) {
			TrimsGalore.LOGGER.warn("[Journal] Cannot read {}: {}", JournalBook.FILE, e.toString());
			return new JournalBook(List.of());
		}
	}

	/** Opens the journal for the local player (the journal item's use). */
	public static void open() {
		Minecraft.getInstance().setScreen(new JournalScreen());
	}

	@Override
	protected void init() {
		nameBox = addRenderableWidget(new EditBox(font, 0, 0, 118, 12, Component.translatable("screen.trimsgalore.journal.rename")));
		nameBox.setMaxLength(io.github.mackle449.trimsgalore.trim.TrimDesign.MAX_NAME_LENGTH);
		nameBox.visible = false;
		renaming = false;
		scale = Math.max(1, Math.min(width / (W + 20), height / (H + 20)));
		left = (width - W * scale) / 2;
		top = (height - H * scale) / 2;
	}

	@Override
	public void tick() {
		nameBox.tick(); // 1.20.1 blinks the cursor from here
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ---- state ------------------------------------------------------------------------------------------------

	private Minecraft mc() {
		return minecraft;
	}

	private int knowledge() {
		return Knowledge.effectiveLevel(mc().player);
	}

	private JournalData data() {
		return Journal.data(mc().player);
	}

	private KnowledgeLevels levels() {
		return KnowledgeLevels.synced();
	}

	private RegistryAccess registries() {
		return mc().level.registryAccess();
	}

	private Map<String, Recipe> recipes() {
		if (recipesFor != levels() || recipesRegistries != registries()) {
			recipes = JournalChapters.recipes(registries(), levels());
			recipesFor = levels();
			recipesRegistries = registries();
			pics.clear();
			icons.clear();
			samples = null;
			views = null;
		}
		return recipes;
	}

	private int levelOf(JournalBook.Level level) {
		return level.resolve(levels());
	}

	/** Splits {@code s} into lines of at most {@link JournalLayout#TEXT_WIDTH} px. */
	private List<String> wrapLines(String s) {
		List<String> out = new ArrayList<>();
		font.getSplitter().splitLines(s, JournalLayout.TEXT_WIDTH, Style.EMPTY).forEach(t -> out.add(t.getString()));
		return out;
	}

	private boolean unlocked(JournalBook.Category cat) {
		return knowledge() >= levelOf(cat.level());
	}

	private boolean unlocked(JournalBook.Entry e) {
		return knowledge() >= levelOf(e.level());
	}

	private static String entryKey(String categoryId, String entryId) {
		return categoryId + "/" + entryId;
	}

	/** The whole book, in reading order; rebuilt when knowledge, the saved items or the levels change (the reader keeps their place if it still exists). */
	private List<View> views() {
		Map<String, Recipe> known = recipes();
		int k = knowledge();
		int dusts = data().size();
		int designs = data().designs().size();
		if (views != null && k == viewsKnowledge && dusts == viewsDusts && designs == viewsDesigns) {
			return views;
		}
		View current = views == null || pos >= views.size() ? null : views.get(pos);
		List<View> out = new ArrayList<>();
		runs.clear();
		entryViews.clear();
		categoryViews.clear();
		out.add(new View.Home());
		for (int c = 0; c < book.categories().size(); c++) {
			JournalBook.Category cat = book.categories().get(c);
			if (!unlocked(cat)) {
				continue;
			}
			categoryViews.put(cat.id(), out.size());
			out.add(new View.Chapter(c));
			for (int e = 0; e < cat.entries().size(); e++) {
				if (e > 0 && cat.entries().get(e).continues()) {
					continue; // part of the run that began earlier
				}
				List<Integer> run = cat.run(e).stream().filter(i -> unlocked(cat.entries().get(i))).toList();
				if (run.isEmpty()) {
					continue;
				}
				JournalLayout.Run laid = JournalLayout.layoutRun(run.stream().map(i -> cat.entries().get(i).pages()).toList(),
					key -> pageText(key, levelOf(cat.level())), this::wrapLines,
					l -> !(l instanceof Laid.Recipe r) || known.containsKey(r.recipe()));
				if (laid.pages().isEmpty()) {
					continue;
				}
				runs.put(c * 1000 + run.get(0), new RunPages(run, laid));
				int first = out.size();
				int spreads = Math.max(1, (laid.pages().size() + 1) / 2);
				for (int s = 0; s < spreads; s++) {
					out.add(new View.Entries(c, run.get(0), s));
				}
				for (int i = 0; i < run.size(); i++) {
					entryViews.put(entryKey(cat.id(), cat.entries().get(run.get(i)).id()), first + laid.starts().get(i) / 2);
				}
			}
		}
		dustsView = out.size();
		for (int p = 0, pages = Math.max(1, (dusts + PER_PAGE - 1) / PER_PAGE); p < pages; p++) {
			out.add(new View.Dusts(p));
		}
		designsView = out.size();
		for (int p = 0, pages = Math.max(1, (designs + DESIGNS_PER_PAGE - 1) / DESIGNS_PER_PAGE); p < pages; p++) {
			out.add(new View.Designs(p));
		}
		views = List.copyOf(out);
		viewsKnowledge = k;
		viewsDusts = dusts;
		viewsDesigns = designs;
		int at = current == null ? -1 : views.indexOf(current);
		pos = at >= 0 ? at : Math.min(pos, views.size() - 1);
		return views;
	}

	private View current() {
		List<View> all = views();
		pos = Math.max(0, Math.min(pos, all.size() - 1));
		return all.get(pos);
	}

	// ---- test hooks and navigation ---------------------------------------------------------------------------

	/** Number of views (two-page spreads) in the whole book. */
	public int spreads() {
		return views().size();
	}

	/** The index of the current view in the whole book (0 = home). */
	public int position() {
		views();
		return pos;
	}

	/** The current view, e.g. {@code HOME}, {@code CHAPTER styles}, {@code ENTRY station/build 1}, {@code DUSTS 0}, {@code DESIGNS 0} (test hook). */
	public String view() {
		View view = current();
		if (view instanceof View.Home) {
			return "HOME";
		} else if (view instanceof View.Chapter ch) {
			return "CHAPTER " + book.categories().get(ch.category()).id();
		} else if (view instanceof View.Entries en) {
			return "ENTRY " + entryKey(book.categories().get(en.category()).id(), book.categories().get(en.category()).entries().get(en.first()).id()) + " " + en.spread();
		} else if (view instanceof View.Dusts d) {
			return "DUSTS " + d.page();
		}
		return "DESIGNS " + ((View.Designs) view).page(); // View is sealed
	}

	/** Book units -> GUI-scaled screen coordinates (test hook). */
	public double[] screenPos(int bx, int by) {
		return new double[] {left + bx * scale, top + by * scale};
	}

	/** Turns to the view at {@code index} of the whole book. */
	public void goSpread(int index) {
		selected = -1;
		cancelRename();
		pos = Math.max(0, Math.min(index, views().size() - 1));
	}

	public void goHome() {
		goSpread(0);
	}

	/** The saved-dust pages (the first one). */
	public void goDusts() {
		views();
		goSpread(dustsView);
	}

	/** The first saved-design page. */
	public void goDesigns() {
		views();
		goSpread(designsView);
	}

	/** The contents page of the category with this id, if it exists and the player has unlocked it. */
	public boolean goCategory(String id) {
		views();
		Integer at = categoryViews.get(id);
		if (at == null) {
			return false;
		}
		goSpread(at);
		return true;
	}

	/** The first page of the entry with this id in that category, if both exist and are unlocked. */
	public boolean goEntry(String categoryId, String entryId) {
		views();
		Integer at = entryViews.get(entryKey(categoryId, entryId));
		if (at == null) {
			return false;
		}
		goSpread(at);
		return true;
	}

	public void openEntry(int index) {
		if (data().validIndex(index)) {
			selected = index;
			selectedDesign = false;
			cancelRename();
		}
	}

	public void openDesign(int index) {
		if (data().validDesignIndex(index)) {
			selected = index;
			selectedDesign = true;
			cancelRename();
		}
	}

	/** Same as pressing "Save held dust". */
	public void pressSave() {
		ClientServices.NETWORK.sendToServer(new SaveHeldDustPayload());
	}

	/** Same as pressing "Paste code": the clipboard's dust into the saved dusts (the server checks it again). */
	public void pressPaste() {
		DustCodes.Pasted pasted = DustCodes.paste();
		if (pasted.entry().isEmpty()) {
			note(pasted.note().orElseThrow());
			return;
		}
		JournalEntry entry = pasted.entry().get();
		if (data().isFull()) {
			note(Component.translatable("trimsgalore.journal.full", JournalData.MAX_ENTRIES));
		} else if (data().hasLook(entry)) {
			note(Component.translatable("trimsgalore.journal.duplicate"));
		} else {
			ClientServices.NETWORK.sendToServer(new SaveSharedDustPayload(entry));
			note(pasted.note().orElseGet(() -> Component.translatable("trimsgalore.journal.saved", entry.name(), data().size() + 1,
				JournalData.MAX_ENTRIES)));
		}
	}

	/** The design list's "Paste code": the clipboard's design into the saved designs (the server checks it again). */
	public void pressPasteDesign() {
		DustCodes.PastedDesign pasted = DustCodes.pasteDesign();
		if (pasted.design().isEmpty()) {
			note(pasted.note().orElseThrow());
			return;
		}
		TrimDesign design = pasted.design().get();
		TrimDesign named = JournalData.named(design, data().designs().size() + 1);
		if (data().designsFull()) {
			note(Component.translatable("trimsgalore.journal.design_full", JournalData.MAX_DESIGNS));
		} else if (data().hasDesign(named)) {
			note(Component.translatable("trimsgalore.journal.design_duplicate"));
		} else {
			ClientServices.NETWORK.sendToServer(new SaveSharedDesignPayload(design));
			note(Component.translatable("trimsgalore.journal.design_saved", named.name().orElse(""), data().designs().size() + 1,
				JournalData.MAX_DESIGNS));
		}
	}

	private void note(Component line) {
		note = line;
		noteUntil = System.currentTimeMillis() + 4000;
	}

	private void drawNote(Ctx c, int y) {
		if (note != null && System.currentTimeMillis() < noteUntil) {
			wrap(c, note, 174, y, 118, MUTED, 10, 3);
		}
	}

	/** Every page turn comes through here, so a Copy/Paste line doesn't follow the reader. */
	private void cancelRename() {
		note = null;
		renaming = false;
		if (nameBox != null) {
			nameBox.visible = false;
			nameBox.setFocused(false);
		}
	}

	// ---- input --------------------------------------------------------------------------------------------------

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		if (button == InputConstants.MOUSE_BUTTON_LEFT && !renaming) {
			double bx = (x - left) / scale;
			double by = (y - top) / scale;
			for (int i = hits.size() - 1; i >= 0; i--) {
				Hit h = hits.get(i);
				if (bx >= h.x && bx < h.x + h.w && by >= h.y && by < h.y + h.h) {
					UiSounds.click();
					h.action.run();
					return true;
				}
			}
		}
		return super.mouseClicked(x, y, button);
	}

	@Override
	public boolean keyPressed(int key, int scanCode, int modifiers) {
		if (renaming) {
			if (key == 256) { // escape: cancel
				cancelRename();
				return true;
			}
			if (key == 257 || key == 335) { // enter: send
				String name = nameBox.getValue();
				ClientServices.NETWORK.sendToServer(selectedDesign ? new RenameJournalDesignPayload(selected, name) : new RenameJournalEntryPayload(selected, name));
				cancelRename();
				return true;
			}
			return nameBox.keyPressed(key, scanCode, modifiers) || nameBox.canConsumeInput() || super.keyPressed(key, scanCode, modifiers);
		}
		if (mc().options.keyInventory.matches(key, scanCode)) {
			onClose();
			return true;
		}
		return super.keyPressed(key, scanCode, modifiers);
	}

	private void startRename() {
		renaming = true;
		nameBox.setValue(selectedDesign ? data().designs().get(selected).name().orElse("") : data().entries().get(selected).name());
		nameBox.setX(left + 26 * scale);
		nameBox.setY(top + 17 * scale);
		nameBox.setWidth(118 * scale);
		nameBox.visible = true;
		setFocused(nameBox);
		nameBox.setFocused(true);
	}

	// ---- drawing ------------------------------------------------------------------------------------------------

	@Override
	public void render(GuiGraphics g, int mx, int my, float partialTick) {
		renderBackground(g); // 1.20.1's Screen.render leaves the dimming to each screen
		mouseX = mx;
		mouseY = my;
		hits.clear();
		tip = null;
		if (selected >= (selectedDesign ? data().designs().size() : data().size())) {
			selected = -1;
		}
		pushBook(g);
		int bx = (mx - left) / scale;
		int by = (my - top) / scale;
		Ctx c = new Ctx(g, bx, by);
		book(c);
		int count = views().size();
		View view = current();
		if (selected >= 0 && selectedDesign) {
			designPage(c, selected);
		} else if (selected >= 0) {
			entryPage(c, selected);
		} else {
			if (view instanceof View.Home) {
				contents(c);
			} else if (view instanceof View.Chapter ch) {
				chapterPages(c, ch.category());
			} else if (view instanceof View.Entries en) {
				entryPages(c, en);
			} else if (view instanceof View.Dusts d) {
				dustPages(c, d.page());
			} else {
				designPages(c, ((View.Designs) view).page()); // View is sealed
			}
			// Next/previous walk the whole book, every chapter in turn.
			if (pos > 0) {
				arrow(c, 22, 190, -1, hit(c, 20, 188, 16, 12, () -> goSpread(pos - 1)));
			}
			if (pos < count - 1) {
				arrow(c, 284, 190, 1, hit(c, 282, 188, 16, 12, () -> goSpread(pos + 1)));
			}
		}
		g.pose().popPose();
		if (tip != null) {
			setTooltipForNextRenderPass(tip);
		}
		super.render(g, mx, my, partialTick); // the rename box, over the book
	}

	/** Book units from here on: the page's corner, {@link #scale} GUI px per unit. */
	private void pushBook(GuiGraphics g) {
		PoseStack pose = g.pose();
		pose.pushPose();
		pose.translate(left, top, 0);
		pose.scale(scale, scale, 1);
	}

	/** Drawing state for one frame: the graphics and the mouse in book units. */
	private record Ctx(GuiGraphics g, int mx, int my) {
	}

	private boolean hit(Ctx c, int x, int y, int w, int h, Runnable action) {
		hits.add(new Hit(x, y, w, h, action));
		return c.mx >= x && c.mx < x + w && c.my >= y && c.my < y + h;
	}

	private static void fill(Ctx c, int x, int y, int w, int h, int color) {
		c.g.fill(x, y, x + w, y + h, color);
	}

	/** A fill over an item drawn under it (1.21.1 layers the GUI by depth). */
	private static void veil(Ctx c, int x, int y, int w, int h, int color) {
		c.g.fill(RenderType.guiOverlay(), x, y, x + w, y + h, color);
	}

	private void text(Ctx c, Component t, int x, int y, int color) {
		c.g.drawString(font, t, x, y, color, false);
	}

	private void text(Ctx c, String t, int x, int y, int color) {
		c.g.drawString(font, t, x, y, color, false);
	}

	private void center(Ctx c, String t, int cx, int y, int color) {
		text(c, t, cx - font.width(t) / 2, y, color);
	}

	private void center(Ctx c, Component t, int cx, int y, int color) {
		text(c, t, cx - font.width(t) / 2, y, color);
	}

	private int wrap(Ctx c, Component t, int x, int y, int w, int color, int step, int maxLines) {
		List<FormattedCharSequence> lines = font.split(t, w);
		int n = 0;
		for (FormattedCharSequence line : lines) {
			if (n >= maxLines) {
				break;
			}
			c.g.drawString(font, line, x, y + n * step, color, false);
			n++;
		}
		return n;
	}

	private void wrapCentered(Ctx c, Component t, int cx, int y, int w, int color) {
		int n = 0;
		for (FormattedCharSequence line : font.split(t, w)) {
			c.g.drawString(font, line, cx - font.width(line) / 2, y + n * 10, color, false);
			n++;
		}
	}

	private void link(Ctx c, Component t, int x, int y, Runnable action, boolean disabled) {
		int w = font.width(t);
		boolean hot = !disabled && hit(c, x, y - 1, w, 10, action);
		text(c, t, x, y, disabled ? LOCKED : hot ? LINK_HOT : LINK);
		if (hot) {
			fill(c, x, y + 8, w, 1, LINK_HOT);
		}
	}

	private void button(Ctx c, Component t, int x, int y, int w, Runnable action, boolean disabled) {
		int h = 16;
		boolean hot = !disabled && hit(c, x, y, w, h, action);
		fill(c, x, y, w, h, 0xFF000000);
		fill(c, x + 1, y + 1, w - 2, h - 2, disabled ? 0xFF2C2C2C : hot ? 0xFF7B84B8 : 0xFF6F6F6F);
		if (!disabled) {
			fill(c, x + 1, y + 1, w - 2, 1, hot ? 0xFFA8B0E0 : 0xFFA8A8A8);
			fill(c, x + 1, y + 1, 1, h - 2, hot ? 0xFFA8B0E0 : 0xFFA8A8A8);
			fill(c, x + 1, y + h - 2, w - 2, 1, 0xFF4A4A4A);
		}
		int tx = x + w / 2 - font.width(t) / 2;
		if (!disabled) {
			text(c, t, tx + 1, y + 5, 0xFF3F3F3F);
		}
		text(c, t, tx, y + 4, disabled ? 0xFFA0A0A0 : 0xFFFFFFFF);
	}

	private static void lock(Ctx c, int x, int y, int color) {
		fill(c, x + 2, y, 3, 1, color);
		fill(c, x + 1, y + 1, 1, 3, color);
		fill(c, x + 5, y + 1, 1, 3, color);
		fill(c, x, y + 4, 7, 4, color);
		fill(c, x + 3, y + 5, 1, 2, 0xFFF3EAD2);
	}

	private static void arrow(Ctx c, int x, int y, int dir, boolean hot) {
		int outline = hot ? 0xFFC0392B : 0xFF7A4A24;
		int body = hot ? 0xFFFF6B5A : 0xFFA8703E;
		String[] rows = {"....##........", "...#d#........", "..#dd#########", ".#ddddddddddd#", "#dddddddddddd#",
			".#ddddddddddd#", "..#dd#########", "...#d#........", "....##........"};
		for (int j = 0; j < rows.length; j++) {
			for (int i = 0; i < rows[j].length(); i++) {
				char ch = rows[j].charAt(i);
				if (ch != '.') {
					fill(c, dir < 0 ? x + i : x + 13 - i, y + j, 1, 1, ch == '#' ? outline : body);
				}
			}
		}
	}

	private void book(Ctx c) {
		c.g.blit(SPREAD, 14, 5, 0, 0, 292, 204, 292, 204);
	}

	// ---- item and dust drawing ------------------------------------------------------------------------------------

	/**
	 * An item {@code size} book units square: 16 or a larger multiple of it. Drawn in screen coordinates: 1.21.1 items
	 * have depth, and under the book's flat scale a block item's shading would be skewed.
	 */
	private void item(Ctx c, ItemStack stack, int x, int y, int size) {
		if (stack.isEmpty()) {
			return;
		}
		c.g.pose().popPose();
		ScaledGuiItems.draw(c.g, List.of(new ScaledGuiItems.Icon(stack, left + x * scale, top + y * scale, size / 16 * scale)));
		pushBook(c.g);
	}

	private void slotBg(Ctx c, int x, int y, int size) {
		fill(c, x, y, size, size, 0xFF8B8B8B);
		fill(c, x, y, size - 1, 1, 0xFF373737);
		fill(c, x, y, 1, size - 1, 0xFF373737);
		fill(c, x + 1, y + size - 1, size - 1, 1, 0xFFFFFFFF);
		fill(c, x + size - 1, y + 1, 1, size - 1, 0xFFFFFFFF);
	}

	/** A slot with an item (cycling its alternatives) and a hover tooltip; {@code big} is the 26-unit output slot. */
	private void itemSlot(Ctx c, Slot slot, int x, int y, boolean big) {
		int size = big ? 26 : 18;
		int inset = big ? 5 : 1;
		slotBg(c, x, y, size);
		ItemStack stack = slot.at(System.currentTimeMillis() / 1000);
		item(c, stack, x + inset, y + inset, 16);
		if (!stack.isEmpty()) {
			if (stack.getCount() > 1) {
				String n = String.valueOf(stack.getCount());
				c.g.pose().pushPose();
				c.g.pose().translate(0, 0, 200); // over the item, where vanilla draws counts
				text(c, n, x + inset + 17 - font.width(n), y + inset + 8, 0xFFFFFFFF);
				c.g.pose().popPose();
			}
			if (c.mx >= x && c.mx < x + size && c.my >= y && c.my < y + size) {
				veil(c, x + inset, y + inset, 16, 16, 0x73FFFFFF);
				tip = stack.getHoverName();
			}
		}
	}

	private void lockedSlot(Ctx c, int x, int y, boolean big) {
		int size = big ? 26 : 18;
		slotBg(c, x, y, size);
		center(c, "?", x + size / 2, y + size / 2 - 4, 0xFF5A5A5A);
	}

	private Optional<Holder<TrimStyle>> styleHolder(ResourceLocation id) {
		return JournalChapters.styleHolder(registries(), id);
	}

	private Component styleName(ResourceLocation id) {
		return styleHolder(id).<Component>map(h -> h.value().description()).orElse(Component.literal(id.getPath()));
	}

	/** The dust item an entry shows as (no style when {@code styled} is false); empty for a tuned (Colors) palette. */
	private Optional<ItemStack> dustStack(JournalEntry entry, boolean styled) {
		ItemStack stack = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
		if (!(entry.palette() instanceof PaletteSource.Blend blend)) {
			return Optional.empty();
		}
		TrimsGaloreComponents.DUST.set(stack, blend.composition());
		if (styled) {
			Optional<Holder<TrimStyle>> holder = entry.style().flatMap(this::styleHolder);
			if (holder.isPresent() || entry.glow()) {
				TrimsGaloreComponents.STYLE.set(stack, new TrimStyleComponent(holder, entry.glow()));
			}
		}
		return Optional.of(stack);
	}

	/** The palette's eight colors (opaque ARGB), if they can be resolved. */
	private Optional<TrimPalette> paletteOf(JournalEntry entry) {
		if (entry.palette() instanceof PaletteSource.Blend b) {
			return BlendPaletteResolver.resolve(b.composition(), Optional.empty());
		}
		return entry.palette() instanceof PaletteSource.Colors colors ? Optional.of(colors.palette()) : Optional.empty();
	}

	/** An animated dust of the entry, {@code size} units wide; a tuned palette (no dust item shows it) is its swatch strip. */
	private void dustPreview(Ctx c, JournalEntry entry, int x, int y, int size) {
		Optional<ItemStack> stack = dustStack(entry, true);
		if (stack.isPresent()) {
			item(c, stack.get(), x, y, size);
			return;
		}
		Optional<TrimPalette> palette = paletteOf(entry);
		int bar = Math.max(1, size / 8);
		fill(c, x, y, bar * 8, size, 0xFF2A2A30);
		if (palette.isPresent()) {
			for (int i = 0; i < 8; i++) {
				fill(c, x + i * bar, y + size / 4, bar, size / 2, palette.get().color(i) | 0xFF000000);
			}
		}
	}

	private void paletteStrip(Ctx c, JournalEntry entry, int x, int y, int swatch, int step) {
		Optional<TrimPalette> palette = paletteOf(entry);
		for (int i = 0; i < 8; i++) {
			fill(c, x + i * step, y, swatch, swatch, palette.isPresent() ? palette.get().color(i) | 0xFF000000 : 0xFF999999);
		}
	}

	/** Knowledge an entry needs: its style, glow or (for a tuned palette) the Dust Tuner. */
	private int need(JournalEntry entry) {
		KnowledgeLevels levels = levels();
		int need = entry.style().isPresent() ? levels.styleLevel() : 0;
		if (entry.glow()) {
			need = Math.max(need, levels.glowLevel());
		}
		if (entry.palette() instanceof PaletteSource.Colors) {
			need = Math.max(need, levels.feature(TrimsGalore.id("dust_tuner")));
		}
		return need;
	}

	private Component styleLine(JournalEntry entry) {
		return entry.style().<Component>map(id -> Component.translatable("screen.trimsgalore.journal.style", styleName(id)))
			.orElse(Component.translatable("screen.trimsgalore.journal.no_style"));
	}

	// ---- pages ----------------------------------------------------------------------------------------------------

	/** How long each showcase chestplate shows on the home page. */
	private static final long SAMPLE_MILLIS = 2500;
	/** Showcase colorations, paired in turn with each style the player knows. */
	private static final List<Map<String, Integer>> SAMPLE_COLORS = List.of(Map.of("gold", 1), Map.of("gold", 1, "redstone", 2),
		Map.of("diamond", 2, "lapis", 1), Map.of("amethyst", 1, "quartz", 1), Map.of("emerald", 1, "iron", 1),
		Map.of("redstone", 1, "netherite", 1), Map.of("lapis", 1, "amethyst", 2));
	/** Showcase styles, in unlock order; each appears only once the player's knowledge reaches its level. */
	/** Showcase armor, cycled alongside the colorations so the material changes too. */
	private static final List<net.minecraft.world.item.Item> SAMPLE_ARMOR = List.of(net.minecraft.world.item.Items.IRON_CHESTPLATE,
		net.minecraft.world.item.Items.GOLDEN_CHESTPLATE, net.minecraft.world.item.Items.DIAMOND_CHESTPLATE, net.minecraft.world.item.Items.NETHERITE_CHESTPLATE,
		net.minecraft.world.item.Items.CHAINMAIL_CHESTPLATE, net.minecraft.world.item.Items.LEATHER_CHESTPLATE);
	private static final List<String> SAMPLE_STYLES = List.of("slime", "pulsing", "twinkling", "magmatic", "echoing", "gateway", "voided");

	/**
	 * The home page's showcase: plain dusts at first, then one chestplate per known style, each in the next
	 * coloration (glowing every other one once glow is known). Rebuilt when knowledge or the levels change.
	 */
	private List<ItemStack> samples(int known) {
		recipes();
		if (samples == null || samplesKnowledge != known) {
			List<ItemStack> out = new ArrayList<>();
			boolean glow = known >= levels().glowLevel();
			int color = 0;
			for (String style : SAMPLE_STYLES) {
				if (known >= levels().styleLevel()) {
					out.add(onArmor(JournalChapters.armor(registries(), SAMPLE_COLORS.get(color % SAMPLE_COLORS.size()), List.of(), style, glow && color % 2 == 1), color));
					color++;
				}
			}
			int plain = Math.max(2, 4 - out.size());
			for (int i = 0; i < plain; i++) {
				out.add(onArmor(JournalChapters.armor(registries(), SAMPLE_COLORS.get(color % SAMPLE_COLORS.size()), List.of(), null, glow && color % 2 == 1), color));
				color++;
			}
			out.removeIf(ItemStack::isEmpty);
			if (out.isEmpty()) {
				out.add(new ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
			}
			samples = out;
			samplesKnowledge = known;
		}
		return samples;
	}

	/** The same trim on the {@code i}-th showcase armor material. */
	private static ItemStack onArmor(ItemStack trimmed, int i) {
		if (trimmed.isEmpty()) {
			return trimmed;
		}
		ItemStack out = new ItemStack(SAMPLE_ARMOR.get(i % SAMPLE_ARMOR.size()), trimmed.getCount());
		if (trimmed.getTag() != null) {
			out.setTag(trimmed.getTag().copy());
		}
		return out;
	}

	private void contents(Ctx c) {
		boolean open = !mc().player.getAbilities().instabuild && !Knowledge.required(mc().player); // the config: nothing is locked
		int known = open ? Knowledge.level(mc().player) : knowledge(); // still counted when nothing needs it
		center(c, Component.translatable("screen.trimsgalore.journal.title"), 86, 20, TITLE);
		center(c, known == Integer.MAX_VALUE // creative: full knowledge (Knowledge.effectiveLevel)
			? Component.translatable("screen.trimsgalore.journal.knowledge_creative")
			: Component.translatable("screen.trimsgalore.journal.knowledge", known), 86, 40, INK);
		int boxes = JournalBook.knowledgeSquares(known, (int) registries().lookupOrThrow(Registries.TRIM_PATTERN).listElements().count());
		for (int i = 0; i < boxes; i++) {
			int x = 28 + (i % 9) * 13;
			int y = 54 + (i / 9) * 13;
			boolean on = i < known;
			// earned squares use the trim shard / stylish gem cyan ramp (textures/item/trim_shards.png)
			fill(c, x, y, 10, 10, on ? 0xFF12596D : 0xFFD9CBA5);
			fill(c, x + 2, y + 2, 6, 6, on ? 0xFF32A9BA : 0xFFE8DCC0);
			if (on) {
				fill(c, x + 2, y + 2, 2, 2, 0xFF7FF0F0);
			}
		}
		int next = book.nextLevel(levels(), known);
		if (!open) { // "find more to learn more" means nothing when nothing needs knowledge
			if (next > 0) {
				wrapCentered(c, Component.translatable("screen.trimsgalore.journal.more", next - known), 86, 90, 120, MUTED);
			} else {
				center(c, Component.translatable("screen.trimsgalore.journal.all"), 86, 90, MUTED);
			}
		}
		recipes();
		List<ItemStack> showcase = samples(knowledge());
		item(c, showcase.get((int) (System.currentTimeMillis() / SAMPLE_MILLIS % showcase.size())), 62, 122, 48);
		text(c, Component.translatable("screen.trimsgalore.journal.contents"), 174, 20, TITLE);
		fill(c, 174, 30, 118, 1, RULE);
		List<JournalBook.Category> all = book.categories();
		for (int i = 0; i < all.size(); i++) {
			JournalBook.Category cat = all.get(i);
			row(c, 174, 34 + i * 16, cat.icon(), Component.translatable(cat.title()), levelOf(cat.level()), () -> goCategory(cat.id()));
		}
		int y = 34 + all.size() * 16 + 4;
		row(c, 174, y, new JournalBook.Icon(TrimsGalore.id("trimming_journal"), Optional.empty()),
			Component.translatable("screen.trimsgalore.journal.saved_dusts", data().size()), 0, this::goDusts);
		row(c, 174, y + 16, new JournalBook.Icon(TrimsGalore.id("written_trim_template"), Optional.empty()),
			Component.translatable("screen.trimsgalore.journal.saved_designs", data().designs().size()), 0, this::goDesigns);
	}

	/** An icon row in a list: icon + title as a link, or ??? and a lock when the player is below {@code level}. */
	private void row(Ctx c, int x, int y, JournalBook.Icon icon, Component title, int level, Runnable action) {
		if (knowledge() < level) {
			text(c, Component.translatable("screen.trimsgalore.journal.locked"), x + 20, y + 4, LOCKED);
			lock(c, x + 108, y + 4, LOCKED);
			return;
		}
		int w = 20 + font.width(title);
		boolean hot = hit(c, x, y, w, 16, action);
		item(c, iconStack(icon), x, y, 16);
		text(c, title, x + 20, y + 4, hot ? LINK_HOT : LINK);
		if (hot) {
			fill(c, x + 20, y + 12, w - 20, 1, LINK_HOT);
		}
	}

	private ItemStack iconStack(JournalBook.Icon icon) {
		recipes();
		return icons.computeIfAbsent(icon, i -> {
			Item item = BuiltInRegistries.ITEM.get(i.item());
			if (item == Items.AIR && i.fallback().isPresent()) {
				item = BuiltInRegistries.ITEM.get(i.fallback().get());
			}
			return new ItemStack(item);
		});
	}

	/** A chapter's contents page: icon, title and intro on the left, a link to each entry on the right. */
	private void chapterPages(Ctx c, int index) {
		JournalBook.Category cat = book.categories().get(index);
		item(c, iconStack(cat.icon()), 26, 16, 16);
		text(c, Component.translatable(cat.title()), 46, 20, TITLE);
		fill(c, 26, 34, 118, 1, RULE);
		int y = 40;
		for (String line : wrapLines(Component.translatable(cat.intro()).getString())) {
			text(c, line, 26, y, INK);
			y += JournalLayout.LINE;
		}
		text(c, Component.translatable("screen.trimsgalore.journal.entries"), 174, 20, TITLE);
		fill(c, 174, 30, 118, 1, RULE);
		int pitch = cat.entries().size() > 8 ? 15 : cat.entries().size() > 7 ? 17 : 19;
		for (int i = 0; i < cat.entries().size(); i++) {
			JournalBook.Entry e = cat.entries().get(i);
			row(c, 174, 36 + i * pitch, e.icon(), Component.translatable(e.title()), levelOf(e.level()), () -> goEntry(cat.id(), e.id()));
		}
	}

	private void entryPages(Ctx c, View.Entries view) {
		JournalBook.Category cat = book.categories().get(view.category());
		RunPages run = runs.get(view.category() * 1000 + view.first());
		List<Laid> pages = run.run().pages();
		for (int side = 0; side < 2; side++) {
			int index = view.spread() * 2 + side;
			if (index < pages.size()) {
				int starting = run.run().entryStartingAt(index);
				bookPage(c, pages.get(index), side, starting >= 0 ? Component.translatable(cat.entries().get(run.entries().get(starting)).title()) : null);
			}
		}
	}

	private void bookPage(Ctx c, Laid page, int side, Component title) {
		int x0 = side == 0 ? 26 : 174;
		int cx = side == 0 ? 86 : 234;
		if (title != null && !(page instanceof Laid.Recipe)) {
			text(c, title, x0, 20, TITLE);
			fill(c, x0, 30, 118, 1, RULE);
		}
		if (page instanceof Laid.Lines p) {
			for (int i = 0; i < p.lines().size(); i++) {
				JournalLayout.Line line = p.lines().get(i);
				if (!line.text().isEmpty()) {
					text(c, line.text(), x0, p.top() + i * JournalLayout.LINE, INK);
				}
			}
			p.pic().ifPresent(pic -> {
				int size = JournalLayout.foldSize(p.used());
				pic(c, pic, cx - size / 2, JournalLayout.foldTop(p.used(), size), size);
			});
		} else if (page instanceof Laid.Spot p) {
			int fx = cx - 44;
			int fy = 36;
			fill(c, fx, fy, 88, 88, 0xFFE6D9B8);
			fill(c, fx, fy, 88, 1, RULE);
			fill(c, fx, fy + 87, 88, 1, RULE);
			fill(c, fx, fy, 1, 88, RULE);
			fill(c, fx + 87, fy, 1, 88, RULE);
			pic(c, p.pic(), fx + 12, fy + 12, 64);
			p.caption().ifPresent(key -> {
				int y = fy + 96;
				for (String line : wrapLines(Component.translatable(key).getString())) {
					center(c, line, cx, y, MUTED);
					y += 10;
				}
			});
		} else {
			recipe(c, recipes().get(((Laid.Recipe) page).recipe()), x0, cx); // Laid is sealed
		}
	}

	/** A book picture {@code size} units wide: an item, a dust (or the swatch strip of a palette) or a sample armor piece. */
	private void pic(Ctx c, JournalBook.Pic pic, int x, int y, int size) {
		recipes();
		if (pic.kind() == JournalBook.Pic.Kind.DUST && !pic.palette().isEmpty()) {
			int bar = Math.max(1, size / 8);
			fill(c, x, y, bar * 8, size, 0xFF2A2A30);
			for (int i = 0; i < 8; i++) {
				fill(c, x + i * bar, y + size / 4, bar, size / 2, pic.palette().get(i));
			}
			return;
		}
		ItemStack stack = pics.computeIfAbsent(pic, p -> switch (p.kind()) {
			case ITEM -> new ItemStack(BuiltInRegistries.ITEM.get(p.item().get()));
			case DUST -> JournalChapters.dust(registries(), p.materials(), p.style().orElse(null), p.glow());
			case ARMOR -> JournalChapters.armor(registries(), p.materials(), p.palette(), p.style().orElse(null), p.glow());
		});
		item(c, stack, x, y, size);
	}

	private void recipe(Ctx c, Recipe r, int x0, int cx) {
		boolean locked = knowledge() < r.level();
		if (locked) {
			text(c, Component.translatable("screen.trimsgalore.journal.locked"), x0, 20, LOCKED);
			lock(c, x0 + 24, 20, LOCKED);
		} else {
			text(c, r.title(), x0, 20, TITLE);
		}
		fill(c, x0, 30, 118, 1, RULE);
		center(c, Component.translatable(r.kind().key), cx, 36, FAINT);
		int gy = 56;
		int noteY = gy + 66;
		if (r.kind() == JournalChapters.Kind.MORTAR) {
			int n = r.inputs().size();
			// Two different parts (dust + additive) take the entry tree's "+" shape, centred on the page.
			boolean plus = r.plus();
			tree(c, cx, 50, r.inputs(), plus ? cx - 23 : cx - n * 10 + 1, plus, locked);
			fill(c, cx, 98, 1, 8, FAINT);
			outputSlot(c, r.outputSlot(), cx - 13, 108, locked);
			noteY = 142;
		} else if (r.kind() == JournalChapters.Kind.CRAFT) {
			for (int i = 0; i < 9; i++) {
				slotOrLocked(c, r.inputs().get(i), x0 + 2 + (i % 3) * 18, gy + (i / 3) * 18, false, locked);
			}
			arrowRight(c, x0 + 62, gy + 22);
			outputSlot(c, r.outputSlot(), x0 + 86, gy + 14, locked);
		} else if (r.kind() == JournalChapters.Kind.SMITH) {
			for (int i = 0; i < r.inputs().size(); i++) {
				slotOrLocked(c, r.inputs().get(i), x0 + 2 + i * 18, gy + 18, false, locked);
			}
			arrowRight(c, x0 + 62, gy + 22);
			outputSlot(c, r.outputSlot(), x0 + 86, gy + 14, locked);
		} else {
			slotOrLocked(c, r.inputs().get(0), x0 + 20, gy + 9, false, locked);
			slotBg(c, x0 + 20, gy + 30, 18);
			arrowRight(c, x0 + 48, gy + 22);
			outputSlot(c, r.outputSlot(), x0 + 72, gy + 14, locked);
			text(c, "+", x0 + 101, gy + 20, FAINT);
			slotOrLocked(c, Slot.of(r.extra()), x0 + 100, gy + 30, false, locked);
		}
		if (locked) {
			center(c, Component.translatable("screen.trimsgalore.journal.knowledge", r.level()), cx, noteY, LOCKED);
		} else {
			int y = noteY;
			r.note().ifPresent(n -> wrapCentered(c, n, cx, y, 118, MUTED));
		}
	}

	private void slotOrLocked(Ctx c, Slot slot, int x, int y, boolean big, boolean locked) {
		if (locked && !slot.options().isEmpty()) {
			lockedSlot(c, x, y, big);
		} else {
			itemSlot(c, slot, x, y, big);
		}
	}

	private void outputSlot(Ctx c, Slot output, int x, int y, boolean locked) {
		if (locked) {
			lockedSlot(c, x, y, true);
		} else {
			itemSlot(c, output, x, y, true);
		}
	}

	private void arrowRight(Ctx c, int x, int y) {
		fill(c, x, y + 3, 10, 4, 0xFF8B8B8B);
		for (int i = 0; i < 6; i++) {
			fill(c, x + 10 + i, y + i, 1, 10 - 2 * i, 0xFF8B8B8B);
		}
	}

	private void dustPages(Ctx c, int page) {
		JournalData data = data();
		int known = knowledge();
		text(c, Component.translatable("screen.trimsgalore.journal.saved_title"), 26, 20, TITLE);
		if (data.size() == 0) {
			text(c, Component.translatable("screen.trimsgalore.journal.empty"), 26, 40, MUTED);
		}
		for (int k = 0; k < PER_PAGE; k++) {
			int index = page * PER_PAGE + k;
			if (index >= data.size()) {
				break;
			}
			JournalEntry e = data.entries().get(index);
			int x = 24 + (k % 2) * 62;
			int y = 34 + (k / 2) * 52;
			boolean locked = known < need(e);
			boolean hot = hit(c, x, y, 58, 48, () -> {
				selected = index;
				selectedDesign = false;
				cancelRename();
			});
			fill(c, x, y, 58, 48, hot ? 0xFFE8DAB0 : 0xFFECE1C4);
			fill(c, x, y + 47, 58, 1, RULE);
			dustPreview(c, e, x + 13, y + 3, 32);
			if (locked) {
				veil(c, x + 13, y + 3, 32, 32, 0x99ECE1C4);
				lock(c, x + 49, y + 3, 0xFF6B4426);
			}
			String name = e.name();
			while (font.width(name) > 56 && name.length() > 2) {
				name = name.substring(0, name.length() - 2) + ".";
			}
			center(c, name, x + 29, y + 37, locked ? LOCKED : INK);
		}
		savePanel(c, data);
		codeButton(c, "paste", 146, this::pressPaste);
		drawNote(c, 165);
	}

	/** A "Copy code" / "Paste code" button under the save button, with its tooltip. */
	private void codeButton(Ctx c, String key, int y, Runnable action) {
		button(c, DustCodes.line(key), 174, y, 90, action, false);
		if (c.mx >= 174 && c.mx < 264 && c.my >= y && c.my < y + 16) {
			tip = DustCodes.line(key + ".tooltip");
		}
	}

	private void designPages(Ctx c, int page) {
		JournalData data = data();
		text(c, Component.translatable("screen.trimsgalore.journal.designs_title"), 26, 20, TITLE);
		if (data.designs().isEmpty()) {
			text(c, Component.translatable("screen.trimsgalore.journal.designs_empty"), 26, 40, MUTED);
		}
		for (int k = 0; k < DESIGNS_PER_PAGE; k++) {
			int index = page * DESIGNS_PER_PAGE + k;
			if (index >= data.designs().size()) {
				break;
			}
			int y = 32 + k * 16;
			boolean hot = hit(c, 24, y, 120, 16, () -> {
				selected = index;
				selectedDesign = true;
				cancelRename();
			});
			fill(c, 24, y, 120, 16, hot ? 0xFFE8DAB0 : 0xFFECE1C4);
			item(c, new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get()), 25, y, 16);
			veil(c, 24, y + 15, 120, 1, RULE);
			String name = data.designs().get(index).name().orElse("");
			while (font.width(name) > 96 && name.length() > 2) {
				name = name.substring(0, name.length() - 2) + ".";
			}
			text(c, name, 44, y + 4, INK);
		}
		savePanel(c, data);
		codeButton(c, "paste", 146, this::pressPasteDesign);
		drawNote(c, 165);
	}

	private void designPage(Ctx c, int index) {
		TrimDesign d = data().designs().get(index);
		if (!renaming) {
			text(c, d.name().orElse(""), 26, 20, TITLE);
		}
		int y = 24;
		link(c, Component.translatable("screen.trimsgalore.journal.rename"), 174, y, this::startRename, false);
		y += 14;
		link(c, Component.translatable("screen.trimsgalore.journal.delete"), 174, y, () -> {
			ClientServices.NETWORK.sendToServer(new DeleteJournalDesignPayload(index));
			selected = -1;
			cancelRename();
		}, false);
		y += 14;
		link(c, Component.translatable("screen.trimsgalore.journal.back"), 174, y, () -> {
			selected = -1;
			cancelRename();
		}, false);
		codeButton(c, "copy", 126, () -> note(DustCodes.copy(d)));
		drawNote(c, 146);
	}

	private void savePanel(Ctx c, JournalData data) {
		text(c, Component.translatable("screen.trimsgalore.journal.save_title"), 174, 20, TITLE);
		fill(c, 174, 30, 118, 1, RULE);
		ItemStack held = mc().player.getItemInHand(InteractionHand.OFF_HAND);
		Optional<TrimDesign> heldDesign = Journal.readDesign(held);
		if (heldDesign.isPresent()) {
			fill(c, 174, 36, 48, 48, 0xFFE6D9B8);
			item(c, held, 182, 44, 32);
			wrap(c, held.getHoverName(), 226, 38, 66, INK, 10, 4);
			boolean okDesign = !data.designsFull() && !data.hasDesign(heldDesign.get());
			button(c, Component.translatable("screen.trimsgalore.journal.save"), 174, 126, 90, this::pressSave, !okDesign);
			text(c, data.designs().size() + "/" + JournalData.MAX_DESIGNS, 268, 130, FAINT);
			return;
		}
		Optional<JournalEntry> would = Journal.read(registries(), held, "Dust");
		if (would.isEmpty()) {
			wrap(c, Component.translatable("screen.trimsgalore.journal.hold"), 174, 40, 118, MUTED, 11, 4);
		} else {
			JournalEntry e = would.get();
			fill(c, 174, 36, 48, 48, 0xFFE6D9B8);
			item(c, held, 182, 44, 32);
			wrap(c, held.getHoverName(), 226, 38, 66, INK, 10, 4);
			paletteStrip(c, e, 174, 92, 12, 14);
			text(c, styleLine(e), 174, 110, INK);
		}
		boolean ok = would.isPresent() && !data.isFull() && !data.hasLook(would.get());
		button(c, Component.translatable("screen.trimsgalore.journal.save"), 174, 126, 90, this::pressSave, !ok);
		text(c, data.size() + "/" + JournalData.MAX_ENTRIES, 268, 130, FAINT);
	}

	private void entryPage(Ctx c, int index) {
		JournalEntry e = data().entries().get(index);
		int need = need(e);
		boolean locked = knowledge() < need;
		if (!renaming) {
			text(c, e.name(), 26, 20, TITLE);
		}
		if (e.hasParts() && !(e.palette() instanceof PaletteSource.Colors)) {
			tree(c, e);
		} else {
			fill(c, 42, 36, 88, 88, 0xFFE6D9B8);
			dustPreview(c, e, 54, 48, 64);
			paletteStrip(c, e, 26, 132, 13, 15);
			text(c, styleLine(e), 26, 152, INK);
			if (e.palette() instanceof PaletteSource.Colors) {
				text(c, Component.translatable("screen.trimsgalore.journal.tuned"), 26, 166, FAINT);
			}
		}
		if (locked) {
			lock(c, 174, 170, RED);
			text(c, Component.translatable("screen.trimsgalore.journal.needs", need), 184, 170, RED);
		}
		int y = 24;
		link(c, Component.translatable("screen.trimsgalore.journal.rename"), 174, y, this::startRename, false);
		y += 14;
		link(c, Component.translatable("screen.trimsgalore.journal.delete"), 174, y, () -> {
			ClientServices.NETWORK.sendToServer(new DeleteJournalEntryPayload(index));
			selected = -1;
			cancelRename();
		}, false);
		y += 14;
		link(c, Component.translatable("screen.trimsgalore.journal.back"), 174, y, () -> {
			selected = -1;
			cancelRename();
		}, false);
		y += 20;
		if (e.glow()) {
			text(c, Component.translatable("screen.trimsgalore.journal.glow"), 174, y, INK);
			y += 11;
		}
		codeButton(c, "copy", 126, () -> paletteOf(e).ifPresentOrElse(colors -> note(DustCodes.copy(e, colors)),
			() -> note(DustCodes.line("no_colors"))));
		drawNote(c, 146);
	}

	/** The crafting tree of a dust made at the mortar: parts -> mortar -> dust, then + additive -> mortar -> styled dust. */
	private void tree(Ctx c, JournalEntry e) {
		int cx = 87;
		int y0 = 32;
		Map<ResourceLocation, Integer> counts = new LinkedHashMap<>();
		for (ResourceLocation id : e.parts()) {
			counts.merge(id, 1, Integer::sum);
		}
		List<Slot> parts = new ArrayList<>();
		counts.forEach((id, count) -> parts.add(Slot.of(new ItemStack(BuiltInRegistries.ITEM.get(id), count))));
		tree(c, cx, y0, parts, cx - parts.size() * 10 + 1, false, false);
		Optional<ItemStack> plain = dustStack(e, false);
		boolean styled = e.style().isPresent() || e.glow();
		if (!styled || plain.isEmpty()) {
			fill(c, cx, y0 + 48, 1, 8, FAINT);
			dustPreview(c, e, cx - 16, y0 + 58, 32);
			return;
		}
		fill(c, cx, 80, 1, 5, FAINT);
		fill(c, 75, 85, 13, 1, FAINT);
		fill(c, 75, 85, 1, 5, FAINT);
		Slot additive = e.additive().map(id -> Slot.of(new ItemStack(BuiltInRegistries.ITEM.get(id)))).orElse(
			e.style().flatMap(this::styleHolder).map(h -> new Slot(List.of(h.value().additive().getItems()))).orElse(Slot.EMPTY));
		tree(c, cx, 90, List.of(Slot.of(plain.get()), additive), cx - 21, true, false);
		fill(c, cx, 138, 1, 6, FAINT);
		dustPreview(c, e, cx - 16, 146, 32);
	}

	/**
	 * One mortar step of a crafting tree: the part slots from {@code left}, lines joining them, the mortar centred on
	 * {@code cx}. It ends at {@code y0 + 48}; the caller draws what comes out. {@code plus} is the dust + additive shape.
	 */
	private void tree(Ctx c, int cx, int y0, List<Slot> parts, int left, boolean plus, boolean locked) {
		int pitch = plus ? 28 : 20;
		int bus = y0 + (plus ? 24 : 23);
		for (int i = 0; i < parts.size(); i++) {
			int x = left + i * pitch;
			slotOrLocked(c, parts.get(i), x, y0, false, locked);
			fill(c, x + 9, y0 + 18, 1, bus - y0 - 18, FAINT);
		}
		if (plus) {
			text(c, "+", left + 21, y0 + 5, FAINT);
		}
		fill(c, left + 9, bus, (parts.size() - 1) * pitch + 1, 1, FAINT);
		fill(c, cx, bus, 1, y0 + 30 - bus, FAINT);
		itemSlot(c, Slot.of(new ItemStack(TrimsGaloreItems.MORTAR_AND_PESTLE.get())), cx - 9, y0 + 30, false);
	}

	/**
	 * A page's text, given the level using its chapter's block needs as {@code %s}. Variants win when the lang file has
	 * them: {@code <key>_obsidian} when the server's recipes use obsidian, {@code <key>_open} when no knowledge is needed.
	 */
	private String pageText(String key, int level) {
		var language = net.minecraft.locale.Language.getInstance();
		if (io.github.mackle449.trimsgalore.config.TrimsGaloreConfig.displayedItem() == net.minecraft.world.item.Items.OBSIDIAN
			&& language.has(key + "_obsidian")) {
			key = key + "_obsidian";
		}
		if ((level <= 0 || !Knowledge.required(mc().player)) && language.has(key + "_open")) {
			key = key + "_open";
		}
		return Component.translatable(key, level).getString();
	}
}
