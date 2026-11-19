package io.github.mackle449.trimsgalore.client.journal;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.journal.JournalChapters.Chapter;
import io.github.mackle449.trimsgalore.client.journal.JournalChapters.Recipe;
import io.github.mackle449.trimsgalore.client.journal.JournalChapters.Slot;
import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.client.render.SpecialPresets;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.journal.DeleteJournalDesignPayload;
import io.github.mackle449.trimsgalore.journal.DeleteJournalEntryPayload;
import io.github.mackle449.trimsgalore.journal.Journal;
import io.github.mackle449.trimsgalore.journal.JournalData;
import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.journal.RenameJournalDesignPayload;
import io.github.mackle449.trimsgalore.journal.RenameJournalEntryPayload;
import io.github.mackle449.trimsgalore.journal.SaveHeldDustPayload;
import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The trimming journal: a two-page book spread (mocked in the workbench's Journal tab) holding a contents page, the
 * guide chapters (each followed by its recipe pages, two per spread) and the player's saved dusts. It only shows
 * player data (knowledge and the journal attachment) and sends the save, rename and delete packets, so it needs no
 * menu. Chapters and recipes above the player's level show as ??? (levels come from the synced
 * {@link KnowledgeLevels}). Drawn in 320x214 "book units" scaled by a whole number to fit the window; the hit areas
 * are recorded while drawing and used by {@link #mouseClicked}.
 */
public class JournalScreen extends Screen {
	public static final int W = 320;
	public static final int H = 214;
	/** Saved dusts per page. */
	private static final int PER_PAGE = 6;
	/** Saved designs per page (one row each). */
	private static final int DESIGNS_PER_PAGE = 11;

	private static final int INK = 0xFF000000;
	private static final int TITLE = 0xFF3A2A14;
	private static final int FAINT = 0xFF7A6A4A;
	private static final int MUTED = 0xFF5A4A2A;
	private static final int LOCKED = 0xFF9A8F78;
	private static final int RULE = 0xFFCBB98F;
	private static final int LINK = 0xFF1F2F8A;
	private static final int LINK_HOT = 0xFF2A4FD6;
	private static final int RED = 0xFFB0302A;

	/** One two-page view of the book. */
	sealed interface Spread {
		record Contents() implements Spread {
		}

		record ChapterPage(int chapter) implements Spread {
		}

		record Recipes(int chapter, int page) implements Spread {
		}

		record Dusts(int page) implements Spread {
		}

		record Designs(int page) implements Spread {
		}
	}

	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private List<Chapter> chapters = List.of();
	private KnowledgeLevels chaptersFor;
	private RegistryAccess chaptersRegistries;

	private int spreadIndex;
	/** The saved dust (or design, see {@link #selectedDesign}) being viewed (entry page), or -1 for the book. */
	private int selected = -1;
	private boolean selectedDesign;
	private boolean renaming;
	private EditBox nameBox;
	private final List<Hit> hits = new ArrayList<>();
	private Component tip;
	private int scale = 1;
	private int left;
	private int top;
	private int mouseX = -1000;
	private int mouseY = -1000;

	public JournalScreen() {
		super(Component.translatable("screen.trimsgalore.journal.title"));
	}

	/** Opens the journal for the local player (the journal item's use). */
	public static void open() {
		Minecraft.getInstance().gui.setScreen(new JournalScreen());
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
	public boolean isPauseScreen() {
		return false;
	}

	// ---- state ------------------------------------------------------------------------------------------------

	private Minecraft mc() {
		return minecraft;
	}

	private int knowledge() {
		return Knowledge.level(mc().player);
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

	private List<Chapter> chapters() {
		if (chaptersFor != levels() || chaptersRegistries != registries()) {
			chapters = JournalChapters.build(registries(), levels());
			chaptersFor = levels();
			chaptersRegistries = registries();
		}
		return chapters;
	}

	/** The book's spreads for the player's current knowledge: locked chapters have none (they show as ??? in the contents). */
	List<Spread> spreads() {
		List<Spread> out = new ArrayList<>();
		out.add(new Spread.Contents());
		int known = knowledge();
		List<Chapter> all = chapters();
		for (int i = 0; i < all.size(); i++) {
			if (known >= all.get(i).level()) {
				out.add(new Spread.ChapterPage(i));
				for (int p = 0; p < (all.get(i).recipes().size() + 1) / 2; p++) {
					out.add(new Spread.Recipes(i, p));
				}
			}
		}
		int pages = Math.max(1, (data().size() + PER_PAGE - 1) / PER_PAGE);
		for (int p = 0; p < pages; p++) {
			out.add(new Spread.Dusts(p));
		}
		int designPages = Math.max(1, (data().designs().size() + DESIGNS_PER_PAGE - 1) / DESIGNS_PER_PAGE);
		for (int p = 0; p < designPages; p++) {
			out.add(new Spread.Designs(p));
		}
		return out;
	}

	// ---- test hooks and navigation ---------------------------------------------------------------------------

	public int spreadCount() {
		return spreads().size();
	}

	public void goTo(int index) {
		selected = -1;
		cancelRename();
		spreadIndex = Math.max(0, Math.min(index, spreads().size() - 1));
	}

	public void goContents() {
		goTo(0);
	}

	/** The first saved-dust spread. */
	public void goDusts() {
		List<Spread> all = spreads();
		for (int i = 0; i < all.size(); i++) {
			if (all.get(i) instanceof Spread.Dusts) {
				goTo(i);
				return;
			}
		}
	}

	/** The spread of the chapter with this key (its text page), if the player has unlocked it. */
	public boolean goChapter(String key) {
		List<Spread> all = spreads();
		for (int i = 0; i < all.size(); i++) {
			if (all.get(i) instanceof Spread.ChapterPage c && chapters().get(c.chapter()).key().equals(key)) {
				goTo(i);
				return true;
			}
		}
		return false;
	}

	/** The first recipe spread of the chapter with this key, if the player has unlocked it and it has recipes. */
	public boolean goRecipes(String key) {
		List<Spread> all = spreads();
		for (int i = 0; i < all.size(); i++) {
			if (all.get(i) instanceof Spread.Recipes r && r.page() == 0 && chapters().get(r.chapter()).key().equals(key)) {
				goTo(i);
				return true;
			}
		}
		return false;
	}

	/** The first saved-design spread. */
	public void goDesigns() {
		goTo(firstDesigns(spreads()));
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
		ClientPlayNetworking.send(new SaveHeldDustPayload());
	}

	private void cancelRename() {
		renaming = false;
		if (nameBox != null) {
			nameBox.visible = false;
			nameBox.setFocused(false);
		}
	}

	// ---- input --------------------------------------------------------------------------------------------------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0 && !renaming) {
			double bx = (event.x() - left) / scale;
			double by = (event.y() - top) / scale;
			for (int i = hits.size() - 1; i >= 0; i--) {
				Hit h = hits.get(i);
				if (bx >= h.x && bx < h.x + h.w && by >= h.y && by < h.y + h.h) {
					h.action.run();
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (renaming) {
			if (event.key() == 256) { // escape: cancel
				cancelRename();
				return true;
			}
			if (event.key() == 257 || event.key() == 335) { // enter: send
				String name = nameBox.getValue();
				ClientPlayNetworking.send(selectedDesign ? new RenameJournalDesignPayload(selected, name) : new RenameJournalEntryPayload(selected, name));
				cancelRename();
				return true;
			}
			return nameBox.keyPressed(event) || nameBox.canConsumeInput() || super.keyPressed(event);
		}
		if (mc().options.keyInventory.matches(event)) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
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
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
		extractTransparentBackground(g);
		mouseX = mx;
		mouseY = my;
		hits.clear();
		tip = null;
		if (selected >= (selectedDesign ? data().designs().size() : data().size())) {
			selected = -1;
		}
		g.pose().pushMatrix();
		g.pose().translate(left, top);
		g.pose().scale(scale, scale);
		int bx = (mx - left) / scale;
		int by = (my - top) / scale;
		Ctx c = new Ctx(g, bx, by);
		book(c);
		List<Spread> all = spreads();
		spreadIndex = Math.max(0, Math.min(spreadIndex, all.size() - 1));
		if (selected >= 0 && selectedDesign) {
			designPage(c, selected);
		} else if (selected >= 0) {
			entryPage(c, selected);
		} else {
			switch (all.get(spreadIndex)) {
				case Spread.Contents s -> contents(c);
				case Spread.ChapterPage s -> chapterPage(c, chapters().get(s.chapter()));
				case Spread.Recipes s -> recipePages(c, chapters().get(s.chapter()), s.page());
				case Spread.Dusts s -> dustPages(c, s.page());
				case Spread.Designs s -> designPages(c, s.page());
			}
			center(c, String.valueOf(spreadIndex * 2 + 1), 86, 194, FAINT);
			center(c, String.valueOf(spreadIndex * 2 + 2), 234, 194, FAINT);
			if (spreadIndex > 0) {
				arrow(c, 22, 190, -1, hit(c, 20, 188, 16, 12, () -> spreadIndex--));
			}
			if (spreadIndex < all.size() - 1) {
				arrow(c, 284, 190, 1, hit(c, 282, 188, 16, 12, () -> spreadIndex++));
			}
		}
		g.pose().popMatrix();
		if (tip != null) {
			g.setTooltipForNextFrame(tip, mx, my);
		}
	}

	/** Drawing state for one frame: the graphics, and the mouse in book units. */
	private record Ctx(GuiGraphicsExtractor g, int mx, int my) {
	}

	private boolean hit(Ctx c, int x, int y, int w, int h, Runnable action) {
		hits.add(new Hit(x, y, w, h, action));
		return c.mx >= x && c.mx < x + w && c.my >= y && c.my < y + h;
	}

	private static void fill(Ctx c, int x, int y, int w, int h, int color) {
		c.g.fill(x, y, x + w, y + h, color);
	}

	private void text(Ctx c, Component t, int x, int y, int color) {
		c.g.text(font, t, x, y, color, false);
	}

	private void text(Ctx c, String t, int x, int y, int color) {
		c.g.text(font, t, x, y, color, false);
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
			c.g.text(font, line, x, y + n * step, color, false);
			n++;
		}
		return n;
	}

	private void wrapCentered(Ctx c, Component t, int cx, int y, int w, int color) {
		int n = 0;
		for (FormattedCharSequence line : font.split(t, w)) {
			c.g.text(font, line, cx - font.width(line) / 2, y + n * 10, color, false);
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
		fill(c, 8, 6, 304, 204, 0xFF3E2614);
		fill(c, 9, 7, 302, 202, 0xFF6B4426);
		fill(c, 9, 7, 302, 1, 0xFF8A5A34);
		fill(c, 9, 7, 1, 202, 0xFF8A5A34);
		fill(c, 10, 207, 300, 2, 0xFF4A2E18);
		for (int page = 0; page < 2; page++) {
			int x0 = page == 0 ? 14 : 162;
			boolean flip = page == 1;
			fill(c, x0, 10, 144, 196, 0xFFD9CBA5);
			fill(c, x0 + (flip ? 0 : 1), 11, 143, 194, 0xFFF3EAD2);
			fill(c, flip ? x0 : x0 + 142, 11, 2, 194, 0xFFE3D6B4);
			fill(c, x0 + 1, 203, 142, 2, 0xFFE6D9B8);
		}
		fill(c, 158, 9, 4, 198, 0xFFB8A47C);
		fill(c, 159, 9, 2, 198, 0xFF9C8862);
		// The bookmark returns to the contents.
		boolean hot = hit(c, 274, 2, 10, 22, () -> {
			selected = -1;
			cancelRename();
			spreadIndex = 0;
		});
		int ribbon = hot ? 0xFFE04A3A : 0xFFB0302A;
		fill(c, 274, 2, 10, 16, ribbon);
		for (int i = 0; i < 5; i++) {
			fill(c, 274 + i, 18 + i, 1, 1, ribbon);
			fill(c, 283 - i, 18 + i, 1, 1, ribbon);
		}
		fill(c, 274, 2, 10, 1, 0xFF7A1E1A);
	}

	// ---- item and dust drawing ------------------------------------------------------------------------------------

	private void item(Ctx c, ItemStack stack, int x, int y, int size) {
		if (stack.isEmpty()) {
			return;
		}
		if (size == 16) {
			c.g.item(stack, x, y);
		} else {
			c.g.pose().pushMatrix();
			c.g.pose().translate(x, y);
			c.g.pose().scale(size / 16f, size / 16f);
			c.g.item(stack, 0, 0);
			c.g.pose().popMatrix();
		}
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
				text(c, n, x + inset + 17 - font.width(n), y + inset + 8, 0xFFFFFFFF);
			}
			if (c.mx >= x && c.mx < x + size && c.my >= y && c.my < y + size) {
				fill(c, x + inset, y + inset, 16, 16, 0x73FFFFFF);
				tip = stack.getHoverName();
			}
		}
	}

	private void lockedSlot(Ctx c, int x, int y, boolean big) {
		int size = big ? 26 : 18;
		slotBg(c, x, y, size);
		center(c, "?", x + size / 2, y + size / 2 - 4, 0xFF5A5A5A);
	}

	private Optional<Holder<TrimStyle>> styleHolder(Identifier id) {
		return JournalChapters.styleHolder(registries(), id);
	}

	private Component styleName(Identifier id) {
		return styleHolder(id).<Component>map(h -> h.value().description()).orElse(Component.literal(id.getPath()));
	}

	/** The dust item an entry shows as (no style when {@code styled} is false); empty for a tuned (Colors) palette. */
	private Optional<ItemStack> dustStack(JournalEntry entry, boolean styled) {
		ItemStack stack = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
		switch (entry.palette()) {
			case PaletteSource.Blend blend -> stack.set(TrimsGaloreComponents.DUST, blend.composition());
			case PaletteSource.None none -> {
				if (!styled) {
					return Optional.empty();
				}
			}
			default -> {
				return Optional.empty();
			}
		}
		if (styled) {
			Optional<Holder<TrimStyle>> holder = entry.style().flatMap(this::styleHolder);
			if (holder.isPresent() || entry.glow()) {
				stack.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(holder, entry.glow()));
			}
		}
		return Optional.of(stack);
	}

	/** The palette's eight colors (opaque ARGB), if they can be resolved. */
	private Optional<TrimPalette> paletteOf(JournalEntry entry) {
		return switch (entry.palette()) {
			case PaletteSource.Blend b -> BlendPaletteResolver.resolve(b.composition(), Optional.empty());
			case PaletteSource.Colors colors -> Optional.of(colors.palette());
			case PaletteSource.None n -> SpecialPresets.palette(n, entry.style().flatMap(this::styleHolder));
			default -> Optional.empty();
		};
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

	/** Knowledge an entry needs: its style, glow, special-ness or (for a tuned palette) the Dust Tuner. */
	private int need(JournalEntry entry) {
		KnowledgeLevels levels = levels();
		int need = entry.style().map(levels::style).orElse(0);
		if (entry.glow()) {
			need = Math.max(need, levels.glowLevel());
		}
		if (entry.special()) {
			need = Math.max(need, levels.specialLevel());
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

	private void contents(Ctx c) {
		int known = knowledge();
		center(c, Component.translatable("screen.trimsgalore.journal.title"), 86, 20, TITLE);
		center(c, Component.translatable("screen.trimsgalore.journal.knowledge", known), 86, 40, INK);
		int boxes = Math.max(18, Math.min(known, 27));
		for (int i = 0; i < boxes; i++) {
			int x = 28 + (i % 9) * 13;
			int y = 54 + (i / 9) * 13;
			boolean on = i < known;
			fill(c, x, y, 10, 10, on ? 0xFF6B4426 : 0xFFD9CBA5);
			fill(c, x + 2, y + 2, 6, 6, on ? 0xFFD8B04A : 0xFFE8DCC0);
			if (on) {
				fill(c, x + 2, y + 2, 2, 2, 0xFFF6E08A);
			}
		}
		int next = Integer.MAX_VALUE;
		for (Chapter ch : chapters()) {
			if (ch.level() > known) {
				next = Math.min(next, ch.level());
			}
		}
		if (next != Integer.MAX_VALUE) {
			wrapCentered(c, Component.translatable("screen.trimsgalore.journal.more", next - known), 86, 90, 120, MUTED);
		} else {
			center(c, Component.translatable("screen.trimsgalore.journal.all"), 86, 90, MUTED);
		}
		item(c, new ItemStack(TrimsGaloreItems.TRIMMING_JOURNAL), 62, 124, 48);
		text(c, Component.translatable("screen.trimsgalore.journal.contents"), 174, 20, TITLE);
		List<Spread> all = spreads();
		int y = 36;
		List<Chapter> list = chapters();
		for (int i = 0; i < list.size(); i++) {
			Chapter ch = list.get(i);
			if (known >= ch.level()) {
				int target = indexOf(all, i);
				link(c, ch.title(), 174, y, () -> spreadIndex = target, false);
			} else {
				text(c, Component.translatable("screen.trimsgalore.journal.locked"), 174, y, LOCKED);
				lock(c, 290, y, LOCKED);
			}
			y += 12;
		}
		y += 6;
		int dusts = firstDusts(all);
		link(c, Component.translatable("screen.trimsgalore.journal.saved_dusts", data().size()), 174, y, () -> spreadIndex = dusts, false);
		int designs = firstDesigns(all);
		link(c, Component.translatable("screen.trimsgalore.journal.saved_designs", data().designs().size()), 174, y + 12, () -> spreadIndex = designs, false);
	}

	private static int indexOf(List<Spread> all, int chapter) {
		for (int i = 0; i < all.size(); i++) {
			if (all.get(i) instanceof Spread.ChapterPage p && p.chapter() == chapter) {
				return i;
			}
		}
		return 0;
	}

	private static int firstDesigns(List<Spread> all) {
		for (int i = 0; i < all.size(); i++) {
			if (all.get(i) instanceof Spread.Designs) {
				return i;
			}
		}
		return 0;
	}

	private static int firstDusts(List<Spread> all) {
		for (int i = 0; i < all.size(); i++) {
			if (all.get(i) instanceof Spread.Dusts) {
				return i;
			}
		}
		return 0;
	}

	private void chapterPage(Ctx c, Chapter ch) {
		text(c, ch.title(), 26, 20, TITLE);
		fill(c, 26, 30, 118, 1, RULE);
		wrap(c, ch.text(), 26, 38, 118, INK, 10, 14);
		fill(c, 190, 34, 88, 88, 0xFFE6D9B8);
		fill(c, 190, 34, 88, 1, RULE);
		fill(c, 190, 121, 88, 1, RULE);
		fill(c, 190, 34, 1, 88, RULE);
		fill(c, 277, 34, 1, 88, RULE);
		item(c, ch.sample(), 202, 46, 64);
		item(c, ch.icon(), 226, 134, 16);
		center(c, ch.level() > 0 ? Component.translatable("screen.trimsgalore.journal.knowledge", ch.level())
			: Component.translatable("screen.trimsgalore.journal.start"), 234, 160, FAINT);
	}

	private void recipePages(Ctx c, Chapter ch, int page) {
		recipe(c, ch.recipes().get(page * 2), 26, 86);
		if (page * 2 + 1 < ch.recipes().size()) {
			recipe(c, ch.recipes().get(page * 2 + 1), 174, 234);
		}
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
		if (r.kind() == JournalChapters.Kind.CRAFT) {
			for (int i = 0; i < 9; i++) {
				slotOrLocked(c, r.inputs().get(i), x0 + 2 + (i % 3) * 18, gy + (i / 3) * 18, false, locked);
			}
			arrowRight(c, x0 + 62, gy + 22);
			outputSlot(c, r, x0 + 86, gy + 14, locked);
		} else {
			for (int i = 0; i < r.inputs().size(); i++) {
				slotOrLocked(c, r.inputs().get(i), x0 + 2 + i * 18, gy + 18, false, locked);
			}
			arrowRight(c, x0 + 62, gy + 22);
			outputSlot(c, r, x0 + 86, gy + 14, locked);
		}
		if (locked) {
			center(c, Component.translatable("screen.trimsgalore.journal.knowledge", r.level()), cx, gy + 66, LOCKED);
		} else {
			r.note().ifPresent(n -> wrapCentered(c, n, cx, gy + 66, 118, MUTED));
		}
	}

	private void slotOrLocked(Ctx c, Slot slot, int x, int y, boolean big, boolean locked) {
		if (locked && !slot.options().isEmpty()) {
			lockedSlot(c, x, y, big);
		} else {
			itemSlot(c, slot, x, y, big);
		}
	}

	private void outputSlot(Ctx c, Recipe r, int x, int y, boolean locked) {
		if (locked) {
			lockedSlot(c, x, y, true);
		} else {
			itemSlot(c, Slot.of(r.output()), x, y, true);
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
				fill(c, x + 13, y + 3, 32, 32, 0x99ECE1C4);
				lock(c, x + 49, y + 3, 0xFF6B4426);
			}
			String name = e.name();
			while (font.width(name) > 56 && name.length() > 2) {
				name = name.substring(0, name.length() - 2) + ".";
			}
			center(c, name, x + 29, y + 37, locked ? LOCKED : INK);
		}
		savePanel(c, data);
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
			int y = 32 + k * 14;
			boolean hot = hit(c, 24, y, 120, 13, () -> {
				selected = index;
				selectedDesign = true;
				cancelRename();
			});
			fill(c, 24, y, 120, 13, hot ? 0xFFE8DAB0 : 0xFFECE1C4);
			fill(c, 24, y + 12, 120, 1, RULE);
			String name = data.designs().get(index).name().orElse("");
			while (font.width(name) > 114 && name.length() > 2) {
				name = name.substring(0, name.length() - 2) + ".";
			}
			text(c, name, 28, y + 3, INK);
		}
		savePanel(c, data);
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
			ClientPlayNetworking.send(new DeleteJournalDesignPayload(index));
			selected = -1;
			cancelRename();
		}, false);
		y += 14;
		link(c, Component.translatable("screen.trimsgalore.journal.back"), 174, y, () -> {
			selected = -1;
			cancelRename();
		}, false);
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
			ClientPlayNetworking.send(new DeleteJournalEntryPayload(index));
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
		if (e.special()) {
			text(c, Component.translatable("screen.trimsgalore.journal.special"), 174, y, INK);
		}
	}

	/** The crafting tree of a dust made at the mortar: parts -> mortar -> dust, then + additive -> mortar -> styled dust. */
	private void tree(Ctx c, JournalEntry e) {
		int cx = 87;
		int y0 = 32;
		Map<Identifier, Integer> counts = new LinkedHashMap<>();
		for (Identifier id : e.parts()) {
			counts.merge(id, 1, Integer::sum);
		}
		int n = counts.size();
		int x0 = cx - n * 20 / 2 + 1;
		int i = 0;
		for (Map.Entry<Identifier, Integer> part : counts.entrySet()) {
			int x = x0 + i * 20;
			Item item = BuiltInRegistries.ITEM.getValue(part.getKey());
			itemSlot(c, Slot.of(new ItemStack(item, part.getValue())), x, y0, false);
			fill(c, x + 9, y0 + 18, 1, 5, FAINT);
			i++;
		}
		fill(c, x0 + 9, y0 + 23, (n - 1) * 20 + 1, 1, FAINT);
		fill(c, cx, y0 + 23, 1, 7, FAINT);
		itemSlot(c, Slot.of(new ItemStack(TrimsGaloreItems.MORTAR_AND_PESTLE)), cx - 9, y0 + 30, false);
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
		itemSlot(c, Slot.of(plain.get()), 66, 90, false);
		text(c, "+", 87, 95, FAINT);
		Slot additive = e.additive().map(id -> Slot.of(new ItemStack(BuiltInRegistries.ITEM.getValue(id)))).orElse(
			e.style().flatMap(this::styleHolder).map(h -> new Slot(h.value().additive().items().map(ItemStack::new).toList())).orElse(Slot.EMPTY));
		itemSlot(c, additive, 94, 90, false);
		fill(c, 75, 108, 1, 6, FAINT);
		fill(c, 103, 108, 1, 6, FAINT);
		fill(c, 75, 114, 29, 1, FAINT);
		fill(c, cx, 114, 1, 6, FAINT);
		itemSlot(c, Slot.of(new ItemStack(TrimsGaloreItems.MORTAR_AND_PESTLE)), cx - 9, 120, false);
		fill(c, cx, 138, 1, 6, FAINT);
		dustPreview(c, e, cx - 16, 146, 32);
	}
}
