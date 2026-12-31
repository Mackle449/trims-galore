package io.github.mackle449.trimsgalore.platform.fabric;

import com.mojang.serialization.Codec;
import io.github.mackle449.trimsgalore.platform.ContentHooks;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.fabricmc.fabric.api.item.v1.ComponentTooltipAppenderRegistry;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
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

public final class FabricContentHooks implements ContentHooks {
	public FabricContentHooks() {
	}

	@Override
	public <T> void registerSyncedDynamicRegistry(ResourceKey<? extends Registry<T>> key, Codec<T> codec) {
		DynamicRegistries.registerSynced(key, codec);
	}

	@Override
	public <T extends BlockEntity> BlockEntityType<T> blockEntityType(BiFunction<BlockPos, BlockState, T> factory, Block block) {
		return FabricBlockEntityTypeBuilder.<T>create(factory::apply, block).build();
	}

	@Override
	public GameRule<Boolean> booleanGameRule(GameRuleCategory category, boolean defaultValue) {
		return GameRuleBuilder.forBoolean(defaultValue).category(category).build();
	}

	@Override
	public void addToCreativeTab(ResourceKey<CreativeModeTab> tab, List<? extends Supplier<? extends ItemLike>> items) {
		ItemGroupEvents.modifyEntriesEvent(tab).register(entries -> {
			for (Supplier<? extends ItemLike> item : items) {
				entries.accept(item.get());
			}
		});
	}

	@Override
	public void addTooltipProvider(Supplier<? extends DataComponentType<? extends TooltipProvider>> type) {
		ComponentTooltipAppenderRegistry.addLast(type.get());
	}

	@Override
	public void addTooltipProviderBeforeTrim(Supplier<? extends DataComponentType<? extends TooltipProvider>> type) {
		ComponentTooltipAppenderRegistry.addBefore(DataComponents.TRIM, type.get());
	}

	@Override
	public <T> void setDefaultComponent(Predicate<Item> items, DataComponentType<T> type, T value) {
		DefaultItemComponentEvents.MODIFY.register(context -> context.modify(items,
			(builder, item) -> builder.set(type, value)));
	}
}
