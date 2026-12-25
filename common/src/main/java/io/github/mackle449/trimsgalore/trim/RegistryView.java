package io.github.mackle449.trimsgalore.trim;

import java.util.function.Supplier;
import net.minecraft.core.RegistryAccess;

/**
 * The registries stack data is read with ({@link StackData}): 1.20.1's item NBT comes with none. The server's on the
 * server thread, else the client level's. Loader and client code set the two views; nothing here holds a level.
 */
public final class RegistryView {
	private static final Supplier<RegistryAccess> NONE = () -> null;
	private static volatile Supplier<RegistryAccess> server = NONE;
	private static volatile Supplier<RegistryAccess> client = NONE;

	private RegistryView() {
	}

	/** C1c, as a server starts. {@code view} answers only on the server thread, null elsewhere. */
	public static void server(Supplier<RegistryAccess> view) {
		server = view;
	}

	/** C2, at client init. {@code view} answers null outside a world. */
	public static void client(Supplier<RegistryAccess> view) {
		client = view;
	}

	public static RegistryAccess current() {
		RegistryAccess registries = server.get();
		return registries != null ? registries : client.get();
	}

	/** C1c's server stop events: drops the server's view and every cached value. */
	public static void serverStopped() {
		server = NONE;
		StackData.Cache.clear();
	}

	/**
	 * The client left its world: drops every cached value only. In singleplayer the integrated server is still saving
	 * then, so it keeps its view.
	 */
	public static void clientLeft() {
		StackData.Cache.clear();
	}
}
