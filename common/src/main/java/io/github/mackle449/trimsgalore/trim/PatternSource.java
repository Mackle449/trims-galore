package io.github.mackle449.trimsgalore.trim;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.world.item.armortrim.TrimPattern;

/** Where a trim's shape comes from: a vanilla/datapack pattern, or a player-drawn design. */
public sealed interface PatternSource {
	/** A registered {@link TrimPattern}. Wire id 0. */
	record Vanilla(Holder<TrimPattern> pattern) implements PatternSource {
		@Override
		public int wireId() {
			return VANILLA_ID;
		}
	}

	/** A drawn design (for armor: the part for that piece's slot). Wire id 1. */
	record Design(TrimDesign design) implements PatternSource {
		@Override
		public int wireId() {
			return DESIGN_ID;
		}
	}

	/** Stable wire ids; never reorder or reuse (like {@link PaletteSource}). */
	int VANILLA_ID = 0;
	int DESIGN_ID = 1;

	int wireId();

	/**
	 * A bare pattern id (what every save before designs holds) is {@link Vanilla} and is also how Vanilla is written,
	 * so those saves are unchanged; a design is {@code {"design": {..}}}.
	 */
	Codec<PatternSource> CODEC = Codec.either(TrimPattern.CODEC, TrimDesign.CODEC.fieldOf("design").codec()).xmap(
		either -> either.map(Vanilla::new, Design::new),
		source -> {
			if (source instanceof Vanilla v) {
				return Either.left(v.pattern());
			} else if (source instanceof Design d) {
				return Either.right(d.design());
			}
			throw new IllegalStateException("Unknown pattern source " + source);
		});
}
