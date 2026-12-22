package io.github.mackle449.trimsgalore;

import io.github.mackle449.trimsgalore.platform.Services;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/**
 * The per-world game rule {@code trimsgalore:easier_recipes} (default off): 1 of each material and the style additive
 * per tuner craft; one additive or gem per mortar bowl.
 */
public final class EasierRecipes {
	public static final GameRule<Boolean> RULE = Services.CONTENT.registerBooleanGameRule(TrimsGalore.id("easier_recipes"), GameRuleCategory.MISC, false);

	private EasierRecipes() {
	}
}
