package io.github.mackle449.trimsgalore.trim;

import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Unit;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.tuner.TunerSettings;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/**
 * v0.1.0 saved a gem dust as "a style, no composition, no palette", and its trim or journal entry with the palette
 * {@code {"type":"none"}}. Everything here turns that into the plain form as it is read: the style's {@code gem_dust}
 * palette and params, the old data's own params on top. Nothing else knows the old form.
 */
public final class LegacyGemDust {
	private static final ResourceLocation DUST_ITEM = TrimsGalore.id("trimming_dust");
	/** What an old trim of a style without {@code gem_dust} draws with, as it did before. */
	private static final ResourceLocation GRAY_REF = ResourceLocation.withDefaultNamespace("trim_base");
	private static final TrimPalette GRAY = TrimPalette.of(
		0xFFE0E0E0, 0xFFC0C0C0, 0xFFA0A0A0, 0xFF808080, 0xFF606060, 0xFF404040, 0xFF202020, 0xFF000000);

	private static final Codec<Unit> NONE = Codec.STRING.fieldOf("type").codec().comapFlatMap(
		type -> type.equals("none") ? DataResult.success(Unit.INSTANCE) : DataResult.error(() -> "not the old empty palette"),
		unit -> "none");

	/** A stored palette that may be the old {@code {"type":"none"}} (then empty). */
	public static final Codec<Optional<PaletteSource>> PALETTE = Codec.either(NONE, PaletteSource.CODEC).xmap(
		e -> e.map(none -> Optional.empty(), Optional::of),
		p -> p.<Either<Unit, PaletteSource>>map(Either::right).orElseGet(() -> Either.left(Unit.INSTANCE)));

	private LegacyGemDust() {
	}

	/** A decoded trim; an old palette-less one takes its style's gem dust, else the gray it had. */
	static TrimsGaloreTrim trim(PatternSource pattern, Optional<PaletteSource> palette, Optional<Holder<TrimStyle>> style, boolean glow,
			Optional<StyleParams> params) {
		if (palette.isPresent()) {
			return new TrimsGaloreTrim(pattern, palette.get(), style, glow, params);
		}
		return gemDust(style)
			.map(gem -> new TrimsGaloreTrim(pattern, new PaletteSource.Colors(gem.palette()), style, glow, merged(gem.params(), params)))
			.orElseGet(() -> new TrimsGaloreTrim(pattern, new PaletteSource.Ref(GRAY_REF), style, glow, params));
	}

	/** A journal entry decoded without a palette (null): its style's gem dust, else gray. The entry is never dropped. */
	public static JournalEntry entry(DynamicOps<?> ops, JournalEntry old) {
		Optional<TrimStyle.GemDust> gem = ops instanceof RegistryOps<?> registries
			? registries.getter(TrimStyle.KEY).flatMap(styles -> old.style().flatMap(id -> styles.get(ResourceKey.create(TrimStyle.KEY, id))))
				.flatMap(style -> style.value().gemDust())
			: Optional.empty();
		return new JournalEntry(old.name(), new PaletteSource.Colors(gem.map(TrimStyle.GemDust::palette).orElse(GRAY)), old.style(), old.glow(),
			old.parts(), old.additive(), gem.map(g -> merged(g.params(), old.params())).orElse(old.params()));
	}

	/** Called as every stack is built: an old gem dust gets exactly what the Dust Tuner would write for it. */
	public static void stack(Holder<Item> item, PatchedDataComponentMap components) {
		if (!item.is(DUST_ITEM)) {
			return;
		}
		TrimStyleComponent dust = components.get(TrimsGaloreComponents.STYLE.get());
		if (dust == null || components.has(TrimsGaloreComponents.DUST.get())) {
			return;
		}
		TunedDust tuned = components.get(TrimsGaloreComponents.TUNED.get());
		if (tuned != null && tuned.palette().isPresent()) {
			return;
		}
		gemDust(dust.style()).ifPresent(gem -> {
			Optional<StyleParams> params = new TunerSettings(dust.style(), dust.glow(),
				merged(gem.params(), tuned == null ? Optional.empty() : tuned.params())).sanitized().params();
			components.set(TrimsGaloreComponents.TUNED.get(), new TunedDust(gem.palette(), params));
			components.set(DataComponents.ITEM_NAME, Component.translatable("item.trimsgalore.tuned_dust"));
		});
	}

	private static Optional<TrimStyle.GemDust> gemDust(Optional<Holder<TrimStyle>> style) {
		return style.filter(Holder::isBound).flatMap(s -> s.value().gemDust());
	}

	/** The gem dust's params with the old data's own on top. */
	private static Optional<StyleParams> merged(Optional<StyleParams> gem, Optional<StyleParams> own) {
		if (own.isEmpty()) {
			return gem;
		}
		Map<String, StyleParams.Value> out = new TreeMap<>(gem.map(StyleParams::values).orElse(Map.of()));
		out.putAll(own.get().values());
		return Optional.of(new StyleParams(out));
	}
}
