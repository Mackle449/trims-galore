package io.github.mackle449.trimsgalore.platform.neoforge;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.serialization.Codec;
import io.github.mackle449.trimsgalore.platform.ContentHooks;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.TooltipProvider;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleType;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

public final class NeoForgeContentHooks implements ContentHooks {
	public NeoForgeContentHooks() {
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T> void registerSyncedDynamicRegistry(ResourceKey<? extends Registry<T>> key, Codec<T> codec) {
		NeoForgeBus.mod().addListener((DataPackRegistryEvent.NewRegistry event) -> event.dataPackRegistry((ResourceKey<Registry<T>>) key, codec, codec));
	}

	@Override
	public <T extends BlockEntity> BlockEntityType<T> blockEntityType(BiFunction<BlockPos, BlockState, T> factory, Block block) {
		return new BlockEntityType<>(factory::apply, Set.of(block));
	}

	@Override
	public GameRule<Boolean> booleanGameRule(GameRuleCategory category, boolean defaultValue) {
		// The arguments vanilla's GameRules.registerBoolean passes, without registering.
		return new GameRule<>(category, GameRuleType.BOOL, BoolArgumentType.bool(), GameRuleTypeVisitor::visitBoolean, Codec.BOOL,
			b -> b ? 1 : 0, defaultValue, FeatureFlagSet.of());
	}

	@Override
	public void addToCreativeTab(ResourceKey<CreativeModeTab> tab, List<? extends Supplier<? extends ItemLike>> items) {
		NeoForgeBus.mod().addListener((BuildCreativeModeTabContentsEvent event) -> {
			if (event.getTabKey().equals(tab)) {
				for (Supplier<? extends ItemLike> item : items) {
					event.accept(item.get());
				}
			}
		});
	}

	@Override
	public void addTooltipProvider(Supplier<? extends DataComponentType<? extends TooltipProvider>> type) {
		// 21.11 has no tooltip appender API: the event inserts the line where 26.3 shows it.
		NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> insertTooltip(event, type.get()));
	}

	/** After vanilla's component lines and the advanced durability line, before the advanced item id. */
	private static <T extends TooltipProvider> void insertTooltip(ItemTooltipEvent event, DataComponentType<T> type) {
		ItemStack stack = event.getItemStack();
		List<Component> ours = new ArrayList<>();
		stack.addToTooltip(type, event.getContext(), stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT),
			ours::add, event.getFlags());
		List<Component> lines = event.getToolTip();
		int id = event.getFlags().isAdvanced() ? lines.lastIndexOf(Component.literal(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())
			.withStyle(ChatFormatting.DARK_GRAY)) : -1;
		lines.addAll(id < 0 ? lines.size() : id, ours);
	}

	@Override
	public void addTooltipProviderBeforeTrim(Supplier<? extends DataComponentType<? extends TooltipProvider>> type) {
		// 21.11 has no appender API: NeoForgeTrimTooltipMixin emits these lines at vanilla's trim step.
	}

	@Override
	public <T> void setDefaultComponent(Predicate<Item> items, DataComponentType<T> type, T value) {
		NeoForgeBus.mod().addListener((ModifyDefaultComponentsEvent event) ->
			event.modifyMatching(items::test, builder -> builder.set(type, value)));
	}
}
