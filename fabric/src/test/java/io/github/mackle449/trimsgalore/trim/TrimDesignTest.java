package io.github.mackle449.trimsgalore.trim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.trim.PieceRegions.Region;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EquipmentSlot;
import org.junit.jupiter.api.Test;

class TrimDesignTest {
	/** A drawn cell on the helmet's head front face (8,8) and a pinned shade 3 on the leggings' body front (20,20). */
	private static TrimDesign sample() {
		Cells l1 = Cells.empty().with(10, 10, Cells.DRAWN).with(11, 10, Cells.pinned(5));
		Cells l2 = Cells.empty().with(22, 24, Cells.pinned(3));
		return new TrimDesign(Optional.of("Sample"), l1, l2);
	}

	@Test
	void cleanNameTrimsStripsAndCuts() {
		assertEquals(Optional.of("Sunburst"), TrimDesign.cleanName("  Sunburst \n"));
		assertEquals(Optional.empty(), TrimDesign.cleanName("   "));
		assertEquals(Optional.empty(), TrimDesign.cleanName(""));
		assertEquals(Optional.empty(), TrimDesign.cleanName(null));
		assertEquals(Optional.of("cRed Moon"), TrimDesign.cleanName("\u00a7cRed\u0007 Moon"));
		assertEquals(Optional.empty(), TrimDesign.cleanName("\u00a7\u00a7 \t"));
		assertEquals(TrimDesign.MAX_NAME_LENGTH, TrimDesign.cleanName("x".repeat(40)).orElseThrow().length());
	}

	@Test
	void cellsPackAndUnpack() {
		Cells cells = Cells.empty().with(0, 0, 9).with(1, 0, 7).with(63, 31, 5).with(62, 31, 2);
		assertEquals(9, cells.get(0, 0));
		assertEquals(7, cells.get(1, 0));
		assertEquals(5, cells.get(63, 31));
		assertEquals(2, cells.get(62, 31));
		assertEquals(0, cells.get(30, 12));
		assertEquals(cells, Cells.ofPacked(cells.toPacked()));
		assertTrue(Cells.empty().isEmpty());
		assertFalse(cells.isEmpty());
	}

	@Test
	void jsonRoundTrip() {
		TrimDesign design = sample();
		JsonElement json = TrimDesign.CODEC.encodeStart(JsonOps.INSTANCE, design).getOrThrow();
		assertEquals(design, TrimDesign.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
	}

	@Test
	void nbtRoundTripWithoutName() {
		TrimDesign design = TrimDesign.of(sample().layer1(), sample().layer2());
		Tag tag = TrimDesign.CODEC.encodeStart(NbtOps.INSTANCE, design).getOrThrow();
		assertEquals(design, TrimDesign.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
	}

	@Test
	void streamRoundTrip() {
		TrimDesign design = sample();
		ByteBuf buf = Unpooled.buffer();
		TrimDesign.STREAM_CODEC.encode(buf, design);
		assertEquals(design, TrimDesign.STREAM_CODEC.decode(buf));
		assertEquals(0, buf.readableBytes());
	}

	@Test
	void patternSourceDesignRoundTrips() {
		PatternSource source = new PatternSource.Design(sample());
		JsonElement json = PatternSource.CODEC.encodeStart(JsonOps.INSTANCE, source).getOrThrow();
		assertEquals(source, PatternSource.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
		assertEquals(PatternSource.DESIGN_ID, source.wireId());
		assertEquals(PatternSource.VANILLA_ID, 0);
	}

	@Test
	void validateAcceptsGoodDesign() {
		assertTrue(sample().validate().isSuccess());
	}

	@Test
	void validateRejectsBadCellValues() {
		for (int bad = Cells.MAX_VALUE + 1; bad <= 15; bad++) {
			TrimDesign design = new TrimDesign(Optional.empty(), sample().layer1().with(12, 10, bad), sample().layer2());
			assertTrue(design.validate().isError(), "value " + bad);
			assertTrue(new TrimDesign(Optional.empty(), sample().layer1(), sample().layer2().with(40, 20, bad)).validate().isError());
		}
	}

	@Test
	void validateRejectsEmptyDesigns() {
		assertTrue(TrimDesign.of(Cells.empty(), Cells.empty()).validate().isError());
		// A cell on the sheet that no piece uses (the unused strip right of the arms, 60,20) doesn't count.
		assertTrue(PieceRegions.all().stream().noneMatch(r -> r.layer() == 1 && contains(r, 60, 20)));
		assertTrue(TrimDesign.of(Cells.empty().with(60, 20, Cells.DRAWN), Cells.empty()).validate().isError());
	}

	private static boolean contains(Region r, int x, int y) {
		return x >= r.x() && x < r.x() + r.w() && y >= r.y() && y < r.y() + r.h();
	}

	@Test
	void validateRejectsLongNames() {
		TrimDesign ok = new TrimDesign(Optional.of("x".repeat(TrimDesign.MAX_NAME_LENGTH)), sample().layer1(), sample().layer2());
		TrimDesign tooLong = new TrimDesign(Optional.of("x".repeat(TrimDesign.MAX_NAME_LENGTH + 1)), sample().layer1(), sample().layer2());
		assertTrue(ok.validate().isSuccess());
		assertTrue(tooLong.validate().isError());
		assertTrue(TrimDesign.CODEC.encodeStart(JsonOps.INSTANCE, tooLong).isError());
		ByteBuf buf = Unpooled.buffer();
		assertThrows(IllegalArgumentException.class, () -> TrimDesign.STREAM_CODEC.encode(buf, tooLong));
	}

	@Test
	void codecsRejectOversizedAndMalformedPayloads() {
		byte[] oversized = new byte[TrimDesign.MAX_COMPRESSED_BYTES + 1];
		assertTrue(TrimDesign.fromCompressed(Optional.empty(), oversized).isError());
		JsonElement json = JsonOps.INSTANCE.createMap(java.util.Map.of(
			JsonOps.INSTANCE.createString("cells"), JsonOps.INSTANCE.createString(Base64.getEncoder().encodeToString(oversized))));
		assertTrue(TrimDesign.CODEC.parse(JsonOps.INSTANCE, json).isError());
		// Not deflate data, and valid deflate data of the wrong size.
		assertTrue(TrimDesign.fromCompressed(Optional.empty(), new byte[] {1, 2, 3, 4}).isError());
		java.util.zip.Deflater deflater = new java.util.zip.Deflater();
		deflater.setInput(new byte[TrimDesign.RAW_BYTES + 100]);
		deflater.finish();
		byte[] out = new byte[512];
		int n = deflater.deflate(out);
		assertTrue(TrimDesign.fromCompressed(Optional.empty(), java.util.Arrays.copyOf(out, n)).isError());
		// An oversized byte array on the wire fails to decode.
		ByteBuf buf = Unpooled.buffer();
		buf.writeBoolean(false);
		net.minecraft.network.VarInt.write(buf, oversized.length);
		buf.writeBytes(oversized);
		assertThrows(DecoderException.class, () -> TrimDesign.STREAM_CODEC.decode(buf));
	}

	@Test
	void everyLegalDesignFitsTheCap() {
		// Worst case for deflate: pseudo-random cells everywhere (values 0-9).
		Cells noise = Cells.empty();
		java.util.Random random = new java.util.Random(42);
		for (int y = 0; y < Cells.HEIGHT; y++) {
			for (int x = 0; x < Cells.WIDTH; x++) {
				noise = noise.with(x, y, random.nextInt(10));
			}
		}
		TrimDesign design = TrimDesign.of(noise, noise);
		assertTrue(design.validate().isSuccess());
		assertTrue(design.compress().length <= TrimDesign.MAX_COMPRESSED_BYTES);
		assertEquals(design, TrimDesign.fromCompressed(Optional.empty(), design.compress()).getOrThrow());
	}

	/** Frozen: players have codes like this one. Name "Frozen???"; its base64url has a {@code _}, written {@code +}. */
	private static final String FIXED_CODE = "tg1:AQlGcm96ZW4+Pz8deNpjYBgFFIPC0SAYBaNgFIyCIQxYR6KnAQWBAHc";

	private static TrimDesign ok(String text) {
		return ((TrimDesign.SharedDesign.Ok) TrimDesign.fromShareCode(text)).design();
	}

	/** Designs differing in name and drawing, enough that plain base64url of some contains a {@code _}. */
	private static List<TrimDesign> underscoreProne() {
		return java.util.stream.IntStream.range(0, 40).mapToObj(i -> new TrimDesign(Optional.of("???" + i),
			sample().layer1().with(8 + i % 8, 9 + i / 8, Cells.DRAWN), sample().layer2())).toList();
	}

	@Test
	void shareCodeRoundTripWithoutUnderscores() {
		boolean plus = false;
		for (TrimDesign design : underscoreProne()) {
			String code = design.toShareCode();
			assertTrue(code.startsWith("tg1:") && !code.contains("_"), code);
			assertEquals(design, ok(code));
			plus |= code.contains("+");
		}
		assertTrue(plus, "no code needed the replacement");
		assertEquals(sample(), ok("Look at this:\n> " + sample().toShareCode() + " (mine)\nnice"));
		assertEquals(sample(), ok("tg2:AAAA then tg1:AAAA then " + sample().toShareCode()), "a broken code before a good one");
	}

	@Test
	void fixedShareCodeStaysReadable() {
		assertTrue(FIXED_CODE.contains("+"));
		assertEquals(new TrimDesign(Optional.of("Frozen???"), sample().layer1(), sample().layer2()), ok(FIXED_CODE));
		// The same bytes as 26.3 once inflated; the deflate stream itself may differ between versions.
		assertEquals(inflatedWire(FIXED_CODE), inflatedWire(ok(FIXED_CODE).toShareCode()));
	}

	/** A code's wire bytes with the layers inflated: the name flag and name as hex, then the cells. */
	private static String inflatedWire(String code) {
		ByteBuf buf = Unpooled.wrappedBuffer(java.util.Base64.getUrlDecoder().decode(code.substring(4).replace('+', '_')));
		byte[] head = new byte[buf.readBoolean() ? net.minecraft.network.VarInt.read(buf) : 0];
		buf.readBytes(head);
		byte[] packed = new byte[net.minecraft.network.VarInt.read(buf)];
		buf.readBytes(packed);
		try (var in = new java.util.zip.InflaterInputStream(new java.io.ByteArrayInputStream(packed))) {
			return java.util.HexFormat.of().formatHex(head) + ":" + java.util.HexFormat.of().formatHex(in.readAllBytes());
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	@Test
	void badShareCodesAreRefused() {
		String code = sample().toShareCode();
		var bad = TrimDesign.SharedDesign.Failure.BAD;
		var none = TrimDesign.SharedDesign.Failure.NO_CODE;
		assertEquals(none, TrimDesign.fromShareCode(null));
		assertEquals(none, TrimDesign.fromShareCode("tg1:!!!"));
		assertEquals(none, TrimDesign.fromShareCode("tgd1:" + code.substring(4)));
		assertEquals(TrimDesign.SharedDesign.Failure.NEWER, TrimDesign.fromShareCode("tg2:" + code.substring(4)));
		assertEquals(bad, TrimDesign.fromShareCode("tg0:" + code.substring(4)));
		assertEquals(bad, TrimDesign.fromShareCode(code.substring(0, code.length() - 8)));
		assertEquals(bad, TrimDesign.fromShareCode("tg1:" + "A".repeat(20000)));
		assertEquals(bad, TrimDesign.fromShareCode(code + "AAAA"));
		// No name, a payload that inflates far past two layers.
		java.util.zip.Deflater deflater = new java.util.zip.Deflater(9);
		byte[] drawn = new byte[1 << 20];
		java.util.Arrays.fill(drawn, (byte) 0x11); // every cell drawn, so only the size cap can refuse it
		deflater.setInput(drawn);
		deflater.finish();
		byte[] bomb = new byte[TrimDesign.MAX_COMPRESSED_BYTES];
		int n = deflater.deflate(bomb);
		ByteBuf buf = Unpooled.buffer();
		buf.writeBoolean(false);
		net.minecraft.network.VarInt.write(buf, n);
		buf.writeBytes(bomb, 0, n);
		byte[] wire = new byte[buf.readableBytes()];
		buf.readBytes(wire);
		assertEquals(bad, TrimDesign.fromShareCode("tg1:" + io.github.mackle449.trimsgalore.journal.ShareCode.text(wire)));
	}

	@Test
	void partsKeepOnlyTheSlotsRegions() {
		TrimDesign design = sample();
		assertTrue(design.hasPart(EquipmentSlot.HEAD));
		assertTrue(design.hasPart(EquipmentSlot.LEGS));
		assertFalse(design.hasPart(EquipmentSlot.CHEST));
		assertFalse(design.hasPart(EquipmentSlot.FEET));
		assertTrue(design.partFor(EquipmentSlot.CHEST).isEmpty());
		TrimDesign head = design.partFor(EquipmentSlot.HEAD).orElseThrow();
		assertEquals(Cells.DRAWN, head.layer1().get(10, 10));
		assertTrue(head.layer2().isEmpty());
		assertEquals(design.name(), head.name());
		TrimDesign legs = design.partFor(EquipmentSlot.LEGS).orElseThrow();
		assertTrue(legs.layer1().isEmpty());
		assertEquals(Cells.pinned(3), legs.layer2().get(22, 24));
		assertTrue(head.validate().isSuccess() && legs.validate().isSuccess());
	}

	@Test
	void regionsAreInsideTheSheetAndDoNotOverlapPerLayer() {
		List<Region> all = PieceRegions.all();
		for (Region r : all) {
			assertTrue(r.layer() == 1 || r.layer() == 2);
			assertTrue(r.x() >= 0 && r.y() >= 0 && r.w() > 0 && r.h() > 0, r.toString());
			assertTrue(r.x() + r.w() <= Cells.WIDTH && r.y() + r.h() <= Cells.HEIGHT, r.toString());
		}
		for (int layer = 1; layer <= 2; layer++) {
			boolean[][] taken = new boolean[Cells.WIDTH][Cells.HEIGHT];
			// Chest and legs both contain a body, but on different layers; within a layer nothing may overlap.
			for (Region r : all) {
				if (r.layer() != layer) {
					continue;
				}
				for (int x = r.x(); x < r.x() + r.w(); x++) {
					for (int y = r.y(); y < r.y() + r.h(); y++) {
						assertFalse(taken[x][y], "layer " + layer + " overlaps at " + x + "," + y + " in " + r);
						taken[x][y] = true;
					}
				}
			}
		}
		assertTrue(PieceRegions.regions(EquipmentSlot.MAINHAND).isEmpty());
		// 4 pieces' boxes: head 6 faces, chest body+arms 12, legs body+legs 12, feet 6.
		assertEquals(36, all.size());
	}
}
