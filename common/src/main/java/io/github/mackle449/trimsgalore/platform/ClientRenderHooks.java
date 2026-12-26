package io.github.mackle449.trimsgalore.platform;

import java.util.function.Supplier;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Client registrations: reload listeners, screens and renderers. Call during client init. */
public interface ClientRenderHooks {
	/** Builds a menu's screen (vanilla's own constructor type is private). */
	@FunctionalInterface
	interface ScreenFactory<M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> {
		U create(M menu, Inventory inventory, Component title);
	}

	/** Registers a listener that reloads with the client resources. */
	void registerReloadListener(ResourceLocation id, PreparableReloadListener listener);

	/** Binds a menu type to its screen. Pass the {@code Registered}; implementations call {@code get()} when allowed. */
	<M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerMenuScreen(
			Supplier<? extends MenuType<? extends M>> type, ScreenFactory<M, U> factory);

	/** Binds a block entity type to its renderer. Pass the {@code Registered}; implementations call {@code get()} when allowed. */
	<E extends BlockEntity> void registerBlockEntityRenderer(
			Supplier<BlockEntityType<E>> type, BlockEntityRendererProvider<? super E> provider);

	/**
	 * Registers a standalone block model baked with the others. The supplier returns it, or null if it did not
	 * resolve.
	 */
	Supplier<BakedModel> registerExtraBlockModel(ResourceLocation modelId);
}
