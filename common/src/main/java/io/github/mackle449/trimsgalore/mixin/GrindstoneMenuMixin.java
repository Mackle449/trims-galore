package io.github.mackle449.trimsgalore.mixin;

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
 * fills the result slot (Forge's event included). Changes nothing unless a lone trimmed piece or trim template is in
 * the grindstone (the trim is removed, or the template becomes shards).
 */
@Mixin(GrindstoneMenu.class)
public class GrindstoneMenuMixin {
	@Shadow
	@Final
	private ContainerLevelAccess access;

	@Shadow
	@Final
	private Container resultSlots;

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
			((Grinding.InputSlot) menu.getSlot(i)).trimsgalore$setStrips(this::trimsgalore$strips);
		}
	}

	// Every return, not the tail alone: vanilla leaves early for a lone unenchanted piece, the very one we strip.
	@Inject(method = "createResult()V", at = @At("RETURN"))
	private void trimsgalore$removeTrim(CallbackInfo ci) {
		GrindstoneMenu menu = (GrindstoneMenu) (Object) this;
		this.resultSlots.setItem(0, Grinding.result(this.resultSlots.getItem(0), menu.repairSlots.getItem(0), menu.repairSlots.getItem(1),
			trimsgalore$strips()));
		menu.broadcastChanges();
	}
}
