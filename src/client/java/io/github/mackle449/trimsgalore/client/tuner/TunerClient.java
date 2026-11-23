package io.github.mackle449.trimsgalore.client.tuner;

import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.client.render.SpecialPresets;
import io.github.mackle449.trimsgalore.pricing.DustTuning;
import io.github.mackle449.trimsgalore.pricing.PigmentTable;
import io.github.mackle449.trimsgalore.pricing.PricingDataPayload;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.tuner.DustTuners;
import io.github.mackle449.trimsgalore.tuner.TunerPayloads;
import io.github.mackle449.trimsgalore.tuner.TunerStock;
import java.util.Optional;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.Holder;

/** Client side of the Dust Tuner: its screen, the synced pricing data and the open menu's adjacent stock. */
public final class TunerClient {
	private static volatile int stockContainer = -1;
	private static volatile TunerStock stock = TunerStock.NONE;

	private TunerClient() {
	}

	public static void register() {
		MenuScreens.register(DustTuners.MENU, DustTunerScreen::new);
		ClientPlayNetworking.registerGlobalReceiver(PricingDataPayload.TYPE, (payload, context) -> {
			PigmentTable.setSynced(PigmentTable.of(payload.pigments()));
			DustTuning.setSynced(payload.tuning());
		});
		ClientPlayNetworking.registerGlobalReceiver(TunerPayloads.Stock.TYPE, (payload, context) -> {
			stockContainer = payload.containerId();
			stock = payload.stock();
		});
	}

	/** The last stock the server sent for menu {@code containerId} (none yet: no container). */
	public static TunerStock stock(int containerId) {
		return stockContainer == containerId ? stock : TunerStock.NONE;
	}

	/** Test hook: pretends the server sent {@code s} for {@code containerId}. */
	public static void setStock(int containerId, TunerStock s) {
		stockContainer = containerId;
		stock = s;
	}

	/** The colors a palette source shows (client: palettes are resource-pack PNGs); empty if unreadable. */
	public static Optional<TrimPalette> colors(PaletteSource source, Optional<Holder<TrimStyle>> style) {
		return switch (source) {
			case PaletteSource.Colors c -> Optional.of(c.palette());
			case PaletteSource.Blend b -> BlendPaletteResolver.resolve(b.composition(), Optional.empty());
			case PaletteSource.Ref r -> BlendPaletteResolver.palette(r.paletteId());
			case PaletteSource.None n -> SpecialPresets.palette(n, style);
		};
	}
}
