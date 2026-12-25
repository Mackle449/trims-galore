package io.github.mackle449.trimsgalore.journal;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Payload;

/** Client to server: the journal's "Save held dust" button. Carries nothing; the server reads the player's offhand. */
public record SaveHeldDustPayload() implements Payload {
	public static final Type<SaveHeldDustPayload> TYPE = new Type<>(TrimsGalore.id("journal_save"), SaveHeldDustPayload.class,
		buf -> new SaveHeldDustPayload(),
		(buf, p) -> {
		});

	@Override
	public Type<SaveHeldDustPayload> type() {
		return TYPE;
	}
}
