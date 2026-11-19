package io.github.mackle449.trimsgalore.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeGate;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.CrafterBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Why: a Crafter has no player, so the knowledge gate cannot apply; this is the one place it picks the recipe for
 * both the signal and the dispense. A recipe or dust result that needs any knowledge level counts as no match, so
 * Crafters cannot bypass the gate; level-0 recipes (mortar, plain dust) still autocraft.
 */
@Mixin(CrafterBlock.class)
public class CrafterBlockMixin {
	@ModifyReturnValue(method = "getPotentialResults", at = @At("RETURN"))
	private static Optional<RecipeHolder<CraftingRecipe>> trimsgalore$knowledgeGate(
			Optional<RecipeHolder<CraftingRecipe>> original, ServerLevel level, CraftingInput input) {
		return original.filter(holder -> KnowledgeGate.crafterMayCraft(holder, input));
	}
}
