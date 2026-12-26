package io.github.mackle449.trimsgalore.journal;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the journal's "Paste code" button, with the dust the client read from the clipboard. */
public record SaveSharedDustPayload(JournalEntry entry) implements CustomPacketPayload {
	public static final Type<SaveSharedDustPayload> TYPE = new Type<>(TrimsGalore.id("journal_paste"));
	public static final StreamCodec<ByteBuf, SaveSharedDustPayload> STREAM_CODEC =
		JournalEntry.STREAM_CODEC.map(SaveSharedDustPayload::new, SaveSharedDustPayload::entry);

	@Override
	public Type<SaveSharedDustPayload> type() {
		return TYPE;
	}
}
