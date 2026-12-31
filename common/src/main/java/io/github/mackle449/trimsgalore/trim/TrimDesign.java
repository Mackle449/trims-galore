package io.github.mackle449.trimsgalore.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.journal.ShareCode;
import io.github.mackle449.trimsgalore.trim.PieceRegions.Region;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipProvider;

/**
 * A player-drawn trim (value of {@code trimsgalore:design}): an optional name and two 64x32 cell layers, layer 1 the
 * outer humanoid armor sheet (helmet, chestplate, boots) and layer 2 the leggings sheet. See {@link Cells} for cell
 * values and {@link PieceRegions} for which cells a piece uses; cells outside every piece region are ignored.
 *
 * <p><b>Serialized form</b> (the compressed payload, fixed forever): the two layers' packed bytes (1024 each)
 * concatenated, 2048 bytes, deflated (zlib, level 9). JSON/NBT stores it as a base64 string
 * ({@code {"name": "..", "cells": "<base64>"}}); the stream codec sends {@code optional name, byte[] compressed}.
 * Deflate over RLE: designs are mostly empty cells with a few solid shapes, which deflate squeezes to a few hundred
 * bytes, and the JDK ships it.
 *
 * <p><b>Share code</b> ({@link #toShareCode}): public and fixed, like the payload. Players post these.
 *
 * <p><b>{@link #validate()} is the single check</b>: the codecs, the (later) write packet and share-code import all
 * go through it, so a design that exists in memory or on the wire has passed it.
 */
public record TrimDesign(Optional<String> name, Cells layer1, Cells layer2) implements TooltipProvider {
	/** Longest allowed name, in chars. */
	public static final int MAX_NAME_LENGTH = 32;
	/** Raw payload size: two packed layers. */
	public static final int RAW_BYTES = 2 * Cells.PACKED_BYTES;
	/**
	 * Cap on the compressed payload. Deflate output for 2048 raw bytes never exceeds ~2.1 KiB, so every legal design
	 * fits; the cap is what bounds what a decoder will accept (and inflate) from the wire, a share code or a file.
	 */
	public static final int MAX_COMPRESSED_BYTES = 4096;
	/** Share code prefix; version 1's text form is public and fixed: see {@link #toShareCode}. */
	public static final String SHARE_PREFIX = "tg1:";
	/** Longest share code body we will decode (base64 of the largest stream payload, with slack). */
	private static final int MAX_SHARE_CHARS = (MAX_COMPRESSED_BYTES + 2 * MAX_NAME_LENGTH * 3 + 16) * 4 / 3 + 8;

	private static final Pattern CODE = Pattern.compile("tg(\\d{1,4}):([A-Za-z0-9+-]+)");

	/** What {@link #fromShareCode} found. */
	public sealed interface SharedDesign {
		record Ok(TrimDesign design) implements SharedDesign {
		}

		enum Failure implements SharedDesign {
			/** No design code in the text. */
			NO_CODE,
			/** A code that is damaged or not ours. */
			BAD,
			/** A code of a later format version. */
			NEWER
		}
	}

	public static final String NAME_TOOLTIP_KEY = "item.trimsgalore.design.name";
	public static final String PIECES_TOOLTIP_KEY = "item.trimsgalore.design.pieces";

	/** What the codec reads and writes: {@code cells} is base64 of the compressed payload. */
	private record Raw(Optional<String> name, String cells) {
		static final Codec<Raw> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.optionalFieldOf("name").forGetter(Raw::name),
			Codec.STRING.fieldOf("cells").forGetter(Raw::cells)
		).apply(i, Raw::new));
	}

	public static final Codec<TrimDesign> CODEC = Raw.CODEC.flatXmap(
		raw -> {
			if (raw.cells().length() > MAX_COMPRESSED_BYTES * 2) {
				return DataResult.error(() -> "Trim design payload too large");
			}
			try {
				return fromCompressed(raw.name(), Base64.getDecoder().decode(raw.cells()));
			} catch (IllegalArgumentException e) {
				return DataResult.error(() -> "Trim design cells are not base64");
			}
		},
		design -> design.validate().map(d -> new Raw(d.name(), Base64.getEncoder().encodeToString(d.compress()))));

	public static final StreamCodec<ByteBuf, TrimDesign> STREAM_CODEC = StreamCodec.of(
		(buf, design) -> {
			DataResult<TrimDesign> valid = design.validate();
			if (valid.isError()) {
				throw new IllegalArgumentException(valid.error().orElseThrow().message());
			}
			ByteBufCodecs.optional(ByteBufCodecs.stringUtf8(MAX_NAME_LENGTH)).encode(buf, design.name());
			ByteBufCodecs.byteArray(MAX_COMPRESSED_BYTES).encode(buf, design.compress());
		},
		buf -> {
			Optional<String> name = ByteBufCodecs.optional(ByteBufCodecs.stringUtf8(MAX_NAME_LENGTH)).decode(buf);
			byte[] compressed = ByteBufCodecs.byteArray(MAX_COMPRESSED_BYTES).decode(buf);
			return fromCompressed(name, compressed).getOrThrow(DecoderException::new);
		});

	public static TrimDesign of(Cells layer1, Cells layer2) {
		return new TrimDesign(Optional.empty(), layer1, layer2);
	}

	/**
	 * A typed name made storable: control characters and section signs are dropped, the text is stripped and cut to
	 * {@link #MAX_NAME_LENGTH}; nothing left means no name.
	 */
	public static Optional<String> cleanName(String text) {
		if (text == null) {
			return Optional.empty();
		}
		StringBuilder sb = new StringBuilder(text.length());
		text.codePoints().filter(c -> !Character.isISOControl(c) && c != '\u00a7').forEach(sb::appendCodePoint);
		String cleaned = sb.toString().strip();
		if (cleaned.length() > MAX_NAME_LENGTH) {
			cleaned = cleaned.substring(0, MAX_NAME_LENGTH).stripTrailing();
		}
		return cleaned.isEmpty() ? Optional.empty() : Optional.of(cleaned);
	}

	/** This design with its name passed through {@link #cleanName}. */
	public TrimDesign withCleanName() {
		return new TrimDesign(name.flatMap(TrimDesign::cleanName), layer1, layer2);
	}

	/** Ok if this design may exist: name length, cell values, something drawn in a piece region, payload cap. */
	public DataResult<TrimDesign> validate() {
		if (name.isPresent() && name.get().length() > MAX_NAME_LENGTH) {
			return DataResult.error(() -> "Trim design name longer than " + MAX_NAME_LENGTH + " characters");
		}
		if (!layer1.valuesInRange() || !layer2.valuesInRange()) {
			return DataResult.error(() -> "Trim design has a cell value above " + Cells.MAX_VALUE);
		}
		if (!hasDrawnCells()) {
			return DataResult.error(() -> "Trim design has no drawn cell inside a piece region");
		}
		if (compress().length > MAX_COMPRESSED_BYTES) {
			return DataResult.error(() -> "Trim design payload larger than " + MAX_COMPRESSED_BYTES + " bytes");
		}
		return DataResult.success(this);
	}

	private boolean hasDrawnCells() {
		for (Region r : PieceRegions.all()) {
			if (layer(r.layer()).anySet(r.x(), r.y(), r.w(), r.h())) {
				return true;
			}
		}
		return false;
	}

	/** Layer 1 or 2. */
	public Cells layer(int layer) {
		return layer == 1 ? layer1 : layer2;
	}

	/** True if the slot has a drawn or pinned cell in one of its regions. */
	public boolean hasPart(EquipmentSlot slot) {
		for (Region r : PieceRegions.regions(slot)) {
			if (layer(r.layer()).anySet(r.x(), r.y(), r.w(), r.h())) {
				return true;
			}
		}
		return false;
	}

	/**
	 * This design reduced to one armor slot (what smithing stores on that piece): cells outside the slot's regions
	 * are cleared, the name is kept. Empty if the slot has nothing drawn.
	 */
	public Optional<TrimDesign> partFor(EquipmentSlot slot) {
		if (!hasPart(slot)) {
			return Optional.empty();
		}
		return Optional.of(new TrimDesign(name,
			layer1.restrictedTo(PieceRegions.regions(slot), 1),
			layer2.restrictedTo(PieceRegions.regions(slot), 2)));
	}

	/** The deflated payload (see the class comment). */
	public byte[] compress() {
		byte[] raw = new byte[RAW_BYTES];
		System.arraycopy(layer1.toPacked(), 0, raw, 0, Cells.PACKED_BYTES);
		System.arraycopy(layer2.toPacked(), 0, raw, Cells.PACKED_BYTES, Cells.PACKED_BYTES);
		Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
		try {
			deflater.setInput(raw);
			deflater.finish();
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] chunk = new byte[512];
			while (!deflater.finished()) {
				out.write(chunk, 0, deflater.deflate(chunk));
			}
			return out.toByteArray();
		} finally {
			deflater.end();
		}
	}

	/** Inflates and validates a payload; never inflates more than {@link #RAW_BYTES}. */
	public static DataResult<TrimDesign> fromCompressed(Optional<String> name, byte[] compressed) {
		if (compressed.length > MAX_COMPRESSED_BYTES) {
			return DataResult.error(() -> "Trim design payload larger than " + MAX_COMPRESSED_BYTES + " bytes");
		}
		byte[] raw = new byte[RAW_BYTES + 1];
		int length;
		Inflater inflater = new Inflater();
		try {
			inflater.setInput(compressed);
			length = inflater.inflate(raw);
			if (!inflater.finished() || inflater.getRemaining() != 0 || length != RAW_BYTES) {
				return DataResult.error(() -> "Trim design payload has the wrong size");
			}
		} catch (DataFormatException e) {
			return DataResult.error(() -> "Trim design payload is not valid deflate data");
		} finally {
			inflater.end();
		}
		byte[] l1 = new byte[Cells.PACKED_BYTES];
		byte[] l2 = new byte[Cells.PACKED_BYTES];
		System.arraycopy(raw, 0, l1, 0, Cells.PACKED_BYTES);
		System.arraycopy(raw, Cells.PACKED_BYTES, l2, 0, Cells.PACKED_BYTES);
		return new TrimDesign(name, Cells.ofPacked(l1), Cells.ofPacked(l2)).validate();
	}

	/**
	 * {@code tg1:} + base64url (no padding, {@code +} where it has {@code _}: Markdown eats that) of the stream-codec
	 * bytes (name and compressed payload).
	 */
	public String toShareCode() {
		ByteBuf buf = Unpooled.buffer();
		try {
			STREAM_CODEC.encode(buf, this);
			byte[] bytes = new byte[buf.readableBytes()];
			buf.readBytes(bytes);
			return SHARE_PREFIX + ShareCode.text(bytes);
		} finally {
			buf.release();
		}
	}

	/** The first readable design code in {@code text} (a whole comment may be pasted); never throws. */
	public static SharedDesign fromShareCode(String text) {
		if (text == null) {
			return SharedDesign.Failure.NO_CODE;
		}
		Matcher m = CODE.matcher(text.length() > ShareCode.MAX_TEXT ? text.substring(0, ShareCode.MAX_TEXT) : text);
		SharedDesign first = SharedDesign.Failure.NO_CODE;
		while (m.find()) {
			SharedDesign read = read(m.group(1), m.group(2));
			if (read instanceof SharedDesign.Ok) {
				return read;
			}
			if (first == SharedDesign.Failure.NO_CODE) {
				first = read;
			}
		}
		return first;
	}

	private static SharedDesign read(String version, String body) {
		int v = Integer.parseInt(version);
		if (v != 1) {
			return v > 1 ? SharedDesign.Failure.NEWER : SharedDesign.Failure.BAD;
		}
		if (body.length() > MAX_SHARE_CHARS) {
			return SharedDesign.Failure.BAD;
		}
		ByteBuf buf = null;
		try {
			buf = Unpooled.wrappedBuffer(Base64.getUrlDecoder().decode(body.replace('+', '_')));
			TrimDesign design = STREAM_CODEC.decode(buf);
			return buf.isReadable() ? SharedDesign.Failure.BAD : new SharedDesign.Ok(design.withCleanName());
		} catch (RuntimeException e) {
			return SharedDesign.Failure.BAD;
		} finally {
			if (buf != null) {
				buf.release();
			}
		}
	}

	@Override
	public void addToTooltip(Item.TooltipContext context, Consumer<Component> consumer, TooltipFlag flag, DataComponentGetter components) {
		name.ifPresent(n -> consumer.accept(Component.translatable(NAME_TOOLTIP_KEY, n).withStyle(ChatFormatting.GRAY)));
		Component pieces = piecesText();
		if (pieces != null) {
			consumer.accept(Component.translatable(PIECES_TOOLTIP_KEY, pieces).withStyle(ChatFormatting.GRAY));
		}
	}

	/** The armor pieces this design has parts for, as "helmet, chestplate"; null if none. */
	public Component piecesText() {
		return join(pieces());
	}

	/** The names of the armor pieces this design has parts for, head to feet. */
	List<Component> pieces() {
		String[] keys = {"helmet", "chestplate", "leggings", "boots"};
		EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		List<Component> out = new java.util.ArrayList<>();
		for (int i = 0; i < slots.length; i++) {
			if (hasPart(slots[i])) {
				out.add(Component.translatable("item.trimsgalore.design.piece." + keys[i]));
			}
		}
		return out;
	}

	private static net.minecraft.network.chat.MutableComponent join(List<Component> pieces) {
		net.minecraft.network.chat.MutableComponent out = null;
		for (Component piece : pieces) {
			out = out == null ? piece.copy() : out.append(", ").append(piece);
		}
		return out;
	}

	/** The written template's Shift lines: the pieces (two to a line), then the design code. */
	public void addDetails(Consumer<Component> consumer, DataComponentGetter components) {
		List<Component> pieces = pieces();
		int first = pieces.size() > 2 ? 2 : pieces.size();
		if (first > 0) {
			net.minecraft.network.chat.MutableComponent line = join(pieces.subList(0, first));
			if (first < pieces.size()) {
				line.append(",");
			}
			consumer.accept(Component.translatable(PIECES_TOOLTIP_KEY, line).withStyle(ChatFormatting.GRAY));
		}
		if (first < pieces.size()) {
			consumer.accept(TrimTooltip.indented(join(pieces.subList(first, pieces.size())), ChatFormatting.GRAY));
		}
		TrimTooltip.codeLines(consumer, TrimTooltip.share(components));
	}
}
