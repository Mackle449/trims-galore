package io.github.mackle449.trimsgalore.mixin;

import io.github.mackle449.trimsgalore.platform.SaveCarryOver;
import io.github.mackle449.trimsgalore.platform.Services;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Why: a world moved between Fabric and NeoForge keeps our player data only if the other loader's attachments move
 * before either loader reads the tag; no API sees the raw player tag. {@code Entity.load} is where every path ends up:
 * a player file on a dedicated server and the host's {@code level.dat} data in singleplayer. Server side only.
 */
@Mixin(Entity.class)
public class EntityLoadMixin {
	// Moves our player attachments saved by the other loader; no API sees the raw player tag before attachments load.
	@Inject(method = "load", at = @At("HEAD"))
	private void trimsgalore$carryOver(CompoundTag tag, CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayer) {
			SaveCarryOver.migrate(tag, Services.PLAYER_DATA.saveLayout());
		}
	}
}
