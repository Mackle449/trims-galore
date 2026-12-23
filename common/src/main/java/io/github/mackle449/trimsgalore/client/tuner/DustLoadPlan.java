package io.github.mackle449.trimsgalore.client.tuner;

import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.util.Optional;
import net.minecraft.resources.Identifier;

/**
 * What loading a saved dust into the Dust Tuner changes (pure): the palette (empty = unchanged), the style, glow and the
 * Advanced params. Blend (colored dust) = the palette of its composition, style and glow; Colors (tuned dust) = its
 * palette, style, glow and its params; None (special dust) = style and glow, palette unchanged, plus its params if it
 * was tuned at the tuner (a plain special dust has none).
 *
 * @param palette {@code Blend} or {@code Colors} to load the palette from; empty leaves the tuner's colors alone
 */
public record DustLoadPlan(Optional<PaletteSource> palette, Optional<Identifier> style, boolean glow, Optional<StyleParams> params) {
	public static DustLoadPlan of(PaletteSource source, Optional<Identifier> style, boolean glow, Optional<StyleParams> params) {
		return switch (source) {
			case PaletteSource.Colors c -> new DustLoadPlan(Optional.of(c), style, glow, params);
			case PaletteSource.Blend b -> new DustLoadPlan(Optional.of(b), style, glow, Optional.empty());
			default -> new DustLoadPlan(Optional.empty(), style, glow, params); // special dust: params only if tuned at the tuner
		};
	}

	/** A journal entry loads its palette, style, glow and the Advanced params it kept (tuned dust). */
	public static DustLoadPlan of(JournalEntry entry) {
		return of(entry.palette(), entry.style(), entry.glow(), entry.params());
	}

	/** A pasted code's dust: as {@link #of(JournalEntry)}, except that a special one also loads the code's colors. */
	public static DustLoadPlan pasted(JournalEntry entry, TrimPalette shown) {
		DustLoadPlan plan = of(entry);
		return entry.special() ? new DustLoadPlan(Optional.of(new PaletteSource.Colors(shown)), plan.style, plan.glow, plan.params) : plan;
	}
}
