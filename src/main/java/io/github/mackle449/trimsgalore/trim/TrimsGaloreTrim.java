package io.github.mackle449.trimsgalore.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.equipment.trim.TrimPattern;

/** Value of the {@code trimsgalore:trim} component. {@code style} is always empty in phase 1. */
public record TrimsGaloreTrim(Holder<TrimPattern> pattern, PaletteSource palette, Optional<Identifier> style) {
	public static final Codec<TrimsGaloreTrim> CODEC = RecordCodecBuilder.create(i -> i.group(
		TrimPattern.CODEC.fieldOf("pattern").forGetter(TrimsGaloreTrim::pattern),
		PaletteSource.CODEC.fieldOf("palette").forGetter(TrimsGaloreTrim::palette),
		Identifier.CODEC.optionalFieldOf("style").forGetter(TrimsGaloreTrim::style)
	).apply(i, TrimsGaloreTrim::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, TrimsGaloreTrim> STREAM_CODEC = StreamCodec.composite(
		TrimPattern.STREAM_CODEC, TrimsGaloreTrim::pattern,
		PaletteSource.STREAM_CODEC, TrimsGaloreTrim::palette,
		ByteBufCodecs.optional(Identifier.STREAM_CODEC), TrimsGaloreTrim::style,
		TrimsGaloreTrim::new);
}
