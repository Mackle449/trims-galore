package io.github.mackle449.trimsgalore.journal;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Payload;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import net.minecraft.nbt.NbtOps;

/** Client to server: the journal's "Paste code" button, with the dust the client read from the clipboard. */
public record SaveSharedDustPayload(JournalEntry entry) implements Payload {
	public static final Type<SaveSharedDustPayload> TYPE = new Type<>(TrimsGalore.id("journal_paste"), SaveSharedDustPayload.class,
		buf -> new SaveSharedDustPayload(checked(Payload.readCodec(buf, NbtOps.INSTANCE, JournalEntry.CODEC))),
		(buf, p) -> Payload.writeCodec(buf, NbtOps.INSTANCE, JournalEntry.CODEC, p.entry()));

	/** The codec checks the entry itself; its params also have wire limits. */
	private static JournalEntry checked(JournalEntry entry) {
		entry.params().ifPresent(StyleParams::checkWire);
		return entry;
	}

	@Override
	public Type<SaveSharedDustPayload> type() {
		return TYPE;
	}
}
