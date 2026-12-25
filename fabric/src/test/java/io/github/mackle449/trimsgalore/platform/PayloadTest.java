package io.github.mackle449.trimsgalore.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.mackle449.trimsgalore.config.ConfigSyncPayload;
import io.github.mackle449.trimsgalore.journal.DeleteJournalDesignPayload;
import io.github.mackle449.trimsgalore.journal.DeleteJournalEntryPayload;
import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.journal.RenameJournalDesignPayload;
import io.github.mackle449.trimsgalore.journal.RenameJournalEntryPayload;
import io.github.mackle449.trimsgalore.journal.SaveHeldDustPayload;
import io.github.mackle449.trimsgalore.journal.SaveSharedDustPayload;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Each payload survives its own wire form, and refuses on read what 1.21.1's stream codec refused. */
class PayloadTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static FriendlyByteBuf buffer() {
		return new FriendlyByteBuf(Unpooled.buffer());
	}

	private static <T extends Payload> T roundTrip(Payload.Type<T> type, T payload) {
		FriendlyByteBuf buf = buffer();
		type.write().accept(buf, payload);
		T read = type.read().apply(buf);
		assertEquals(0, buf.readableBytes(), type.id().toString());
		return read;
	}

	private static <T extends Payload> void same(Payload.Type<T> type, T payload) {
		assertEquals(payload, roundTrip(type, payload));
	}

	private static void refused(Payload.Type<?> type, FriendlyByteBuf buf) {
		assertThrows(RuntimeException.class, () -> type.read().apply(buf));
	}

	private static JournalEntry entry(Optional<StyleParams> params) {
		return new JournalEntry("Sun", new PaletteSource.Colors(TrimPalette.of(1, 2, 3, 4, 5, 6, 7, 8)),
			Optional.of(new ResourceLocation("trimsgalore", "pulsing")), true, List.of(new ResourceLocation("gold_ingot")),
			Optional.empty(), params);
	}

	private static StyleParams numbers(int count) {
		return new StyleParams(IntStream.range(0, count).boxed()
			.collect(Collectors.toMap(i -> "p" + i, i -> new StyleParams.Value.Num(i))));
	}

	@Test
	void plainPayloads() {
		same(ConfigSyncPayload.TYPE, new ConfigSyncPayload(true, false, true, false, true));
		same(DeleteJournalEntryPayload.TYPE, new DeleteJournalEntryPayload(3));
		same(DeleteJournalDesignPayload.TYPE, new DeleteJournalDesignPayload(31));
		same(RenameJournalEntryPayload.TYPE, new RenameJournalEntryPayload(2, "x".repeat(64)));
		same(RenameJournalDesignPayload.TYPE, new RenameJournalDesignPayload(0, "Moon"));
		same(SaveHeldDustPayload.TYPE, new SaveHeldDustPayload());
		for (Payload.Type<?> type : List.of(RenameJournalEntryPayload.TYPE, RenameJournalDesignPayload.TYPE)) {
			FriendlyByteBuf longName = buffer();
			longName.writeVarInt(0);
			longName.writeUtf("x".repeat(65));
			refused(type, longName);
		}
	}

	@Test
	void sharedDust() {
		same(SaveSharedDustPayload.TYPE, new SaveSharedDustPayload(entry(Optional.empty())));
		same(SaveSharedDustPayload.TYPE, new SaveSharedDustPayload(entry(Optional.of(numbers(64)))));
		assertThrows(RuntimeException.class,
			() -> roundTrip(SaveSharedDustPayload.TYPE, new SaveSharedDustPayload(entry(Optional.of(numbers(65))))));
		assertThrows(RuntimeException.class, () -> roundTrip(SaveSharedDustPayload.TYPE, new SaveSharedDustPayload(
			entry(Optional.of(new StyleParams(Map.of("x".repeat(65), new StyleParams.Value.Num(1))))))));
		FriendlyByteBuf huge = buffer();
		CompoundTag tag = new CompoundTag();
		tag.putByteArray("v", new byte[3_000_000]);
		huge.writeNbt(tag);
		refused(SaveSharedDustPayload.TYPE, huge);
	}
}
