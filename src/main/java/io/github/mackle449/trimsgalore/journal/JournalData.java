package io.github.mackle449.trimsgalore.journal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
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

	public static final Codec<JournalData> CODEC = JournalEntry.CODEC.listOf().comapFlatMap(
		list -> list.size() > MAX_ENTRIES
			? DataResult.<JournalData>error(() -> "A journal holds at most " + MAX_ENTRIES + " dusts, got " + list.size())
			: DataResult.success(new JournalData(list)),
		JournalData::entries);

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
