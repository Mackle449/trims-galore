package io.github.mackle449.trimsgalore.journal;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Payload;
import io.github.mackle449.trimsgalore.trim.TrimDesign;

/** Client to server: rename saved dust {@code index}. The server cleans the name with {@code TrimDesign.cleanName}. */
public record RenameJournalEntryPayload(int index, String name) implements Payload {
	public static final Type<RenameJournalEntryPayload> TYPE = new Type<>(TrimsGalore.id("journal_rename"), RenameJournalEntryPayload.class,
		buf -> new RenameJournalEntryPayload(buf.readVarInt(), buf.readUtf(TrimDesign.MAX_NAME_LENGTH * 2)),
		(buf, p) -> {
			buf.writeVarInt(p.index());
			buf.writeUtf(p.name(), TrimDesign.MAX_NAME_LENGTH * 2);
		});

	@Override
	public Type<RenameJournalEntryPayload> type() {
		return TYPE;
	}
}
