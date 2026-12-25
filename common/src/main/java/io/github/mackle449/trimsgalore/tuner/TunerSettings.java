package io.github.mackle449.trimsgalore.tuner;

import io.github.mackle449.trimsgalore.platform.Payload;
import io.github.mackle449.trimsgalore.trim.RegistryView;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TunedDust;
import io.netty.handler.codec.DecoderException;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Everything but the palette that the Dust Tuner sets: style, glow and the style's advanced params. Params are
 * {@link #sanitized} against the style's declared ranges (lenient names, clamped, unknown dropped; none without a style)
 * whenever they come from outside (the client, a stack), so a tampered or stale value never reaches a stack unclamped.
 */
public record TunerSettings(Optional<Holder<TrimStyle>> style, boolean glow, Optional<StyleParams> params) {
	public static final TunerSettings NONE = new TunerSettings(Optional.empty(), false, Optional.empty());

	/** The wire form: the style by id, so {@link #read} needs {@link RegistryView#current()}. */
	public static void write(FriendlyByteBuf buf, TunerSettings settings) {
		buf.writeOptional(settings.style, (b, style) -> b.writeResourceLocation(style.unwrapKey().orElseThrow().location()));
		buf.writeBoolean(settings.glow);
		buf.writeOptional(settings.params, (b, params) -> Payload.writeCodec(b, NbtOps.INSTANCE, StyleParams.CODEC, params));
	}

	/** Throws {@link DecoderException} on an unknown style, without registries, or on params past their limits. */
	public static TunerSettings read(FriendlyByteBuf buf) {
		return new TunerSettings(buf.readOptional(b -> style(b.readResourceLocation())), buf.readBoolean(),
			buf.readOptional(b -> StyleParams.checkWire(Payload.readCodec(b, NbtOps.INSTANCE, StyleParams.CODEC))));
	}

	private static Holder<TrimStyle> style(ResourceLocation id) {
		RegistryAccess registries = RegistryView.current();
		if (registries == null) {
			throw new DecoderException("No registries to read the trim style " + id);
		}
		return registries.registryOrThrow(TrimStyle.KEY).getHolder(ResourceKey.create(TrimStyle.KEY, id))
			.orElseThrow(() -> new DecoderException("Unknown trim style " + id));
	}

	/** These settings with params made lenient and clamped to the style (empty without a style or with nothing left). */
	public TunerSettings sanitized() {
		if (style.isEmpty() || params.isEmpty()) {
			return params.isEmpty() ? this : new TunerSettings(style, glow, Optional.empty());
		}
		if (!style.get().isBound()) {
			return this;
		}
		Optional<StyleParams> clean = StyleParams.sanitize(params.map(StyleParams::lenient), style.get().value().params());
		return new TunerSettings(style, glow, clean);
	}

	/**
	 * The settings a stack carries, for loading into the tuner: a dust's style, glow and (tuned) params. Empty if the stack is no dust.
	 */
	public static Optional<TunerSettings> of(ItemStack stack) {
		TrimStyleComponent dust = TrimsGaloreComponents.STYLE.get(stack);
		TunedDust tuned = TrimsGaloreComponents.TUNED.get(stack);
		if (dust != null || tuned != null || TrimsGaloreComponents.DUST.has(stack)) {
			Optional<Holder<TrimStyle>> style = dust == null ? Optional.empty() : dust.style();
			return Optional.of(new TunerSettings(style, dust != null && dust.glow(),
				tuned == null ? Optional.empty() : tuned.params()).sanitized());
		}
		return Optional.empty();
	}
}
