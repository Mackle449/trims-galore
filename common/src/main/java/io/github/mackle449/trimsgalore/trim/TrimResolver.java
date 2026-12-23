package io.github.mackle449.trimsgalore.trim;

import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;

public final class TrimResolver {
	private TrimResolver() {
	}

	/** Our component wins; otherwise vanilla {@code minecraft:trim} becomes a {@link PaletteSource.Ref}. */
	public static Optional<ResolvedTrim> resolve(ItemStack stack) {
		TrimsGaloreTrim ours = stack.get(TrimsGaloreComponents.TRIM.get());
		if (ours != null) {
			return Optional.of(new ResolvedTrim(ours.pattern(), ours.palette(), ours.style(),
				ours.glow() && TrimsGaloreConfig.syncedAllowGlow(), ours.styleParams()));
		}
		ArmorTrim vanilla = stack.get(DataComponents.TRIM);
		if (vanilla != null) {
			return Optional.of(new ResolvedTrim(
				new PatternSource.Vanilla(vanilla.pattern()),
				new PaletteSource.Ref(vanilla.material().value().paletteId()),
				Optional.empty()));
		}
		return Optional.empty();
	}
}
