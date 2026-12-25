package io.github.mackle449.trimsgalore.config;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Payload;

/**
 * Server to client, on join: the server's config flags, so the journal shows the item the recipes use and client-side
 * knowledge checks agree with the server.
 */
public record ConfigSyncPayload(boolean useObsidian, boolean requireKnowledge, boolean allowGlow,
	boolean grindstoneStripsTrims, boolean allowDrawnTrims) implements Payload {
	public static final Type<ConfigSyncPayload> TYPE = new Type<>(TrimsGalore.id("config_sync"), ConfigSyncPayload.class,
		buf -> new ConfigSyncPayload(buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean()),
		(buf, p) -> {
			buf.writeBoolean(p.useObsidian());
			buf.writeBoolean(p.requireKnowledge());
			buf.writeBoolean(p.allowGlow());
			buf.writeBoolean(p.grindstoneStripsTrims());
			buf.writeBoolean(p.allowDrawnTrims());
		});

	@Override
	public Type<ConfigSyncPayload> type() {
		return TYPE;
	}
}
