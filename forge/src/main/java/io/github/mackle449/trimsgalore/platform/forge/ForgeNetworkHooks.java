package io.github.mackle449.trimsgalore.platform.forge;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.NetworkHooks;
import io.github.mackle449.trimsgalore.platform.Payload;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * One channel, a message id per payload type in registration order (the same on both sides). Both sides must have
 * exactly this version: a client without the mod is refused.
 */
public final class ForgeNetworkHooks implements NetworkHooks {
	private static final String VERSION = "1";
	private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(TrimsGalore.id("main"), () -> VERSION,
		VERSION::equals, VERSION::equals);
	/** Client receivers by payload type; no client classes here, so a dedicated server can load this. */
	static final Map<Payload.Type<?>, Consumer<FriendlyByteBuf>> CLIENT_HANDLERS = new ConcurrentHashMap<>();
	private int nextId;

	public ForgeNetworkHooks() {
	}

	@Override
	public <T extends Payload> void registerServerbound(Payload.Type<T> type, BiConsumer<T, ServerPlayer> handler) {
		message(type, NetworkDirection.PLAY_TO_SERVER, (data, context) -> Payload.receive(type, data, context.getSender(), handler));
	}

	/** The receiver is looked up as each one arrives: the client side puts them in {@link #CLIENT_HANDLERS} (C2). */
	@Override
	public <T extends Payload> void registerClientbound(Payload.Type<T> type) {
		message(type, NetworkDirection.PLAY_TO_CLIENT, (data, context) -> {
			Consumer<FriendlyByteBuf> handler = CLIENT_HANDLERS.get(type);
			if (handler != null) {
				handler.accept(data); // releases it
			} else {
				data.release();
			}
		});
	}

	@Override
	public void send(ServerPlayer player, Payload payload) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload);
	}

	static void sendToServer(Payload payload) {
		CHANNEL.sendToServer(payload);
	}

	/**
	 * A payload can only be read on the main thread, so the channel's "decoder" just copies the bytes and {@code work}
	 * gets them there. The channel finds an outgoing message's id by its class and never casts what the decoder returns,
	 * hence {@code Object}.
	 */
	@SuppressWarnings("unchecked")
	private <T extends Payload> void message(Payload.Type<T> type, NetworkDirection direction,
			BiConsumer<FriendlyByteBuf, NetworkEvent.Context> work) {
		BiConsumer<Object, FriendlyByteBuf> encoder = (payload, buf) -> type.write().accept(buf, (T) payload);
		Function<FriendlyByteBuf, Object> copy = buf -> new FriendlyByteBuf(buf.copy());
		BiConsumer<Object, Supplier<NetworkEvent.Context>> consumer = (data, supplier) -> {
			NetworkEvent.Context context = supplier.get();
			context.enqueueWork(() -> work.accept((FriendlyByteBuf) data, context));
			context.setPacketHandled(true);
		};
		CHANNEL.registerMessage(nextId++, (Class<Object>) (Class<?>) type.payloadClass(), encoder, copy, consumer, Optional.of(direction));
	}
}
