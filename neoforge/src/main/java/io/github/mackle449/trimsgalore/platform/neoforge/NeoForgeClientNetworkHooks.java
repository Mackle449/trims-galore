package io.github.mackle449.trimsgalore.platform.neoforge;

import io.github.mackle449.trimsgalore.platform.ClientNetworkHooks;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;

/** Handlers for the clientbound types {@link NeoForgeNetworkHooks#registerClientbound} declared without one. */
public final class NeoForgeClientNetworkHooks implements ClientNetworkHooks {
	@Override
	public <T extends CustomPacketPayload> void registerReceiver(CustomPacketPayload.Type<T> type, Consumer<T> handler) {
		NeoForgeNetworkHooks.CLIENT_HANDLERS.put(type, handler);
	}

	@Override
	public void sendToServer(CustomPacketPayload payload) {
		PacketDistributor.sendToServer(payload);
	}

	@Override
	public boolean serverTakes(CustomPacketPayload.Type<?> type) {
		return Minecraft.getInstance().getConnection().hasChannel(type);
	}
}
