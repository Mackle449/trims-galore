package io.github.mackle449.trimsgalore.platform.neoforge;

import com.mojang.serialization.Codec;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.ContentHooks;
import io.github.mackle449.trimsgalore.platform.GameRuleListeners;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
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
	public GameRules.Key<GameRules.BooleanValue> booleanGameRule(String name, GameRules.Category category, boolean defaultValue) {
		return GameRules.register(name, category,
			GameRules.BooleanValue.create(defaultValue, (server, rule) -> GameRuleListeners.fire(name, server)));
	}

	@Override
	public void addToCreativeTab(ResourceKey<CreativeModeTab> tab, List<? extends Supplier<? extends ItemLike>> items) {
		NeoForgeBus.mod().addListener((BuildCreativeModeTabContentsEvent event) -> {
			if (event.getTabKey().equals(tab) && !TrimsGalore.hideItems.getAsBoolean()) {
				for (Supplier<? extends ItemLike> item : items) {
					event.accept(item.get());
				}
			}
		});
	}
}
