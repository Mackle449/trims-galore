package io.github.mackle449.trimsgalore.platform.neoforge;

import io.github.mackle449.trimsgalore.platform.ClientRenderHooks;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

public final class NeoForgeClientRenderHooks implements ClientRenderHooks {
	@Override
	public void registerReloadListener(ResourceLocation id, PreparableReloadListener listener) {
		// 1.21.1 reload listeners have no id here.
		NeoForgeBus.mod().addListener((RegisterClientReloadListenersEvent event) -> event.registerReloadListener(listener));
	}

	@Override
	public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerMenuScreen(
			Supplier<? extends MenuType<? extends M>> type, ScreenFactory<M, U> factory) {
		NeoForgeBus.mod().addListener((RegisterMenuScreensEvent event) ->
			event.<M, U>register(type.get(), (menu, inventory, title) -> factory.create(menu, inventory, title)));
	}

	@Override
	public <E extends BlockEntity> void registerBlockEntityRenderer(
			Supplier<BlockEntityType<E>> type, BlockEntityRendererProvider<? super E> provider) {
		NeoForgeBus.mod().addListener((EntityRenderersEvent.RegisterRenderers event) ->
			event.registerBlockEntityRenderer(type.get(), provider));
	}

	@Override
	public Supplier<BakedModel> registerExtraBlockModel(ResourceLocation modelId) {
		ModelResourceLocation key = ModelResourceLocation.standalone(modelId);
		NeoForgeBus.mod().addListener((ModelEvent.RegisterAdditional event) -> event.register(key));
		return () -> {
			ModelManager models = Minecraft.getInstance().getModelManager();
			BakedModel model = models.getModel(key);
			return model == models.getMissingModel() ? null : model;
		};
	}
}
