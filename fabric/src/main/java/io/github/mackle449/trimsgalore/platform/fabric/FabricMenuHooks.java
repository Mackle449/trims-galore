package io.github.mackle449.trimsgalore.platform.fabric;

import io.github.mackle449.trimsgalore.platform.MenuHooks;
import java.util.function.BiFunction;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

// Extended only because Fabric opens modded menu types that way; no opening data.
public final class FabricMenuHooks implements MenuHooks {
	private static final StreamCodec<RegistryFriendlyByteBuf, Unit> NO_DATA = StreamCodec.unit(Unit.INSTANCE);

	public FabricMenuHooks() {
	}

	@Override
	public <M extends AbstractContainerMenu> MenuType<M> menuType(BiFunction<Integer, Inventory, M> factory) {
		return new ExtendedScreenHandlerType<M, Unit>((id, inventory, data) -> factory.apply(id, inventory), NO_DATA);
	}

	@Override
	public void open(ServerPlayer player, MenuProvider provider) {
		player.openMenu(new UnitMenuProvider(provider));
	}

	private record UnitMenuProvider(MenuProvider delegate) implements ExtendedScreenHandlerFactory<Unit> {
		@Override
		public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
			return delegate.createMenu(containerId, inventory, player);
		}

		@Override
		public Component getDisplayName() {
			return delegate.getDisplayName();
		}

		@Override
		public Unit getScreenOpeningData(ServerPlayer player) {
			return Unit.INSTANCE;
		}
	}
}
