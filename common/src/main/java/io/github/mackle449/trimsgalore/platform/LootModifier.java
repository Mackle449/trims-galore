package io.github.mackle449.trimsgalore.platform;

import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootPool;

/** Adds pools to a loot table as it loads. */
@FunctionalInterface
public interface LootModifier {
	/** Called once per loading loot table; {@code addPool} appends a pool to it. */
	void modify(ResourceLocation table, Consumer<LootPool> addPool);
}
