package io.github.mackle449.trimsgalore.trim;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.armortrim.TrimPattern;

/** Value of the {@code trimsgalore:trim} component. {@code style} is serialized as a plain style id, as it always was. */
public record TrimsGaloreTrim(PatternSource pattern, PaletteSource palette, Optional<Holder<TrimStyle>> style, boolean glow,
		Optional<StyleParams> styleParams) implements ComponentTooltip {
	/**
	 * {@code glow} is optional (missing = false); the removed Glowing style's id reads as glow true with no style.
	 * {@code style_params} is optional (missing = the style's defaults) and is clamped to the style's declared ranges
	 * on decode ({@link #sanitized()}), so old trims decode unchanged.
	 */
	public static final Codec<TrimsGaloreTrim> CODEC = RecordCodecBuilder.create(i -> i.group(
		PatternSource.CODEC.fieldOf("pattern").forGetter(TrimsGaloreTrim::pattern),
		LegacyGemDust.PALETTE.fieldOf("palette").forGetter(t -> Optional.of(t.palette())),
		TrimStyle.LENIENT.optionalFieldOf("style").forGetter(t -> t.style().map(Either::right)),
		Codec.BOOL.optionalFieldOf("glow", false).forGetter(TrimsGaloreTrim::glow),
		StyleParams.CODEC.optionalFieldOf("style_params").forGetter(TrimsGaloreTrim::styleParams)
	).apply(i, (pattern, palette, style, glow, params) -> {
		TrimStyleComponent stored = TrimStyleComponent.fromStored(style, glow);
		return LegacyGemDust.trim(pattern, palette, stored.style(), stored.glow(), params).sanitized();
	}));

	public static final StreamCodec<RegistryFriendlyByteBuf, TrimsGaloreTrim> STREAM_CODEC = StreamCodec.composite(
		PatternSource.STREAM_CODEC, TrimsGaloreTrim::pattern,
		PaletteSource.STREAM_CODEC, TrimsGaloreTrim::palette,
		ByteBufCodecs.optional(TrimStyle.STREAM_CODEC), TrimsGaloreTrim::style,
		ByteBufCodecs.BOOL, TrimsGaloreTrim::glow,
		ByteBufCodecs.optional(StyleParams.STREAM_CODEC), TrimsGaloreTrim::styleParams,
		(pattern, palette, style, glow, params) -> new TrimsGaloreTrim(pattern, palette, style, glow, params).sanitized());

	/** A trim with default style settings. */
	public TrimsGaloreTrim(PatternSource pattern, PaletteSource palette, Optional<Holder<TrimStyle>> style, boolean glow) {
		this(pattern, palette, style, glow, Optional.empty());
	}

	/**
	 * This with {@code style_params} clamped to the style's declared ranges (dropped without a style). Params of a style
	 * that is not resolved yet (a bare registry reference during early loading) are kept as they are.
	 */
	public TrimsGaloreTrim sanitized() {
		if (styleParams.isEmpty()) {
			return this;
		}
		Optional<StyleParams> clean;
		if (style.isEmpty()) {
			clean = Optional.empty();
		} else if (!style.get().isBound()) {
			return this;
		} else {
			clean = StyleParams.sanitize(styleParams, style.get().value().params());
		}
		return clean.equals(styleParams) ? this : new TrimsGaloreTrim(pattern, palette, style, glow, clean);
	}

	/** A trim with glow off. */
	public TrimsGaloreTrim(PatternSource pattern, PaletteSource palette, Optional<Holder<TrimStyle>> style) {
		this(pattern, palette, style, false);
	}

	/** A trim with a registered pattern (the only kind before designs), glow off. */
	public TrimsGaloreTrim(Holder<TrimPattern> pattern, PaletteSource palette, Optional<Holder<TrimStyle>> style) {
		this(new PatternSource.Vanilla(pattern), palette, style, false);
	}

	/** Pattern line for a design without a name. */
	public static final String DESIGN_KEY = "item.trimsgalore.trim.design";

	/** Material line for a {@code Colors} palette. */
	public static final String TUNED_KEY = "item.trimsgalore.tuned_dust";

	private static final Component UPGRADE_TITLE = Component.translatable(
		Util.makeDescriptionId("item", ResourceLocation.withDefaultNamespace("smithing_template.upgrade"))).withStyle(ChatFormatting.GRAY);

	/**
	 * Vanilla-style lines: the "Armor Trim:" header, the pattern, then the material. Blend lists the composition
	 * (as the dust tooltip does) in the largest material's style; Ref names the material whose palette it is, if any;
	 * Colors is "Tuned Dust". Then the lines shared with dust ({@link TrimTooltip}).
	 */
	@Override
	public void addToTooltip(Item.TooltipContext context, Consumer<Component> consumer, TooltipFlag flag, DataComponentHolder components) {
		// No registries when a recipe viewer builds tooltips off the main thread (REI).
		Optional<? extends HolderLookup.RegistryLookup<TrimMaterial>> registry = Optional.ofNullable(context.registries())
			.flatMap(provider -> provider.lookup(Registries.TRIM_MATERIAL));
		consumer.accept(UPGRADE_TITLE);
		boolean moreMaterials = false;
		switch (palette) {
			case PaletteSource.Blend blend -> {
				Optional<Holder<TrimMaterial>> largest = largest(blend.composition(), registry);
				consumer.accept(patternLine(largest, components));
				Style style = largest.map(h -> h.value().description().getStyle()).orElse(Style.EMPTY);
				for (Component line : blend.composition().lines(context.registries(), TrimTooltip.view.shiftDown())) {
					consumer.accept(CommonComponents.space().withStyle(style).append(line));
				}
				moreMaterials = blend.composition().weights().size() > DustComposition.MAX_LISTED;
			}
			case PaletteSource.Ref ref -> {
				Optional<Holder<TrimMaterial>> material = registry.flatMap(r -> r.listElements()
					.filter(h -> PaletteIds.of(h).equals(ref.paletteId()))
					.findFirst().map(h -> (Holder<TrimMaterial>) h));
				consumer.accept(patternLine(material, components));
				material.ifPresent(h -> consumer.accept(CommonComponents.space().append(h.value().description())));
			}
			case PaletteSource.Colors colors -> {
				consumer.accept(patternLine(Optional.empty(), components));
				consumer.accept(CommonComponents.space().append(Component.translatable(TUNED_KEY).withStyle(ChatFormatting.GRAY)));
			}
		}
		TrimTooltip.details(consumer, flag, Optional.of(palette), style, glow, styleParams,
			TrimTooltip.share(this, components), moreMaterials);
	}

	private Component patternLine(Optional<Holder<TrimMaterial>> material, DataComponentHolder components) {
		Component name = switch (pattern) {
			case PatternSource.Vanilla v -> material.map(v.pattern().value()::copyWithStyle).orElseGet(() -> v.pattern().value().description());
			case PatternSource.Design d -> {
				// A hidden drawing keeps its name to itself too: names are the player's own text.
				Optional<String> given = TrimResolver.hidden(d, components.get(DataComponents.CUSTOM_DATA)) ? Optional.empty() : d.design().name();
				Component title = given.<Component>map(Component::literal).orElseGet(() -> Component.translatable(DESIGN_KEY));
				yield material.<Component>map(m -> title.copy().withStyle(m.value().description().getStyle())).orElse(title);
			}
		};
		return CommonComponents.space().append(name);
	}

	/** The heaviest resolvable material (ties: first key). */
	private static Optional<Holder<TrimMaterial>> largest(
			DustComposition composition, Optional<? extends HolderLookup.RegistryLookup<TrimMaterial>> registry) {
		if (registry.isEmpty()) {
			return Optional.empty();
		}
		Optional<Holder<TrimMaterial>> best = Optional.empty();
		int bestWeight = 0;
		for (Map.Entry<ResourceKey<TrimMaterial>, Integer> e : composition.weights().entrySet()) {
			Optional<Holder<TrimMaterial>> holder = registry.get().get(e.getKey()).map(h -> (Holder<TrimMaterial>) h);
			if (holder.isPresent() && e.getValue() > bestWeight) {
				best = holder;
				bestWeight = e.getValue();
			}
		}
		return best;
	}
}
