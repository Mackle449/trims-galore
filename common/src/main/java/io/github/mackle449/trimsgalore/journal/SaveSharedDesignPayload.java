package io.github.mackle449.trimsgalore.journal;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Payload;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import net.minecraft.nbt.NbtOps;

/** Client to server: the design list's "Paste code" button, with the design the client read from the clipboard. */
public record SaveSharedDesignPayload(TrimDesign design) implements Payload {
	public static final Type<SaveSharedDesignPayload> TYPE = new Type<>(TrimsGalore.id("journal_paste_design"), SaveSharedDesignPayload.class,
		buf -> new SaveSharedDesignPayload(Payload.readCodec(buf, NbtOps.INSTANCE, TrimDesign.CODEC)),
		(buf, p) -> Payload.writeCodec(buf, NbtOps.INSTANCE, TrimDesign.CODEC, p.design()));

	@Override
	public Type<SaveSharedDesignPayload> type() {
		return TYPE;
	}
}
