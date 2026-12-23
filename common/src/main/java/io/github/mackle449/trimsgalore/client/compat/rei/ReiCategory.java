package io.github.mackle449.trimsgalore.client.compat.rei;

import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes.Category;
import java.util.ArrayList;
import java.util.List;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.network.chat.Component;

/** Every category's layout, as JEI's: the input slots (three to a row), an arrow, one result. */
record ReiCategory(CategoryIdentifier<ReiDisplay> getCategoryIdentifier, Category category) implements DisplayCategory<ReiDisplay> {
	private static final int SLOT = 18;
	private static final int WIDTH = 116;
	private static final int PAD = 5;

	@Override
	public Component getTitle() {
		return Component.translatable("jei.trimsgalore." + category.path());
	}

	@Override
	public Renderer getIcon() {
		return EntryStacks.of(category.icon());
	}

	@Override
	public int getDisplayWidth(ReiDisplay display) {
		return WIDTH + 2 * PAD;
	}

	@Override
	public int getDisplayHeight() {
		return category.rows() * SLOT + 2 * PAD;
	}

	@Override
	public List<Widget> setupDisplay(ReiDisplay display, Rectangle bounds) {
		int x = bounds.x + PAD;
		int y = bounds.y + PAD;
		int height = category.rows() * SLOT;
		List<Widget> widgets = new ArrayList<>();
		widgets.add(Widgets.createRecipeBase(bounds));
		widgets.add(Widgets.createArrow(new Point(x + 65, y + (height - 16) / 2)));
		var inputs = display.getInputEntries();
		for (int i = 0; i < inputs.size(); i++) {
			widgets.add(Widgets.createSlot(new Point(x + 1 + i % 3 * SLOT, y + 1 + i / 3 * SLOT)).entries(inputs.get(i)).markInput());
		}
		widgets.add(Widgets.createSlot(new Point(x + WIDTH - SLOT + 1, y + (height - SLOT) / 2 + 1))
			.entries(display.getOutputEntries().getFirst()).markOutput());
		return widgets;
	}
}
