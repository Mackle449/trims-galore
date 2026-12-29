package io.github.mackle449.trimsgalore.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.grindstone.Grinding;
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
 * Why: neither Fabric API nor data can change what a grindstone outputs; {@code computeResult} is the one place that
 * builds it. Changes nothing unless a lone trimmed piece is in the grindstone (then the trim is removed).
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

	@ModifyReturnValue(
		method = "computeResult(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;",
		at = @At("RETURN"))
	private ItemStack trimsgalore$removeTrim(ItemStack original, ItemStack first, ItemStack second) {
		return Grinding.result(original, first, second, trimsgalore$strips());
	}
}
