package io.github.mackle449.trimsgalore.platform;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;

/** 1.21.1 takes a game rule's change callback only at registration; handlers added later are kept here, by rule name. */
public final class GameRuleListeners {
	private static final Map<String, List<Consumer<MinecraftServer>>> LISTENERS = new HashMap<>();

	private GameRuleListeners() {
	}

	public static void add(String rule, Consumer<MinecraftServer> listener) {
		LISTENERS.computeIfAbsent(rule, name -> new ArrayList<>()).add(listener);
	}

	public static void fire(String rule, MinecraftServer server) {
		// Null on the client side, where the callback also exists.
		if (server != null) {
			LISTENERS.getOrDefault(rule, List.of()).forEach(listener -> listener.accept(server));
		}
	}
}
