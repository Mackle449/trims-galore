package io.github.mackle449.trimsgalore;

import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/**
 * The per-world game rule {@code trimsgalore:easier_recipes} (default off): 1 of each material and the style additive
 * per tuner craft; one additive or gem per mortar bowl.
 */
public final class EasierRecipes {
	public static final GameRule<Boolean> RULE = GameRuleBuilder.forBoolean(false)
		.category(GameRuleCategory.MISC)
		.buildAndRegister(TrimsGalore.id("easier_recipes"));

	private EasierRecipes() {
	}
}
