package io.github.mackle449.trimsgalore.knowledge;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Payload;
import net.minecraft.nbt.NbtOps;

/**
 * Server to client: the merged {@link KnowledgeLevels} (from the datapacks), sent on join and after each reload so the
 * journal screen shows the levels the server enforces instead of hardcoding them.
 */
public record KnowledgeLevelsPayload(KnowledgeLevels levels) implements Payload {
	public static final Type<KnowledgeLevelsPayload> TYPE = new Type<>(TrimsGalore.id("knowledge_levels"), KnowledgeLevelsPayload.class,
		buf -> new KnowledgeLevelsPayload(Payload.readCodec(buf, NbtOps.INSTANCE, KnowledgeLevels.CODEC)),
		(buf, p) -> Payload.writeCodec(buf, NbtOps.INSTANCE, KnowledgeLevels.CODEC, p.levels()));

	@Override
	public Type<KnowledgeLevelsPayload> type() {
		return TYPE;
	}
}
