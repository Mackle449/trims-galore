package io.github.mackle449.trimsgalore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeGate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Why: vanilla recipe matching has no player, and {@code slotChangedCraftingGrid} (shared by the crafting table
 * and the 2x2 grid) is where the result is chosen with the crafting player in hand; Fabric API has no hook for it.
 * Making {@code setRecipeUsed} report "not allowed" leaves the result slot empty when the player lacks the knowledge
 * level the recipe or its result needs. It changes nothing for players who have it.
 */
@Mixin(CraftingMenu.class)
public class CraftingMenuMixin {
	@WrapOperation(
		method = "slotChangedCraftingGrid",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/ResultContainer;setRecipeUsed(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/crafting/RecipeHolder;)Z"))
	private static boolean trimsgalore$knowledgeGate(ResultContainer results, ServerPlayer player, RecipeHolder<?> holder,
			Operation<Boolean> original, @Local(argsOnly = true) CraftingContainer container) {
		if (!original.call(results, player, holder)) {
			return false;
		}
		if (!KnowledgeGate.allowCraft(player, holder, container.asCraftInput())) {
			results.setRecipeUsed(null); // a denied recipe must never be awarded or unlocked later
			return false;
		}
		return true;
	}
}
