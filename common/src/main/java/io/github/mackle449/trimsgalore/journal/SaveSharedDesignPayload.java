package io.github.mackle449.trimsgalore.journal;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the design list's "Paste code" button, with the design the client read from the clipboard. */
public record SaveSharedDesignPayload(TrimDesign design) implements CustomPacketPayload {
	public static final Type<SaveSharedDesignPayload> TYPE = new Type<>(TrimsGalore.id("journal_paste_design"));
	public static final StreamCodec<ByteBuf, SaveSharedDesignPayload> STREAM_CODEC =
		TrimDesign.STREAM_CODEC.map(SaveSharedDesignPayload::new, SaveSharedDesignPayload::design);

	@Override
	public Type<SaveSharedDesignPayload> type() {
		return TYPE;
	}
}
