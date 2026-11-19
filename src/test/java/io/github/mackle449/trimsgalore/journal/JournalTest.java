package io.github.mackle449.trimsgalore.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The journal's saved-dust entries: codecs (disk and wire), the caps and sizes they enforce, duplicates. */
class JournalTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static JournalEntry blend(String name, int goldWeight) {
		var weights = new java.util.HashMap<net.minecraft.resources.ResourceKey<net.minecraft.world.item.equipment.trim.TrimMaterial>, Integer>();
		weights.put(TrimMaterials.GOLD, goldWeight);
		if (goldWeight < DustComposition.TOTAL) {
			weights.put(TrimMaterials.IRON, DustComposition.TOTAL - goldWeight);
		}
		return new JournalEntry(name, new PaletteSource.Blend(DustComposition.create(weights).getOrThrow()), Optional.empty(), false,
			List.of(), Optional.empty());
	}

	private static JournalEntry colors(String name) {
		return new JournalEntry(name, new PaletteSource.Colors(TrimPalette.of(1, 2, 3, 4, 5, 6, 7, 8)), Optional.of(TrimsGalore.id("pulsing")), true,
			List.of(), Optional.empty());
	}

	private static JournalEntry mortar(String name) {
		return new JournalEntry(name, new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD)), Optional.of(TrimsGalore.id("slime")), false,
			List.of(Identifier.withDefaultNamespace("gold_ingot"), Identifier.withDefaultNamespace("gold_ingot")),
			Optional.of(Identifier.withDefaultNamespace("slime_ball")));
	}

	private static ByteBuf buf() {
		return Unpooled.buffer();
	}

	@Test
	void entriesRoundTripOnDiskAndWire() {
		JournalEntry uncolored = new JournalEntry("Plain", new PaletteSource.None(), Optional.of(TrimsGalore.id("magmatic")), false, List.of(), Optional.empty());
		for (JournalEntry entry : List.of(blend("Gold", DustComposition.TOTAL), blend("Mix", 280), colors("Tuned"), mortar("Mortar made"), uncolored)) {
			var json = JournalEntry.CODEC.encodeStart(JsonOps.INSTANCE, entry).getOrThrow();
			assertEquals(entry, JournalEntry.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
			ByteBuf buf = buf();
			JournalEntry.STREAM_CODEC.encode(buf, entry);
			assertEquals(entry, JournalEntry.STREAM_CODEC.decode(buf));
		}
	}

	@Test
	void entriesRejectBadNamesPalettesAndParts() {
		assertTrue(JournalEntry.check(blend("", 840)).isError(), "empty name");
		assertTrue(JournalEntry.check(blend("   ", 840)).isError(), "blank name");
		assertTrue(JournalEntry.check(blend(" padded", 840)).isError(), "unstripped name");
		assertTrue(JournalEntry.check(blend("sect§ion", 840)).isError(), "section sign");
		assertTrue(JournalEntry.check(blend("tab\there", 840)).isError(), "control character");
		assertTrue(JournalEntry.check(blend("x".repeat(33), 840)).isError(), "33 characters");
		assertFalse(JournalEntry.check(blend("x".repeat(32), 840)).isError(), "32 characters");
		JournalEntry ref = new JournalEntry("Ref", new PaletteSource.Ref(Identifier.withDefaultNamespace("trim/gold")), Optional.empty(), false, List.of(), Optional.empty());
		assertTrue(JournalEntry.check(ref).isError(), "palette reference");
		JournalEntry noStyle = new JournalEntry("None", new PaletteSource.None(), Optional.empty(), false, List.of(), Optional.empty());
		assertTrue(JournalEntry.check(noStyle).isError(), "uncolored without a style");
		List<Identifier> nine = new ArrayList<>();
		for (int i = 0; i < 9; i++) {
			nine.add(Identifier.withDefaultNamespace("gold_ingot"));
		}
		JournalEntry many = new JournalEntry("Many", new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD)), Optional.empty(), false, nine, Optional.empty());
		assertTrue(JournalEntry.check(many).isError(), "9 parts");
		assertThrows(IllegalArgumentException.class, () -> JournalEntry.STREAM_CODEC.encode(buf(), many));
		assertTrue(JournalEntry.CODEC.encodeStart(JsonOps.INSTANCE, many).isError() || JournalEntry.CODEC
			.parse(JsonOps.INSTANCE, JournalEntry.CODEC.encodeStart(JsonOps.INSTANCE, many).getOrThrow()).isError());
	}

	@Test
	void wireDecodeRejectsOversizedFields() {
		// A name longer than the wire cap, hand-written.
		ByteBuf long1 = buf();
		ByteBufCodecs.stringUtf8(256).encode(long1, "n".repeat(100));
		assertThrows(DecoderException.class, () -> JournalEntry.STREAM_CODEC.decode(long1));
		// A valid entry whose part list claims 9 entries.
		ByteBuf nineParts = buf();
		ByteBufCodecs.stringUtf8(32).encode(nineParts, "Ok");
		PaletteSource.STREAM_CODEC.encode(nineParts, new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD)));
		nineParts.writeBoolean(false); // no style
		nineParts.writeBoolean(false); // glow
		ByteBufCodecs.VAR_INT.encode(nineParts, 9);
		assertThrows(DecoderException.class, () -> JournalEntry.STREAM_CODEC.decode(nineParts));
	}

	@Test
	void journalHoldsAtMost32() {
		List<JournalEntry> entries = new ArrayList<>();
		for (int i = 1; i <= JournalData.MAX_ENTRIES; i++) {
			entries.add(blend("Dust " + i, i));
		}
		JournalData full = new JournalData(entries);
		assertTrue(full.isFull());
		var json = JournalData.CODEC.encodeStart(JsonOps.INSTANCE, full).getOrThrow();
		assertEquals(full, JournalData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
		ByteBuf buf = buf();
		JournalData.STREAM_CODEC.encode(buf, full);
		assertEquals(full, JournalData.STREAM_CODEC.decode(buf));

		entries.add(blend("Dust 33", 33));
		JournalData over = new JournalData(entries);
		assertEquals(full, JournalData.CODEC.parse(JsonOps.INSTANCE, JournalEntry.CODEC.listOf().encodeStart(JsonOps.INSTANCE, entries).getOrThrow())
			.getOrThrow(), "33 on disk keeps the first 32");
		assertThrows(RuntimeException.class, () -> JournalData.STREAM_CODEC.encode(buf(), over));
		ByteBuf forged = buf();
		ByteBufCodecs.VAR_INT.encode(forged, 33);
		assertThrows(DecoderException.class, () -> JournalData.STREAM_CODEC.decode(forged));
	}

	@Test
	void aBadStoredEntryIsDroppedAndTheRestLoad() {
		JournalEntry a = blend("A", 1);
		JournalEntry c = colors("C");
		var list = new com.google.gson.JsonArray();
		list.add(JournalEntry.CODEC.encodeStart(JsonOps.INSTANCE, a).getOrThrow());
		var bad = JournalEntry.CODEC.encodeStart(JsonOps.INSTANCE, blend("B", 2)).getOrThrow().getAsJsonObject();
		bad.addProperty("name", "   "); // fails validation
		list.add(bad);
		list.add(new com.google.gson.JsonPrimitive(5)); // not even an entry
		list.add(JournalEntry.CODEC.encodeStart(JsonOps.INSTANCE, c).getOrThrow());
		assertEquals(List.of(a, c), JournalData.CODEC.parse(JsonOps.INSTANCE, list).getOrThrow().entries());
	}

	@Test
	void duplicatesIgnoreNameAndHintsButNotStyleOrGlow() {
		JournalEntry gold = blend("A", DustComposition.TOTAL);
		JournalData data = JournalData.EMPTY.with(gold);
		assertTrue(data.hasLook(blend("Other name", DustComposition.TOTAL)));
		assertFalse(data.hasLook(blend("Mix", 280)));
		assertFalse(data.hasLook(mortar("Styled")), "a style makes it a different look");
		JournalEntry glowing = new JournalEntry("G", gold.palette(), Optional.empty(), true, List.of(), Optional.empty());
		assertFalse(data.hasLook(glowing), "glow makes it a different look");
		assertTrue(JournalData.EMPTY.with(mortar("m")).hasLook(new JournalEntry("x", mortar("m").palette(), mortar("m").style(), false,
			List.of(), Optional.empty())), "recipe hints do not matter");
	}

	@Test
	void editsKeepOrderAndIndexes() {
		JournalData data = JournalData.EMPTY.with(blend("A", 1)).with(blend("B", 2)).with(blend("C", 3));
		assertEquals(List.of("A", "C"), data.without(1).entries().stream().map(JournalEntry::name).toList());
		assertEquals(List.of("A", "Z", "C"), data.renamed(1, "Z").entries().stream().map(JournalEntry::name).toList());
		assertTrue(data.validIndex(2));
		assertFalse(data.validIndex(3));
		assertFalse(data.validIndex(-1));
	}
}
