package io.github.mackle449.trimsgalore.journal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** A player's saved dusts, at most {@link #MAX_ENTRIES}. Immutable; the codecs enforce the cap and each entry's rules. */
public record JournalData(List<JournalEntry> entries) {
	public static final int MAX_ENTRIES = 32;
	public static final JournalData EMPTY = new JournalData(List.of());

	public JournalData {
		entries = List.copyOf(entries);
	}

	/**
	 * Strict when writing; lenient when reading: an entry that no longer validates (a style or palette that became
	 * invalid) is dropped and the rest are kept, with one log line per load. More than {@link #MAX_ENTRIES} keeps the first 32.
	 */
	public static final Codec<JournalData> CODEC = Codec.of(
		JournalEntry.CODEC.listOf().comap(JournalData::entries),
		Codec.PASSTHROUGH.listOf().map(JournalData::lenient));

	private static JournalData lenient(List<? extends Dynamic<?>> stored) {
		List<JournalEntry> kept = new ArrayList<>();
		int dropped = 0;
		for (Dynamic<?> dynamic : stored) {
			var parsed = JournalEntry.CODEC.parse(dynamic);
			if (parsed.result().isPresent() && kept.size() < MAX_ENTRIES) {
				kept.add(parsed.result().get());
			} else {
				dropped++;
			}
		}
		if (dropped > 0) {
			TrimsGalore.LOGGER.warn("Dropped {} invalid or surplus journal entries while loading a player's journal", dropped);
		}
		return new JournalData(kept);
	}

	public static final StreamCodec<ByteBuf, JournalData> STREAM_CODEC =
		JournalEntry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ENTRIES)).map(JournalData::new, JournalData::entries);

	public int size() {
		return entries.size();
	}

	public boolean isFull() {
		return entries.size() >= MAX_ENTRIES;
	}

	public boolean hasLook(JournalEntry entry) {
		return entries.stream().anyMatch(e -> e.sameLook(entry));
	}

	/** This plus {@code entry} at the end (the caller checks fullness). */
	public JournalData with(JournalEntry entry) {
		List<JournalEntry> next = new ArrayList<>(entries);
		next.add(entry);
		return new JournalData(next);
	}

	public JournalData without(int index) {
		List<JournalEntry> next = new ArrayList<>(entries);
		next.remove(index);
		return new JournalData(next);
	}

	public JournalData renamed(int index, String name) {
		List<JournalEntry> next = new ArrayList<>(entries);
		next.set(index, next.get(index).named(name));
		return new JournalData(next);
	}

	public boolean validIndex(int index) {
		return index >= 0 && index < entries.size();
	}
}
