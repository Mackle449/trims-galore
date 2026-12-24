package io.github.mackle449.trimsgalore.client.compat.emi;

import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes.Category;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes.Shown;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** As JEI's: the input grid, an arrow, one result; the station's page has its text below. */
final class EmiPage extends BasicEmiRecipe {
	private static final int SLOT = 18;
	private static final int TEXT_WIDTH = 150;
	/** The width of the station's slot, arrow and result. */
	private static final int CUT_WIDTH = 82;
	private static final int CUT_HEIGHT = 34;

	private final Category kind;
	private final Shown recipe;

	EmiPage(EmiRecipeCategory tab, Category kind, Shown recipe, int index) {
		super(tab, TrimsGalore.id("/" + kind.path() + "/" + index),
			kind == Category.TRIMMING_STATION ? TEXT_WIDTH : kind.columns() * SLOT + 7 + 31 + SLOT, 0);
		this.kind = kind;
		this.recipe = recipe;
		inputs = recipe.inputs().stream().map(slot -> EmiIngredient.of(TrimsGaloreEmiPlugin.stacks(slot))).toList();
		outputs = TrimsGaloreEmiPlugin.stacks(recipe.outputs());
	}

	private static List<FormattedCharSequence> text() {
		return Minecraft.getInstance().font.split(ViewerRecipes.stationText(), TEXT_WIDTH);
	}

	private static int line() {
		return Minecraft.getInstance().font.lineHeight + 2;
	}

	@Override
	public int getDisplayHeight() {
		return kind == Category.TRIMMING_STATION ? CUT_HEIGHT + text().size() * line() : kind.rows() * SLOT;
	}

	/** An alternating recipe stands for many: a recipe tree would mix their ingredients up. */
	@Override
	public boolean supportsRecipeTree() {
		return recipe.outputs().size() == 1;
	}

	@Override
	public void addWidgets(WidgetHolder widgets) {
		if (kind == Category.TRIMMING_STATION) {
			int left = (TEXT_WIDTH - CUT_WIDTH) / 2;
			slot(widgets, recipe.inputs().getFirst(), left, 8);
			widgets.addTexture(EmiTexture.EMPTY_ARROW, left + 26, 9);
			slot(widgets, recipe.outputs(), left + 56, 4).large(true).recipeContext(this);
			List<FormattedCharSequence> lines = text();
			for (int i = 0; i < lines.size(); i++) {
				widgets.addText(lines.get(i), 0, CUT_HEIGHT + i * line(), 0xFF404040, false);
			}
			return;
		}
		for (int i = 0; i < recipe.inputs().size(); i++) {
			slot(widgets, recipe.inputs().get(i), i % kind.columns() * SLOT, i / kind.columns() * SLOT);
		}
		int height = kind.rows() * SLOT;
		int arrow = kind.columns() * SLOT + 7;
		widgets.addTexture(EmiTexture.EMPTY_ARROW, arrow, (height - 17) / 2);
		slot(widgets, recipe.outputs(), arrow + 31, (height - SLOT) / 2).recipeContext(this);
	}

	/** Several stacks show one a second, every such slot of the page at the same index. */
	private static SlotWidget slot(WidgetHolder widgets, List<ItemStack> items, int x, int y) {
		List<EmiStack> stacks = TrimsGaloreEmiPlugin.stacks(items);
		if (stacks.size() < 2) {
			return widgets.addSlot(stacks.isEmpty() ? EmiStack.EMPTY : stacks.getFirst(), x, y);
		}
		return widgets.addGeneratedSlot(random -> stacks.get((int) (System.currentTimeMillis() / 1000 % stacks.size())), 0, x, y);
	}
}
