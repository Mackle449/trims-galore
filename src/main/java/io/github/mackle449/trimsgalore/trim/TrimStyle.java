package io.github.mackle449.trimsgalore.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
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
 * looks (code, see {@link StyleEffect}); {@code description} names it in tooltips. {@code uncolored} (optional,
 * default false; the effect must support it) means the additive alone, with no material, makes an uncolored dust
 * whose trim takes its colors from the effect ({@link PaletteSource.None}).
 */
public record TrimStyle(Ingredient additive, StyleEffect effect, Component description, boolean uncolored) {
	public static final ResourceKey<Registry<TrimStyle>> KEY = ResourceKey.createRegistryKey(TrimsGalore.id("trim_style"));

	public static final Codec<TrimStyle> DIRECT_CODEC = RecordCodecBuilder.<TrimStyle>create(i -> i.group(
		Ingredient.CODEC.fieldOf("additive").forGetter(TrimStyle::additive),
		StyleEffect.CODEC.fieldOf("effect").forGetter(TrimStyle::effect),
		ComponentSerialization.CODEC.fieldOf("description").forGetter(TrimStyle::description),
		Codec.BOOL.optionalFieldOf("uncolored", false).forGetter(TrimStyle::uncolored)
	).apply(i, (additive, effect, description, uncolored) -> new TrimStyle(additive, effect, description, uncolored))).validate(style -> !style.uncolored() || style.effect().supportsUncolored()
		? DataResult.success(style)
		: DataResult.error(() -> "uncolored is not supported by effect " + style.effect().kind().id()));

	public TrimStyle(Ingredient additive, StyleEffect effect, Component description) {
		this(additive, effect, description, false);
	}

	/** A style by registry id: a plain id string on disk, which is what the trim and dust components store. */
	public static final Codec<Holder<TrimStyle>> CODEC = RegistryFixedCodec.create(KEY);
	public static final StreamCodec<RegistryFriendlyByteBuf, Holder<TrimStyle>> STREAM_CODEC = ByteBufCodecs.holderRegistry(KEY);

	/** The "Style: ..." line on dust and trimmed armor. */
	public static final String TOOLTIP_KEY = "item.trimsgalore.style";

	/** The "Uncolored" line on dust that has a style and no material. */
	public static final String UNCOLORED_KEY = "item.trimsgalore.uncolored";
	/** The material line of a trim with no palette (uncolored magma). */
	public static final String UNCOLORED_MATERIAL_KEY = "item.trimsgalore.trim.uncolored";

	/**
	 * The material line key of an uncolored trim: {@code item.trimsgalore.trim.uncolored.<style path>} for a
	 * {@code trimsgalore} style when the language has it (Magma for magmatic, Portal for gateway), else the generic
	 * {@link #UNCOLORED_MATERIAL_KEY} (so {@code other:gateway} never claims to be Portal).
	 */
	public static String uncoloredMaterialKey(java.util.Optional<net.minecraft.core.Holder<TrimStyle>> style) {
		return style.flatMap(net.minecraft.core.Holder::unwrapKey)
			.filter(k -> k.identifier().getNamespace().equals(io.github.mackle449.trimsgalore.TrimsGalore.MOD_ID))
			.map(k -> UNCOLORED_MATERIAL_KEY + "." + k.identifier().getPath())
			.filter(net.minecraft.locale.Language.getInstance()::has)
			.orElse(UNCOLORED_MATERIAL_KEY);
	}

	public Component tooltipLine() {
		return Component.translatable(TOOLTIP_KEY, description).withStyle(ChatFormatting.GRAY);
	}
}
