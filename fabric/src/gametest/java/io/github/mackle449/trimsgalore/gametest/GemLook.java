package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import io.github.mackle449.trimsgalore.tuner.DustTuner;
import io.github.mackle449.trimsgalore.tuner.TunerSettings;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.TrimPattern;

/** A style's gem dust (as the mortar makes it) and armor trimmed with it, for the client tests. */
final class GemLook {
	private GemLook() {
	}

	static ItemStack dust(Holder<TrimStyle> style) {
		TrimStyle.GemDust gem = style.value().gemDust().orElseThrow();
		return DustTuner.tunedDust(gem.palette(), new TunerSettings(Optional.of(style), false, gem.params()).sanitized(), 1);
	}

	static TrimsGaloreTrim trim(Holder<TrimPattern> pattern, Holder<TrimStyle> style) {
		return DustTrimRecipe.dustTrim(dust(style), new PatternSource.Vanilla(pattern)).orElseThrow();
	}

	static Function<ItemStack, ItemStack> armor(Holder<TrimPattern> pattern, Holder<TrimStyle> style) {
		return stack -> {
			stack.set(TrimsGaloreComponents.TRIM.get(), trim(pattern, style));
			return stack;
		};
	}
}
