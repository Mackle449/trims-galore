package io.github.mackle449.trimsgalore.mixin;

import io.github.mackle449.trimsgalore.knowledge.KnowledgeGate;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.SmithingMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Why: smithing recipes are matched without a player, and the style/glow of a dust or the level of a written
 * template can only be checked against the knowledge of whoever holds the menu; {@code createResult} is the one
 * place that has both the result and the player. Empties the result when the player lacks the level; no effect
 * otherwise.
 */
@Mixin(SmithingMenu.class)
public abstract class SmithingMenuMixin extends ItemCombinerMenu {
	protected SmithingMenuMixin() {
		super(null, 0, null, null, null);
	}

	@Inject(method = "createResult", at = @At("TAIL"))
	private void trimsgalore$knowledgeGate(CallbackInfo ci) {
		ResultContainer results = this.resultSlots;
		KnowledgeGate.gateSmithing(this, this.player, results, this.getResultSlot());
	}
}
