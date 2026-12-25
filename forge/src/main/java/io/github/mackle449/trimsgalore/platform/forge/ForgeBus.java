package io.github.mackle449.trimsgalore.platform.forge;

import net.minecraftforge.eventbus.api.IEventBus;

/** The mod event bus, set only while the {@code @Mod} constructor runs: every mod-bus event fires after it. */
public final class ForgeBus {
	public static IEventBus MOD;

	private ForgeBus() {
	}

	/** The mod bus; throws when a hook is called after construction, since its event may already have fired. */
	static IEventBus mod() {
		if (MOD == null) {
			throw new IllegalStateException("Trims Galore hook called outside the @Mod constructor; its mod-bus event may already have fired");
		}
		return MOD;
	}
}
