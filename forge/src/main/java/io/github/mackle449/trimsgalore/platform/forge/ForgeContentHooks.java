package io.github.mackle449.trimsgalore.platform.forge;

import com.mojang.serialization.Codec;
import io.github.mackle449.trimsgalore.platform.ContentHooks;
import io.github.mackle449.trimsgalore.platform.GameRuleListeners;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DataPackRegistryEvent;

public final class ForgeContentHooks implements ContentHooks {
	public ForgeContentHooks() {
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T> void registerSyncedDynamicRegistry(ResourceKey<? extends Registry<T>> key, Codec<T> codec) {
		ForgeBus.mod().addListener((DataPackRegistryEvent.NewRegistry event) -> event.dataPackRegistry((ResourceKey<Registry<T>>) key, codec, codec));
	}

	@Override
	public void registerCriterion(CriterionTrigger<?> trigger) {
		ForgeBus.mod().addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
			CriteriaTriggers.register(trigger); // opened by the access transformer
		}));
	}

	@Override
	public GameRules.Key<GameRules.BooleanValue> booleanGameRule(String name, GameRules.Category category, boolean defaultValue) {
		return GameRules.register(name, category,
			GameRules.BooleanValue.create(defaultValue, (server, rule) -> GameRuleListeners.fire(name, server)));
	}

	@Override
	public void addToCreativeTab(ResourceKey<CreativeModeTab> tab, List<? extends Supplier<? extends ItemLike>> items) {
		ForgeBus.mod().addListener((BuildCreativeModeTabContentsEvent event) -> {
			if (event.getTabKey().equals(tab)) {
				for (Supplier<? extends ItemLike> item : items) {
					event.accept(item);
				}
			}
		});
	}
}
