package io.github.mackle449.trimsgalore.client.mixin;

import net.minecraft.client.gui.screens.inventory.ItemCombinerScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Why a mixin: the preview stand is told of a result only when the client crafted it too. Ours is known to the server
 * alone ({@code DustTrimAnyRecipe}), and a result it sends reaches the slot but not the stand.
 */
@Mixin(SmithingScreen.class)
abstract class SmithingScreenMixin extends ItemCombinerScreen<SmithingMenu> {
	@Unique
	private ItemStack trimsgalore$shown = ItemStack.EMPTY;

	private SmithingScreenMixin(SmithingMenu menu, Inventory inventory, Component title, ResourceLocation texture) {
		super(menu, inventory, title, texture);
	}

	@Shadow
	private void updateArmorStandPreview(ItemStack stack) {
	}

	@Inject(method = "containerTick", at = @At("TAIL"))
	private void trimsgalore$followResult(CallbackInfo ci) {
		ItemStack result = menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
		if (!ItemStack.matches(result, trimsgalore$shown)) {
			trimsgalore$shown = result.copy();
			updateArmorStandPreview(result);
		}
	}
}
