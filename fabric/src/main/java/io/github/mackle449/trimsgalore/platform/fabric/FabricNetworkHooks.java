package io.github.mackle449.trimsgalore.platform.fabric;

import io.github.mackle449.trimsgalore.platform.NetworkHooks;
import io.github.mackle449.trimsgalore.platform.Payload;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** Raw buffers: payloads that name a registry entry can only be read on the server thread. */
public final class FabricNetworkHooks implements NetworkHooks {
	public FabricNetworkHooks() {
	}

	@Override
	public <T extends Payload> void registerServerbound(Payload.Type<T> type, BiConsumer<T, ServerPlayer> handler) {
		ServerPlayNetworking.registerGlobalReceiver(type.id(), (server, player, listener, buf, sender) -> {
			FriendlyByteBuf copy = new FriendlyByteBuf(buf.copy()); // the network thread's buffer is released on return
			server.execute(() -> Payload.receive(type, copy, listener.player, handler));
		});
	}

	/** Nothing to register: a channel is only its id until a client listens on it. */
	@Override
	public <T extends Payload> void registerClientbound(Payload.Type<T> type) {
	}

	@Override
	@SuppressWarnings("unchecked")
	public void send(ServerPlayer player, Payload payload) {
		FriendlyByteBuf buf = PacketByteBufs.create();
		((Payload.Type<Payload>) payload.type()).write().accept(buf, payload);
		ServerPlayNetworking.send(player, payload.type().id(), buf);
	}
}
