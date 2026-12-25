package io.github.mackle449.trimsgalore.grindstone;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Payload;
import net.minecraft.nbt.NbtOps;

/** Server to client: the current {@link ShardRules} (sent on join and after each reload) so the grindstone hint matches the server's math. */
public record ShardRulesPayload(ShardRules rules) implements Payload {
	public static final Type<ShardRulesPayload> TYPE = new Type<>(TrimsGalore.id("shard_rules"), ShardRulesPayload.class,
		buf -> new ShardRulesPayload(Payload.readCodec(buf, NbtOps.INSTANCE, ShardRules.CODEC)),
		(buf, p) -> Payload.writeCodec(buf, NbtOps.INSTANCE, ShardRules.CODEC, p.rules()));

	@Override
	public Type<ShardRulesPayload> type() {
		return TYPE;
	}
}
