package io.github.mackle449.trimsgalore.client.tuner;

import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * What loading a saved dust into the Dust Tuner changes (pure): the palette (empty = unchanged), the style, glow and the
 * Advanced params. Blend (colored dust) = the palette of its composition, style and glow; Colors (tuned dust) = its
 * palette, style, glow and its params.
 *
 * @param palette {@code Blend} or {@code Colors} to load the palette from; empty leaves the tuner's colors alone
 */
public record DustLoadPlan(Optional<PaletteSource> palette, Optional<ResourceLocation> style, boolean glow, Optional<StyleParams> params) {
	public static DustLoadPlan of(PaletteSource source, Optional<ResourceLocation> style, boolean glow, Optional<StyleParams> params) {
		if (source instanceof PaletteSource.Colors c) {
			return new DustLoadPlan(Optional.of(c), style, glow, params);
		}
		if (source instanceof PaletteSource.Blend b) {
			return new DustLoadPlan(Optional.of(b), style, glow, Optional.empty());
		}
		return new DustLoadPlan(Optional.empty(), style, glow, params); // a Ref is never in a journal entry
	}

	/** A journal entry loads its palette, style, glow and the Advanced params it kept (tuned dust). */
	public static DustLoadPlan of(JournalEntry entry) {
		return of(entry.palette(), entry.style(), entry.glow(), entry.params());
	}
}
