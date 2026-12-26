package io.github.mackle449.trimsgalore.platform.fabric;

import io.github.mackle449.trimsgalore.platform.ClientRenderHooks;
import java.util.function.Supplier;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.SimpleUnbakedExtraModel;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.SpecialGuiElementRegistry;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class FabricClientRenderHooks implements ClientRenderHooks {
	@Override
	public void registerReloadListener(Identifier id, PreparableReloadListener listener) {
		ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloader(id, listener);
	}

	@Override
	public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerMenuScreen(
			Supplier<? extends MenuType<? extends M>> type, ScreenFactory<M, U> factory) {
		MenuScreens.<M, U>register(type.get(), (menu, inventory, title) -> factory.create(menu, inventory, title));
	}

	@Override
	public <E extends BlockEntity, S extends BlockEntityRenderState> void registerBlockEntityRenderer(
			Supplier<BlockEntityType<E>> type, BlockEntityRendererProvider<? super E, ? super S> provider) {
		BlockEntityRendererRegistry.register(type.get(), provider);
	}

	@Override
	public <S extends PictureInPictureRenderState> void registerPictureInPictureRenderer(Class<S> stateClass,
			Function<MultiBufferSource.BufferSource, PictureInPictureRenderer<S>> factory) {
		SpecialGuiElementRegistry.register(context -> factory.apply(context.vertexConsumers()));
	}

	@Override
	public Supplier<BlockStateModel> registerExtraBlockModel(Identifier modelId, String debugName) {
		ExtraModelKey<BlockStateModel> key = ExtraModelKey.create(() -> debugName);
		ModelLoadingPlugin.register(ctx -> ctx.addModel(key, SimpleUnbakedExtraModel.blockStateModel(modelId)));
		return () -> Minecraft.getInstance().getModelManager().getModel(key);
	}
}
