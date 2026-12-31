package io.github.mackle449.trimsgalore.platform;

import com.mojang.serialization.Codec;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.TooltipProvider;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/** Loader hooks that add content to vanilla systems. */
public interface ContentHooks {
	/** Registers a dynamic registry that is loaded from data packs and synced to clients. */
	<T> void registerSyncedDynamicRegistry(ResourceKey<? extends Registry<T>> key, Codec<T> codec);

	/** A block entity type for one block: vanilla's constructor is private on 1.21.11, each loader has its way in. */
	<T extends BlockEntity> BlockEntityType<T> blockEntityType(BiFunction<BlockPos, BlockState, T> factory, Block block);

	/** Builds a boolean game rule without registering it; register it in {@code Registries.GAME_RULE}. */
	GameRule<Boolean> booleanGameRule(GameRuleCategory category, boolean defaultValue);

	/**
	 * Appends the items to the end of the creative tab, in list order. Pass the {@code Registered}; implementations
	 * call {@code get()} when allowed.
	 */
	void addToCreativeTab(ResourceKey<CreativeModeTab> tab, List<? extends Supplier<? extends ItemLike>> items);

	/**
	 * Appends a component type that renders its own tooltip line, after the ones already added. Pass the
	 * {@code Registered}; implementations call {@code get()} when allowed.
	 */
	void addTooltipProvider(Supplier<? extends DataComponentType<? extends TooltipProvider>> type);

	/** As {@link #addTooltipProvider}, but directly before vanilla's {@code minecraft:trim} lines. */
	void addTooltipProviderBeforeTrim(Supplier<? extends DataComponentType<? extends TooltipProvider>> type);

	/** Adds a default component to every item the predicate accepts. */
	<T> void setDefaultComponent(Predicate<Item> items, DataComponentType<T> type, T value);
}
