package io.github.mackle449.trimsgalore.platform.forge;

import com.mojang.brigadier.CommandDispatcher;
import io.github.mackle449.trimsgalore.platform.DataHooks;
import io.github.mackle449.trimsgalore.platform.LootModifier;
import java.util.function.BiConsumer;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.event.RegisterCommandsEvent;

public final class ForgeDataHooks implements DataHooks {
	public ForgeDataHooks() {
	}

	@Override
	public void registerServerReloadListener(ResourceLocation id, PreparableReloadListener listener) {
		MinecraftForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(listener));
	}

	@Override
	public void registerCommands(BiConsumer<CommandDispatcher<CommandSourceStack>, CommandBuildContext> registrar) {
		MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> registrar.accept(event.getDispatcher(), event.getBuildContext()));
	}

	/**
	 * No load source on Forge, so unlike Fabric every table gets the pools, even one another mod replaced. The event
	 * skips tables that come from data packs; {@link DataPackLoot} rolls the pools for those.
	 */
	@Override
	public void modifyLootTables(LootModifier modifier) {
		DataPackLoot.add(modifier);
		MinecraftForge.EVENT_BUS.addListener((LootTableLoadEvent event) -> {
			DataPackLoot.hasPools(event.getTable());
			modifier.modify(event.getName(), event.getTable()::addPool);
		});
	}
}
