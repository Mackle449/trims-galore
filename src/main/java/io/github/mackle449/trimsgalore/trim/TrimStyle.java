package io.github.mackle449.trimsgalore.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.TrimsGalore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.codec.RegistryFixedCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * A trim style, loaded from {@code data/<ns>/trimsgalore/trim_style/<name>.json} into the synced dynamic registry
 * {@link #KEY}. {@code additive} is the item(s) that give dust this style at the mortar; {@code effect} is how it
 * looks (code, see {@link StyleEffect}); {@code description} names it in tooltips.
 */
public record TrimStyle(Ingredient additive, StyleEffect effect, Component description) {
	public static final ResourceKey<Registry<TrimStyle>> KEY = ResourceKey.createRegistryKey(TrimsGalore.id("trim_style"));

	public static final Codec<TrimStyle> DIRECT_CODEC = RecordCodecBuilder.create(i -> i.group(
		Ingredient.CODEC.fieldOf("additive").forGetter(TrimStyle::additive),
		StyleEffect.CODEC.fieldOf("effect").forGetter(TrimStyle::effect),
		ComponentSerialization.CODEC.fieldOf("description").forGetter(TrimStyle::description)
	).apply(i, TrimStyle::new));

	/** A style by registry id: a plain id string on disk, which is what the trim and dust components store. */
	public static final Codec<Holder<TrimStyle>> CODEC = RegistryFixedCodec.create(KEY);
	public static final StreamCodec<RegistryFriendlyByteBuf, Holder<TrimStyle>> STREAM_CODEC = ByteBufCodecs.holderRegistry(KEY);

	/** The "Style: ..." line on dust and trimmed armor. */
	public static final String TOOLTIP_KEY = "item.trimsgalore.style";

	public Component tooltipLine() {
		return Component.translatable(TOOLTIP_KEY, description).withStyle(ChatFormatting.GRAY);
	}
}
