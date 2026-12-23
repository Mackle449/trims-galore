package io.github.mackle449.trimsgalore.client.compat.jei;

import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/** Every category's layout: the input slots (three to a row), an arrow, one result. */
final class JeiCategory implements IRecipeCategory<JeiCategory.Shown> {
	/** One recipe on screen; each input slot cycles through its stacks. */
	record Shown(List<List<ItemStack>> inputs, ItemStack output) {
	}

	private static final int SLOT = 18;
	private static final int WIDTH = 116;

	private final IRecipeType<Shown> type;
	private final IGuiHelper gui;
	private final IDrawable icon;
	private final int height;

	JeiCategory(IRecipeType<Shown> type, IGuiHelper gui, ItemLike icon, int rows) {
		this.type = type;
		this.gui = gui;
		this.icon = gui.createDrawableItemLike(icon);
		this.height = rows * SLOT;
	}

	@Override
	public IRecipeType<Shown> getRecipeType() {
		return type;
	}

	@Override
	public Component getTitle() {
		return Component.translatable("jei.trimsgalore." + type.getUid().getPath());
	}

	@Override
	public int getWidth() {
		return WIDTH;
	}

	@Override
	public int getHeight() {
		return height;
	}

	@Override
	public IDrawable getIcon() {
		return icon;
	}

	@Override
	public void setRecipe(IRecipeLayoutBuilder builder, Shown recipe, IFocusGroup focuses) {
		for (int i = 0; i < recipe.inputs().size(); i++) {
			builder.addInputSlot(1 + i % 3 * SLOT, 1 + i / 3 * SLOT).setStandardSlotBackground().addItemStacks(recipe.inputs().get(i));
		}
		builder.addOutputSlot(WIDTH - SLOT + 1, (height - SLOT) / 2 + 1).setStandardSlotBackground().add(recipe.output());
	}

	@Override
	public void draw(Shown recipe, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
		gui.getRecipeArrow().draw(graphics, 65, (height - 16) / 2);
	}
}
