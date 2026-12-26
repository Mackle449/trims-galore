package io.github.mackle449.trimsgalore.client.compat.rei;

import io.github.mackle449.trimsgalore.client.compat.viewer.ViewerRecipes.Shown;
import java.util.List;
import java.util.Optional;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.resources.ResourceLocation;

/** One {@link Shown} recipe. */
record ReiDisplay(CategoryIdentifier<ReiDisplay> category, Shown recipe) implements Display {
	@Override
	public List<EntryIngredient> getInputEntries() {
		return recipe.inputs().stream().map(EntryIngredients::ofItemStacks).toList();
	}

	@Override
	public List<EntryIngredient> getOutputEntries() {
		return List.of(EntryIngredients.ofItemStacks(recipe.outputs()));
	}

	@Override
	public CategoryIdentifier<?> getCategoryIdentifier() {
		return category;
	}

	@Override
	public Optional<ResourceLocation> getDisplayLocation() {
		return Optional.empty();
	}
}
