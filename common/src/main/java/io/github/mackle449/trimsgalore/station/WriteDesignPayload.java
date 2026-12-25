package io.github.mackle449.trimsgalore.station;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Payload;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import net.minecraft.nbt.NbtOps;

/**
 * Client to server: the Write button. Carries the editor's whole design in {@link TrimDesign#CODEC} (which
 * validates on both encode and decode); {@link DesignWriter} decides whether it is accepted.
 */
public record WriteDesignPayload(TrimDesign design) implements Payload {
	public static final Type<WriteDesignPayload> TYPE = new Type<>(TrimsGalore.id("write_design"), WriteDesignPayload.class,
		buf -> new WriteDesignPayload(Payload.readCodec(buf, NbtOps.INSTANCE, TrimDesign.CODEC)),
		(buf, p) -> Payload.writeCodec(buf, NbtOps.INSTANCE, TrimDesign.CODEC, p.design()));

	@Override
	public Type<WriteDesignPayload> type() {
		return TYPE;
	}
}
