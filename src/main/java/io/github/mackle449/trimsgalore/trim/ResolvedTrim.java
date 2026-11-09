package io.github.mackle449.trimsgalore.trim;

import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.equipment.trim.TrimPattern;

/** What render code sees: a pattern plus where its colors come from, regardless of which component held it. */
public record ResolvedTrim(Holder<TrimPattern> pattern, PaletteSource palette, Optional<Identifier> style) {
}
