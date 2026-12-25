package io.github.mackle449.trimsgalore.platform.fabric;

import com.mojang.serialization.Codec;
import io.github.mackle449.trimsgalore.platform.ContentHooks;
import io.github.mackle449.trimsgalore.platform.GameRuleListeners;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.ItemLike;

public final class FabricContentHooks implements ContentHooks {
	public FabricContentHooks() {
	}

	@Override
	public <T> void registerSyncedDynamicRegistry(ResourceKey<? extends Registry<T>> key, Codec<T> codec) {
		DynamicRegistries.registerSynced(key, codec);
	}

	@Override
	public void registerCriterion(CriterionTrigger<?> trigger) {
		CriteriaTriggers.register(trigger); // opened by the access widener
	}

	@Override
	public GameRules.Key<GameRules.BooleanValue> booleanGameRule(String name, GameRules.Category category, boolean defaultValue) {
		return GameRuleRegistry.register(name, category,
			GameRuleFactory.createBooleanRule(defaultValue, (server, rule) -> GameRuleListeners.fire(name, server)));
	}

	@Override
	public void addToCreativeTab(ResourceKey<CreativeModeTab> tab, List<? extends Supplier<? extends ItemLike>> items) {
		ItemGroupEvents.modifyEntriesEvent(tab).register(entries -> {
			for (Supplier<? extends ItemLike> item : items) {
				entries.accept(item.get());
			}
		});
	}
}
