package io.github.mackle449.trimsgalore.platform.fabric;

import io.github.mackle449.trimsgalore.platform.ClientRenderHooks;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class FabricClientRenderHooks implements ClientRenderHooks {
	@Override
	public void registerReloadListener(ResourceLocation id, PreparableReloadListener listener) {
		// Fabric wants the id on the listener itself.
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new IdentifiableResourceReloadListener() {
			@Override
			public ResourceLocation getFabricId() {
				return id;
			}

			@Override
			public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager manager, ProfilerFiller prepare,
					ProfilerFiller apply, Executor background, Executor game) {
				return listener.reload(barrier, manager, prepare, apply, background, game);
			}
		});
	}

	@Override
	public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerMenuScreen(
			Supplier<? extends MenuType<? extends M>> type, ScreenFactory<M, U> factory) {
		MenuScreens.<M, U>register(type.get(), (menu, inventory, title) -> factory.create(menu, inventory, title));
	}

	@Override
	public <E extends BlockEntity> void registerBlockEntityRenderer(
			Supplier<BlockEntityType<E>> type, BlockEntityRendererProvider<? super E> provider) {
		BlockEntityRenderers.register(type.get(), provider);
	}

	@Override
	public Supplier<BakedModel> registerExtraBlockModel(ResourceLocation modelId) {
		ModelLoadingPlugin.register(context -> context.addModels(modelId));
		return () -> {
			ModelManager models = Minecraft.getInstance().getModelManager();
			BakedModel model = models.getModel(modelId);
			return model == models.getMissingModel() ? null : model;
		};
	}
}
