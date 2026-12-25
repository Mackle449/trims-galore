package io.github.mackle449.trimsgalore.journal;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Payload;

/** Client to server: delete saved design {@code index}. */
public record DeleteJournalDesignPayload(int index) implements Payload {
	public static final Type<DeleteJournalDesignPayload> TYPE = new Type<>(TrimsGalore.id("journal_design_delete"), DeleteJournalDesignPayload.class,
		buf -> new DeleteJournalDesignPayload(buf.readVarInt()),
		(buf, p) -> buf.writeVarInt(p.index()));

	@Override
	public Type<DeleteJournalDesignPayload> type() {
		return TYPE;
	}
}
