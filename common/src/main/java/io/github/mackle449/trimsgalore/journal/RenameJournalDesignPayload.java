package io.github.mackle449.trimsgalore.journal;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Payload;
import io.github.mackle449.trimsgalore.trim.TrimDesign;

/** Client to server: rename saved design {@code index}. The server cleans the name with {@code TrimDesign.cleanName}. */
public record RenameJournalDesignPayload(int index, String name) implements Payload {
	public static final Type<RenameJournalDesignPayload> TYPE = new Type<>(TrimsGalore.id("journal_design_rename"), RenameJournalDesignPayload.class,
		buf -> new RenameJournalDesignPayload(buf.readVarInt(), buf.readUtf(TrimDesign.MAX_NAME_LENGTH * 2)),
		(buf, p) -> {
			buf.writeVarInt(p.index());
			buf.writeUtf(p.name(), TrimDesign.MAX_NAME_LENGTH * 2);
		});

	@Override
	public Type<RenameJournalDesignPayload> type() {
		return TYPE;
	}
}
