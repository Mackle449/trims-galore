package io.github.mackle449.trimsgalore.journal;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Payload;

/** Client to server: delete saved dust {@code index}. */
public record DeleteJournalEntryPayload(int index) implements Payload {
	public static final Type<DeleteJournalEntryPayload> TYPE = new Type<>(TrimsGalore.id("journal_delete"), DeleteJournalEntryPayload.class,
		buf -> new DeleteJournalEntryPayload(buf.readVarInt()),
		(buf, p) -> buf.writeVarInt(p.index()));

	@Override
	public Type<DeleteJournalEntryPayload> type() {
		return TYPE;
	}
}
