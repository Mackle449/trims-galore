package io.github.mackle449.trimsgalore.trim;

import com.mojang.serialization.Codec;
import io.github.mackle449.trimsgalore.TrimsGalore;

/** What we store on stacks ({@link StackData}); their tooltip lines are {@link TrimTooltips}. */
public final class TrimsGaloreComponents {
	public static final StackData<TrimsGaloreTrim> TRIM = data("trim", TrimsGaloreTrim.CODEC);

	/** What a trimming dust is made of; see {@link DustComposition}. */
	public static final StackData<DustComposition> DUST = data("dust", DustComposition.CODEC);

	/** A trimming dust's style (one per dust); see {@link TrimStyle}. */
	public static final StackData<TrimStyleComponent> STYLE = data("style", TrimStyleComponent.CODEC);

	/** Dust made at the Dust Tuner: its own colors and style params; see {@link TunedDust}. */
	public static final StackData<TunedDust> TUNED = data("tuned", TunedDust.CODEC);

	/** A player-drawn trim design; on a written trim template. See {@link TrimDesign}. */
	public static final StackData<TrimDesign> DESIGN = data("design", TrimDesign.CODEC);

	private TrimsGaloreComponents() {
	}

	private static <T> StackData<T> data(String path, Codec<T> codec) {
		return new StackData<>(TrimsGalore.id(path).toString(), codec);
	}
}
