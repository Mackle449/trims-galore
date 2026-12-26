package io.github.mackle449.trimsgalore.platform.fabric;

import com.mojang.brigadier.CommandDispatcher;
import io.github.mackle449.trimsgalore.platform.DataHooks;
import io.github.mackle449.trimsgalore.platform.LootModifier;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableSource;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;

public final class FabricDataHooks implements DataHooks {
	public FabricDataHooks() {
	}

	@Override
	public void registerServerReloadListener(ResourceLocation id, PreparableReloadListener listener) {
		ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new Identified(id, listener));
	}

	@Override
	public void registerCommands(BiConsumer<CommandDispatcher<CommandSourceStack>, CommandBuildContext> registrar) {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> registrar.accept(dispatcher, context));
	}

	@Override
	public void modifyLootTables(LootModifier modifier) {
		LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
			// A table is skipped only when another mod replaced it (REPLACED); vanilla's feature packs count
			// (the experimental trade_rebalance pack ships its own pillager_outpost and ancient_city, which Fabric
			// reports as DATA_PACK), so a builtin-only check would silently skip them.
			if (source == LootTableSource.REPLACED) {
				return;
			}
			modifier.modify(key, builder::pool, registries);
		});
	}

	/** 1.21.1 Fabric wants an id on the listener itself. */
	private record Identified(ResourceLocation getFabricId, PreparableReloadListener listener) implements IdentifiableResourceReloadListener {
		@Override
		public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager resources, ProfilerFiller prepareProfiler,
				ProfilerFiller applyProfiler, Executor prepare, Executor apply) {
			return listener.reload(barrier, resources, prepareProfiler, applyProfiler, prepare, apply);
		}

		@Override
		public String getName() {
			return listener.getName();
		}
	}
}
