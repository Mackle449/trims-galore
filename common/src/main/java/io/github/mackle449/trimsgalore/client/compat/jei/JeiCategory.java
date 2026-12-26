package io.github.mackle449.trimsgalore.client.compat.jei;

import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes.Category;
import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes.Shown;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * The input grid, an arrow, one result; slots that alternate are linked. The station's page is laid out as JEI's
 * Stonecutting page, centered, with its text below.
 */
final class JeiCategory implements IRecipeCategory<Shown> {
	private static final int SLOT = 18;
	private static final int TEXT_WIDTH = 150;
	/** JEI's Stonecutting page. */
	private static final int CUT_WIDTH = 82;
	private static final int CUT_HEIGHT = 34;

	private final IRecipeType<Shown> type;
	private final Category category;
	private final IDrawable icon;

	JeiCategory(IRecipeType<Shown> type, IGuiHelper gui, Category category) {
		this.type = type;
		this.category = category;
		this.icon = gui.createDrawableItemLike(category.icon());
	}

	@Override
	public IRecipeType<Shown> getRecipeType() {
		return type;
	}

	@Override
	public Component getTitle() {
		return category.title();
	}

	private boolean station() {
		return category == Category.TRIMMING_STATION;
	}

	private int arrowX() {
		return category.columns() * SLOT + 7;
	}

	@Override
	public int getWidth() {
		return station() ? TEXT_WIDTH : arrowX() + 32 + SLOT - 1;
	}

	@Override
	public int getHeight() {
		if (!station()) {
			return category.rows() * SLOT;
		}
		var font = Minecraft.getInstance().font;
		return CUT_HEIGHT + font.split(ViewerRecipes.stationText(), TEXT_WIDTH).size() * (font.lineHeight + 2);
	}

	@Override
	public IDrawable getIcon() {
		return icon;
	}

	@Override
	public void setRecipe(IRecipeLayoutBuilder builder, Shown recipe, IFocusGroup focuses) {
		int left = (TEXT_WIDTH - CUT_WIDTH) / 2;
		List<IRecipeSlotBuilder> linked = new ArrayList<>();
		for (int i = 0; i < recipe.inputs().size(); i++) {
			IRecipeSlotBuilder slot = station() ? builder.addInputSlot(left + 1, 9)
				: builder.addInputSlot(1 + i % category.columns() * SLOT, 1 + i / category.columns() * SLOT);
			add(linked, slot.setStandardSlotBackground(), recipe.inputs().get(i));
		}
		IRecipeSlotBuilder output = station() ? builder.addOutputSlot(left + 61, 9).setOutputSlotBackground()
			: builder.addOutputSlot(arrowX() + 32, (getHeight() - SLOT) / 2 + 1).setStandardSlotBackground();
		add(linked, output, recipe.outputs());
		if (linked.size() > 1) {
			builder.createFocusLink(linked.toArray(IRecipeSlotBuilder[]::new));
		}
	}

	private static void add(List<IRecipeSlotBuilder> linked, IRecipeSlotBuilder slot, List<net.minecraft.world.item.ItemStack> stacks) {
		slot.addItemStacks(stacks);
		if (stacks.size() > 1) {
			linked.add(slot);
		}
	}

	@Override
	public void createRecipeExtras(IRecipeExtrasBuilder builder, Shown recipe, IFocusGroup focuses) {
		if (station()) {
			builder.addRecipeArrowWidget().setPosition((TEXT_WIDTH - CUT_WIDTH) / 2 + 26, 9);
			builder.addText(ViewerRecipes.stationText(), TEXT_WIDTH, getHeight() - CUT_HEIGHT).setPosition(0, CUT_HEIGHT)
				.setColor(0xFF404040);
		} else {
			builder.addRecipeArrowWidget().setPosition(arrowX(), (getHeight() - 16) / 2);
		}
	}
}
