package io.github.mackle449.trimsgalore.trim;

import io.github.mackle449.trimsgalore.Codecs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.HolderLookup;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.trim.PieceRegions.Region;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.TooltipFlag;

/**
 * A player-drawn trim (value of {@code trimsgalore:design}): an optional name and two 64x32 cell layers, layer 1 the
 * outer humanoid armor sheet (helmet, chestplate, boots) and layer 2 the leggings sheet. See {@link Cells} for cell
 * values and {@link PieceRegions} for which cells a piece uses; cells outside every piece region are ignored.
 *
 * <p><b>Serialized form</b> (the compressed payload, fixed forever): the two layers' packed bytes (1024 each)
 * concatenated, 2048 bytes, deflated (zlib, level 9). JSON/NBT stores it as a base64 string
 * ({@code {"name": "..", "cells": "<base64>"}}); a share code holds {@code optional name, byte[] compressed}.
 * Deflate over RLE: designs are mostly empty cells with a few solid shapes, which deflate squeezes to a few hundred
 * bytes, and the JDK ships it.
 *
 * <p><b>{@link #validate()} is the single check</b>: the codecs, the (later) write packet and share-code import all
 * go through it, so a design that exists in memory or on the wire has passed it.
 */
public record TrimDesign(Optional<String> name, Cells layer1, Cells layer2) implements ComponentTooltip {
	/** Longest allowed name, in chars. */
	public static final int MAX_NAME_LENGTH = 32;
	/** Raw payload size: two packed layers. */
	public static final int RAW_BYTES = 2 * Cells.PACKED_BYTES;
	/**
	 * Cap on the compressed payload. Deflate output for 2048 raw bytes never exceeds ~2.1 KiB, so every legal design
	 * fits; the cap is what bounds what a decoder will accept (and inflate) from the wire, a share code or a file.
	 */
	public static final int MAX_COMPRESSED_BYTES = 4096;
	/** Share code prefix; version 1 = base64url (no padding) of the name and compressed payload. */
	public static final String SHARE_PREFIX = "tg1:";
	/** Longest share code text we will decode (base64 of the largest stream payload, with slack). */
	private static final int MAX_SHARE_CHARS = SHARE_PREFIX.length() + (MAX_COMPRESSED_BYTES + 2 * MAX_NAME_LENGTH * 3 + 16) * 4 / 3 + 8;

	public static final String NAME_TOOLTIP_KEY = "item.trimsgalore.design.name";
	public static final String PIECES_TOOLTIP_KEY = "item.trimsgalore.design.pieces";

	/** What the codec reads and writes: {@code cells} is base64 of the compressed payload. */
	private record Raw(Optional<String> name, String cells) {
		static final Codec<Raw> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codecs.strictOptionalField("name", Codec.STRING).forGetter(Raw::name),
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

	/** The share code's bytes: optional name, compressed payload (the same bytes on every version). */
	private void write(FriendlyByteBuf buf) {
		DataResult<TrimDesign> valid = validate();
		if (valid.result().isEmpty()) {
			throw new IllegalArgumentException(valid.error().orElseThrow().message());
		}
		buf.writeBoolean(name.isPresent());
		name.ifPresent(n -> buf.writeUtf(n, MAX_NAME_LENGTH));
		buf.writeByteArray(compress());
	}

	private static TrimDesign read(FriendlyByteBuf buf) {
		Optional<String> name = buf.readBoolean() ? Optional.of(buf.readUtf(MAX_NAME_LENGTH)) : Optional.empty();
		byte[] compressed = buf.readByteArray(MAX_COMPRESSED_BYTES);
		return fromCompressed(name, compressed).getOrThrow(false, error -> {
		});
	}

	/** {@code tg1:} + base64url (no padding) of {@link #write}'s bytes. */
	public String toShareCode() {
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		try {
			write(buf);
			byte[] bytes = new byte[buf.readableBytes()];
			buf.readBytes(bytes);
			return SHARE_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		} finally {
			buf.release();
		}
	}

	/** Parses and validates a share code; whitespace around it is ignored. */
	public static DataResult<TrimDesign> fromShareCode(String code) {
		String text = code.strip();
		if (!text.startsWith(SHARE_PREFIX)) {
			return DataResult.error(() -> "Not a trim design share code");
		}
		if (text.length() > MAX_SHARE_CHARS) {
			return DataResult.error(() -> "Share code too long");
		}
		byte[] bytes;
		try {
			bytes = Base64.getUrlDecoder().decode(text.substring(SHARE_PREFIX.length()).getBytes(StandardCharsets.US_ASCII));
		} catch (IllegalArgumentException e) {
			return DataResult.error(() -> "Share code is not base64url");
		}
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes));
		try {
			TrimDesign design = read(buf);
			if (buf.isReadable()) {
				return DataResult.error(() -> "Share code has trailing data");
			}
			return DataResult.success(design);
		} catch (RuntimeException e) {
			return DataResult.error(() -> "Invalid share code: " + e.getMessage());
		} finally {
			buf.release();
		}
	}

	@Override
	public void addToTooltip(HolderLookup.Provider registries, Consumer<Component> consumer, TooltipFlag flag, ItemStack components) {
		name.ifPresent(n -> consumer.accept(Component.translatable(NAME_TOOLTIP_KEY, n).withStyle(ChatFormatting.GRAY)));
		Component pieces = piecesText();
		if (pieces != null) {
			consumer.accept(Component.translatable(PIECES_TOOLTIP_KEY, pieces).withStyle(ChatFormatting.GRAY));
		}
	}

	/** The armor pieces this design has parts for, as "helmet, chestplate"; null if none. */
	public Component piecesText() {
		String[] keys = {"helmet", "chestplate", "leggings", "boots"};
		EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		net.minecraft.network.chat.MutableComponent out = null;
		for (int i = 0; i < slots.length; i++) {
			if (hasPart(slots[i])) {
				Component piece = Component.translatable("item.trimsgalore.design.piece." + keys[i]);
				out = out == null ? piece.copy() : out.append(", ").append(piece);
			}
		}
		return out;
	}
}
