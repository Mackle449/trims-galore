package io.github.mackle449.trimsgalore.platform;

import net.minecraft.world.level.GameRules;
import com.mojang.serialization.Codec;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.ItemLike;

/** Loader hooks that add content to vanilla systems. */
public interface ContentHooks {
	/** Registers a dynamic registry that is loaded from data packs and synced to clients. */
	<T> void registerSyncedDynamicRegistry(ResourceKey<? extends Registry<T>> key, Codec<T> codec);

	/** Registers one of our advancement triggers when the loader allows it (vanilla's list is not thread-safe). */
	void registerCriterion(CriterionTrigger<?> trigger);

	/** Registers a boolean game rule; 1.21.1 rules are named keys, not registry entries. */
	GameRules.Key<GameRules.BooleanValue> booleanGameRule(String name, GameRules.Category category, boolean defaultValue);

	/**
	 * Appends the items to the end of the creative tab, in list order. Pass the {@code Registered}; implementations
	 * call {@code get()} when allowed.
	 */
	void addToCreativeTab(ResourceKey<CreativeModeTab> tab, List<? extends Supplier<? extends ItemLike>> items);
}
