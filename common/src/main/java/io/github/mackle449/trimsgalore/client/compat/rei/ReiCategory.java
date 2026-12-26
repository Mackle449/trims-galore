package io.github.mackle449.trimsgalore.client.compat.rei;

import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes.Category;
import java.util.ArrayList;
import java.util.List;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Slot;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

/** As JEI's: the input grid, an arrow, one result; the station's page has its text below. */
record ReiCategory(CategoryIdentifier<ReiDisplay> getCategoryIdentifier, Category category) implements DisplayCategory<ReiDisplay> {
	private static final int SLOT = 18;
	private static final int PAD = 5;
	private static final int TEXT_WIDTH = 140;
	private static final int LINE = 11;
	private static final int CUT_HEIGHT = 30;

	@Override
	public Component getTitle() {
		return category.title();
	}

	@Override
	public Renderer getIcon() {
		return EntryStacks.of(category.icon());
	}

	private boolean station() {
		return category == Category.TRIMMING_STATION;
	}

	private int width() {
		return station() ? TEXT_WIDTH : category.columns() * SLOT + 7 + 32 + SLOT - 1;
	}

	private static List<FormattedText> text() {
		return Minecraft.getInstance().font.getSplitter().splitLines(ViewerRecipes.stationText(), TEXT_WIDTH, Style.EMPTY);
	}

	@Override
	public int getDisplayWidth(ReiDisplay display) {
		return width() + 2 * PAD;
	}

	@Override
	public int getDisplayHeight() {
		return (station() ? CUT_HEIGHT + text().size() * LINE : category.rows() * SLOT) + 2 * PAD;
	}

	@Override
	public List<Widget> setupDisplay(ReiDisplay display, Rectangle bounds) {
		int x = bounds.x + PAD;
		int y = bounds.y + PAD;
		List<Widget> widgets = new ArrayList<>();
		widgets.add(Widgets.createRecipeBase(bounds));
		var inputs = display.getInputEntries();
		EntryIngredient output = display.getOutputEntries().getFirst();
		if (station()) {
			int left = x + (TEXT_WIDTH - 82) / 2;
			widgets.add(Widgets.createArrow(new Point(left + 26, y + 9)));
			widgets.add(input(new Point(left + 1, y + 9), inputs.getFirst()));
			widgets.add(Widgets.createResultSlotBackground(new Point(left + 61, y + 9)));
			widgets.add(output(new Point(left + 61, y + 9), output).disableBackground());
			List<FormattedText> lines = text();
			for (int i = 0; i < lines.size(); i++) {
				widgets.add(Widgets.createLabel(new Point(x, y + CUT_HEIGHT + i * LINE), Component.literal(lines.get(i).getString(Integer.MAX_VALUE)))
					.leftAligned().noShadow().color(0xFF404040, 0xFFBBBBBB));
			}
			return widgets;
		}
		int height = category.rows() * SLOT;
		int arrow = x + category.columns() * SLOT + 7;
		widgets.add(Widgets.createArrow(new Point(arrow, y + (height - 16) / 2)));
		for (int i = 0; i < inputs.size(); i++) {
			widgets.add(input(new Point(x + 1 + i % category.columns() * SLOT, y + 1 + i / category.columns() * SLOT), inputs.get(i)));
		}
		widgets.add(output(new Point(arrow + 32, y + (height - SLOT) / 2 + 1), output));
		return widgets;
	}

	// REI cuts a marked slot down to the looked-up stack, which would leave the other alternating slots out of step.
	private static Slot input(Point point, EntryIngredient entries) {
		Slot slot = Widgets.createSlot(point).entries(entries);
		return entries.size() > 1 ? slot : slot.markInput();
	}

	private static Slot output(Point point, EntryIngredient entries) {
		Slot slot = Widgets.createSlot(point).entries(entries);
		return entries.size() > 1 ? slot : slot.markOutput();
	}
}
