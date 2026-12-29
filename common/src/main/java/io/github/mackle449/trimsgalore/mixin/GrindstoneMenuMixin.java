package io.github.mackle449.trimsgalore.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.grindstone.Grinding;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Why: neither loader's API nor data can change what a grindstone outputs; {@code createResult} is the one place that
 * fills the result slot. Changes nothing unless a lone trimmed piece or trim template is in
 * the grindstone (the trim is removed, or the template becomes shards).
 */
@Mixin(GrindstoneMenu.class)
public class GrindstoneMenuMixin {
	@Shadow
	@Final
	private ContainerLevelAccess access;

	/** The server option: only a server menu has a level access; a client menu reads the synced copy. */
	@Unique
	private boolean trimsgalore$strips() {
		return this.access.evaluate((level, pos) -> TrimsGaloreConfig.grindstoneStripsTrims())
			.orElseGet(TrimsGaloreConfig::syncedGrindstoneStripsTrims);
	}

	@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
		at = @At("TAIL"))
	private void trimsgalore$tellInputSlots(CallbackInfo ci) {
		GrindstoneMenu menu = (GrindstoneMenu) (Object) this;
		for (int i : new int[] {GrindstoneMenu.INPUT_SLOT, GrindstoneMenu.ADDITIONAL_SLOT}) {
			// Another mod may have swapped in its own slot, which lacks our mixin (#282): leave it alone.
			if (menu.getSlot(i) instanceof Grinding.InputSlot slot) {
				slot.trimsgalore$setStrips(this::trimsgalore$strips);
			}
		}
	}

	// Each place vanilla fills the result slot, not the method's end: vanilla leaves early for a lone unenchanted piece
	// (the very one we strip), and Forge's event, which fills the slot elsewhere, keeps its say.
	@WrapOperation(method = "createResult()V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/Container;setItem(ILnet/minecraft/world/item/ItemStack;)V"))
	private void trimsgalore$removeTrim(Container results, int slot, ItemStack stack, Operation<Void> original) {
		GrindstoneMenu menu = (GrindstoneMenu) (Object) this;
		original.call(results, slot, Grinding.result(stack, menu.repairSlots.getItem(0), menu.repairSlots.getItem(1),
			trimsgalore$strips()));
	}
}
