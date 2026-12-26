package io.github.mackle449.trimsgalore;

import io.github.mackle449.trimsgalore.platform.Services;
import net.minecraft.world.level.GameRules;

/**
 * The per-world game rule {@code trimsgalore:easier_recipes} (default off): 1 of each material and the style additive
 * per tuner craft; one additive or gem per mortar bowl.
 */
public final class EasierRecipes {
	public static final GameRules.Key<GameRules.BooleanValue> RULE =
		Services.CONTENT.booleanGameRule("trimsgalore:easier_recipes", GameRules.Category.MISC, false);

	private EasierRecipes() {
	}
}
