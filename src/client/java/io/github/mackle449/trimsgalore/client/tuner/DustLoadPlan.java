package io.github.mackle449.trimsgalore.client.tuner;

import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import java.util.Optional;
import net.minecraft.resources.Identifier;

/**
 * What loading a saved dust into the Dust Tuner changes (pure): the palette (empty = unchanged), the style, glow and the
 * Advanced params. Blend (colored dust) = the palette of its composition, style and glow; Colors (tuned dust) = its
 * palette, style, glow and its params; None (special dust, no composition) = style and glow only, palette unchanged
 * (params only ever come with tuned colors).
 *
 * @param palette {@code Blend} or {@code Colors} to load the palette from; empty leaves the tuner's colors alone
 */
public record DustLoadPlan(Optional<PaletteSource> palette, Optional<Identifier> style, boolean glow, Optional<StyleParams> params) {
	public static DustLoadPlan of(PaletteSource source, Optional<Identifier> style, boolean glow, Optional<StyleParams> params) {
		return switch (source) {
			case PaletteSource.Colors c -> new DustLoadPlan(Optional.of(c), style, glow, params);
			case PaletteSource.Blend b -> new DustLoadPlan(Optional.of(b), style, glow, Optional.empty());
			default -> new DustLoadPlan(Optional.empty(), style, glow, Optional.empty());
		};
	}

	/** A journal entry saves no params, so a tuned entry loads its palette, style and glow. */
	public static DustLoadPlan of(JournalEntry entry) {
		return of(entry.palette(), entry.style(), entry.glow(), Optional.empty());
	}
}
