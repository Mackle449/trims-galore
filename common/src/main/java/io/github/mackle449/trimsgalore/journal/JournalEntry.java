package io.github.mackle449.trimsgalore.journal;

import net.minecraft.resources.ResourceKey;
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.core.Holder;
import io.github.mackle449.trimsgalore.trim.TunedDust;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.trim.LegacyGemDust;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * One saved dust: its look and a name. Registry-free (styles and mortar parts are plain ids), so the codecs are pure.
 *
 * @param name     {@link TrimDesign#cleanName} form, 1 to {@link TrimDesign#MAX_NAME_LENGTH} characters
 * @param palette  {@code Blend} (a mortar or material dust) or {@code Colors} (a tuned palette); never {@code Ref}
 * @param style    the style's registry id, if any
 * @param parts    the mortar parts (item ids, at most {@link #MAX_PARTS}) when known, for the crafting tree; else empty
 * @param additive the additive item that styled it, when known
 * @param params   a tuned dust's Advanced settings (as {@code trimsgalore:tuned} stores them); empty = the style's standard look
 */
public record JournalEntry(String name, PaletteSource palette, Optional<ResourceLocation> style, boolean glow,
		List<ResourceLocation> parts, Optional<ResourceLocation> additive, Optional<StyleParams> params) {
	public static final int MAX_PARTS = 8;

	public JournalEntry {
		parts = List.copyOf(parts);
		params = params.filter(p -> !p.values().isEmpty());
	}

	/** An entry without Advanced params (everything saved before they were kept). */
	public JournalEntry(String name, PaletteSource palette, Optional<ResourceLocation> style, boolean glow,
			List<ResourceLocation> parts, Optional<ResourceLocation> additive) {
		this(name, palette, style, glow, parts, additive, Optional.empty());
	}

	/** The entry for a trimmed piece's look; {@code palette} is its own, or the blend of the material a reference names. */
	public static JournalEntry of(String name, TrimsGaloreTrim trim, PaletteSource palette) {
		return new JournalEntry(name, palette, trim.style().flatMap(JournalEntry::styleId), trim.glow(), List.of(),
			Optional.empty(), trim.styleParams());
	}

	/** The entry for a dust with these colors; a tuned dust's params count only with a style. */
	public static JournalEntry ofDust(String name, PaletteSource palette, TrimStyleComponent style, Optional<StyleParams> params) {
		Optional<ResourceLocation> styleId = style == null ? Optional.empty() : style.style().flatMap(JournalEntry::styleId);
		return new JournalEntry(name, palette, styleId, style != null && style.glow(), List.of(), Optional.empty(),
			styleId.isPresent() ? params : Optional.empty());
	}

	/** The entry for the trimming dust holding {@code dust}; empty for glow-only dust or nothing to draw. */
	public static Optional<JournalEntry> ofDust(DataComponentHolder dust, String name) {
		TrimStyleComponent style = dust.get(TrimsGaloreComponents.STYLE.get());
		DustComposition composition = dust.get(TrimsGaloreComponents.DUST.get());
		if (composition != null) {
			return Optional.of(ofDust(name, new PaletteSource.Blend(composition), style, Optional.empty()));
		}
		TunedDust tuned = dust.get(TrimsGaloreComponents.TUNED.get());
		if (tuned == null || tuned.palette().isEmpty()) {
			return Optional.empty();
		}
		return Optional.of(ofDust(name, new PaletteSource.Colors(tuned.palette().get()), style, tuned.params()));
	}

	static Optional<ResourceLocation> styleId(Holder<TrimStyle> style) {
		return style.unwrapKey().map(ResourceKey::location);
	}

	private static final Codec<JournalEntry> RAW = RecordCodecBuilder.create(i -> i.group(
		Codec.STRING.fieldOf("name").forGetter(JournalEntry::name),
		LegacyGemDust.PALETTE.fieldOf("palette").forGetter(e -> Optional.of(e.palette())),
		ResourceLocation.CODEC.optionalFieldOf("style").forGetter(JournalEntry::style),
		Codec.BOOL.optionalFieldOf("glow", false).forGetter(JournalEntry::glow),
		ResourceLocation.CODEC.listOf().optionalFieldOf("parts", List.of()).forGetter(JournalEntry::parts),
		ResourceLocation.CODEC.optionalFieldOf("additive").forGetter(JournalEntry::additive),
		StyleParams.CODEC.optionalFieldOf("params").forGetter(JournalEntry::params)
	).apply(i, (name, palette, style, glow, parts, additive, params) ->
		new JournalEntry(name, palette.orElse(null), style, glow, parts, additive, params))); // null only until converted below

	public static final Codec<JournalEntry> CODEC = Codec.of(RAW, new Decoder<JournalEntry>() {
		@Override
		public <T> DataResult<Pair<JournalEntry, T>> decode(DynamicOps<T> ops, T input) {
			return RAW.decode(ops, input).map(p -> p.mapFirst(e -> e.palette() == null ? LegacyGemDust.entry(ops, e) : e));
		}
	}).validate(JournalEntry::check);

	private static final StreamCodec<ByteBuf, String> NAME_STREAM = ByteBufCodecs.stringUtf8(TrimDesign.MAX_NAME_LENGTH);
	private static final StreamCodec<ByteBuf, Optional<ResourceLocation>> ID_STREAM = ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC);
	private static final StreamCodec<ByteBuf, List<ResourceLocation>> PARTS_STREAM =
		ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_PARTS));
	private static final StreamCodec<ByteBuf, Optional<StyleParams>> PARAMS_STREAM = ByteBufCodecs.optional(StyleParams.STREAM_CODEC);

	/** By hand: 1.21.1's {@code composite} takes at most six fields. Same field order and bytes as 26.3. */
	private static final StreamCodec<ByteBuf, JournalEntry> RAW_STREAM = StreamCodec.of(
		(buf, e) -> {
			NAME_STREAM.encode(buf, e.name);
			PaletteSource.STREAM_CODEC.encode(buf, e.palette);
			ID_STREAM.encode(buf, e.style);
			ByteBufCodecs.BOOL.encode(buf, e.glow);
			PARTS_STREAM.encode(buf, e.parts);
			ID_STREAM.encode(buf, e.additive);
			PARAMS_STREAM.encode(buf, e.params);
		},
		buf -> new JournalEntry(NAME_STREAM.decode(buf), PaletteSource.STREAM_CODEC.decode(buf), ID_STREAM.decode(buf),
			ByteBufCodecs.BOOL.decode(buf), PARTS_STREAM.decode(buf), ID_STREAM.decode(buf), PARAMS_STREAM.decode(buf)));

	/** Validates on both encode and decode, like {@code TrimDesign.STREAM_CODEC}. */
	public static final StreamCodec<ByteBuf, JournalEntry> STREAM_CODEC = StreamCodec.of(
		(buf, entry) -> RAW_STREAM.encode(buf, check(entry).getOrThrow(IllegalArgumentException::new)),
		buf -> check(RAW_STREAM.decode(buf)).getOrThrow(DecoderException::new));

	/** Ok if this entry may exist: a clean name, a usable palette kind, part count. */
	public static DataResult<JournalEntry> check(JournalEntry entry) {
		if (TrimDesign.cleanName(entry.name).filter(entry.name::equals).isEmpty()) {
			return DataResult.error(() -> "Journal entry name must be 1-" + TrimDesign.MAX_NAME_LENGTH + " clean characters");
		}
		if (entry.palette instanceof PaletteSource.Ref) {
			return DataResult.error(() -> "A journal entry holds a blend or colors, not a palette reference");
		}
		if (entry.parts.size() > MAX_PARTS) {
			return DataResult.error(() -> "A journal entry has at most " + MAX_PARTS + " mortar parts");
		}
		return DataResult.success(entry);
	}

	/** The same dust look (name and recipe hints aside): what makes a save a duplicate. Advanced params are part of the look. */
	public boolean sameLook(JournalEntry other) {
		return palette.equals(other.palette) && style.equals(other.style) && glow == other.glow && params.equals(other.params);
	}

	public JournalEntry named(String newName) {
		return new JournalEntry(newName, palette, style, glow, parts, additive, params);
	}

	public JournalEntry withParams(Optional<StyleParams> newParams) {
		return new JournalEntry(name, palette, style, glow, parts, additive, newParams);
	}

	public boolean hasParts() {
		return !parts.isEmpty();
	}
}
