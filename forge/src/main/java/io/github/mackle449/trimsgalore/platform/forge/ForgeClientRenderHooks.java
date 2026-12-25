package io.github.mackle449.trimsgalore.platform.forge;

import io.github.mackle449.trimsgalore.platform.ClientRenderHooks;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public final class ForgeClientRenderHooks implements ClientRenderHooks {
	@Override
	public void registerReloadListener(ResourceLocation id, PreparableReloadListener listener) {
		// Forge reload listeners have no id here.
		ForgeBus.mod().addListener((RegisterClientReloadListenersEvent event) -> event.registerReloadListener(listener));
	}

	@Override
	public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerMenuScreen(
			Supplier<? extends MenuType<? extends M>> type, ScreenFactory<M, U> factory) {
		// Vanilla's map is not thread-safe, and client setup runs off the client thread.
		ForgeBus.mod().addListener((FMLClientSetupEvent event) -> event.enqueueWork(() ->
			MenuScreens.<M, U>register(type.get(), (menu, inventory, title) -> factory.create(menu, inventory, title))));
	}

	@Override
	public <E extends BlockEntity> void registerBlockEntityRenderer(
			Supplier<BlockEntityType<E>> type, BlockEntityRendererProvider<? super E> provider) {
		ForgeBus.mod().addListener((EntityRenderersEvent.RegisterRenderers event) ->
			event.registerBlockEntityRenderer(type.get(), provider));
	}

	@Override
	public Supplier<BakedModel> registerExtraBlockModel(ResourceLocation modelId) {
		ForgeBus.mod().addListener((ModelEvent.RegisterAdditional event) -> event.register(modelId));
		return () -> {
			ModelManager models = Minecraft.getInstance().getModelManager();
			BakedModel model = models.getModel(modelId);
			return model == models.getMissingModel() ? null : model;
		};
	}
}
