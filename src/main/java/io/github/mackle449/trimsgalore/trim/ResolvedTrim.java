package io.github.mackle449.trimsgalore.trim;

import java.util.Optional;
import net.minecraft.core.Holder;

/** What render code sees: a pattern plus where its colors come from, regardless of which component held it. */
public record ResolvedTrim(PatternSource pattern, PaletteSource palette, Optional<Holder<TrimStyle>> style) {
}
