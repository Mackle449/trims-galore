package io.github.mackle449.trimsgalore.trim;

import io.github.mackle449.trimsgalore.Codecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.HolderLookup;
import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Unit;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;

/**
 * Value of {@code trimsgalore:style} on dust: its optional style and its glow flag.
 * Serialized as the style's plain id when there is a style and no glow (as it always was), else as
 * {@code {style?, glow?}}; the removed Glowing style's id reads as {@code glow = true} with no style.
 */
public record TrimStyleComponent(Optional<Holder<TrimStyle>> style, boolean glow) implements ComponentTooltip {
	private static final Codec<TrimStyleComponent> OBJECT = RecordCodecBuilder.create(i -> i.group(
		Codecs.strictOptionalField("style", TrimStyle.LENIENT).forGetter(c -> c.style().map(Either::right)),
		Codecs.strictOptionalField("glow", Codec.BOOL, false).forGetter(TrimStyleComponent::glow)
	).apply(i, TrimStyleComponent::fromStored));

	private static final Codec<TrimStyleComponent> PRIMARY = Codec.either(TrimStyle.CODEC, OBJECT).xmap(
		e -> e.map(TrimStyleComponent::new, c -> c),
		c -> c.glow() || c.style().isEmpty() ? Either.right(c) : Either.left(c.style().get()));

	public static final Codec<TrimStyleComponent> CODEC = Codecs.withAlternative(PRIMARY,
		TrimStyle.LEGACY_GLOWING.xmap(unit -> new TrimStyleComponent(Optional.empty(), true), c -> Unit.INSTANCE));

	/** A style with glow off. */
	public TrimStyleComponent(Holder<TrimStyle> style) {
		this(Optional.of(style), false);
	}

	/** Reads a stored style id (possibly the legacy Glowing marker) and the glow field. */
	public static TrimStyleComponent fromStored(Optional<Either<Unit, Holder<TrimStyle>>> stored, boolean glow) {
		boolean legacy = stored.map(e -> e.left().isPresent()).orElse(false);
		return new TrimStyleComponent(stored.flatMap(e -> e.right()), glow || legacy);
	}

	public TrimStyleComponent withGlow(boolean glow) {
		return new TrimStyleComponent(style, glow);
	}

	@Override
	public void addToTooltip(HolderLookup.Provider registries, Consumer<Component> consumer, TooltipFlag flag, ItemStack components) {
		if (!TrimsGaloreComponents.DUST.has(components) && !TrimsGaloreComponents.TUNED.has(components)) {
			TrimTooltip.dust(registries, consumer, flag, null, null, this);
		}
	}
}
