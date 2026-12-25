package io.github.mackle449.trimsgalore.platform.neoforge;

import com.mojang.brigadier.CommandDispatcher;
import io.github.mackle449.trimsgalore.platform.DataHooks;
import io.github.mackle449.trimsgalore.platform.LootModifier;
import java.util.function.BiConsumer;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class NeoForgeDataHooks implements DataHooks {
	public NeoForgeDataHooks() {
	}

	@Override
	public void registerServerReloadListener(ResourceLocation id, PreparableReloadListener listener) {
		NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(listener));
	}

	@Override
	public void registerCommands(BiConsumer<CommandDispatcher<CommandSourceStack>, CommandBuildContext> registrar) {
		NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> registrar.accept(event.getDispatcher(), event.getBuildContext()));
	}

	/** No load source on NeoForge, so unlike Fabric every table gets the pools, even one another mod replaced. */
	@Override
	public void modifyLootTables(LootModifier modifier) {
		NeoForge.EVENT_BUS.addListener((LootTableLoadEvent event) ->
			modifier.modify(event.getKey(), event.getTable()::addPool, event.getRegistries()));
	}
}
