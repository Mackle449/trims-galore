package io.github.mackle449.trimsgalore.platform;

import com.mojang.serialization.Codec;
import net.minecraft.resources.ResourceLocation;

/** Loader hooks for per-player saved data. */
public interface PlayerDataHooks {
	/**
	 * Creates player data that is saved under {@code id}, kept on death and synced to the owning player only (the loader
	 * syncs it through {@code codec}); call from a static initializer, use {@code get}/{@code set} only after init.
	 */
	<T> PlayerData<T> create(ResourceLocation id, Codec<T> codec, T empty);

	/** Where this loader keeps attachments in the player tag. */
	SaveCarryOver.SaveLayout saveLayout();
}
