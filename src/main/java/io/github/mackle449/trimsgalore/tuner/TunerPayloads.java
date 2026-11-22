package io.github.mackle449.trimsgalore.tuner;

import io.github.mackle449.trimsgalore.TrimsGalore;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The Dust Tuner's packets. Client to server: Craft (design + count), Modify (the dust in the slot), Apply (the tune
 * page's target piece). The client never sends a price: the server prices every design itself ({@link DustTuner}).
 * Server to client: the adjacent containers' stock for the open menu.
 */
public final class TunerPayloads {
	private TunerPayloads() {
	}

	/** Eight shades (ARGB) as sent; the server rejects any that are not opaque. */
	static final StreamCodec<io.netty.buffer.ByteBuf, List<Integer>> SHADES = ByteBufCodecs.INT.apply(ByteBufCodecs.list(8));

	/** Craft {@code count} tuned dusts of the design into the output. */
	public record Craft(int containerId, List<Integer> shades, TunerSettings settings, int count) implements CustomPacketPayload {
		public static final Type<Craft> TYPE = new Type<>(TrimsGalore.id("tuner_craft"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Craft> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Craft::containerId,
			SHADES, Craft::shades,
			TunerSettings.STREAM_CODEC, Craft::settings,
			ByteBufCodecs.VAR_INT, Craft::count,
			Craft::new);

		@Override
		public Type<Craft> type() {
			return TYPE;
		}
	}

	/** Rewrite the dust in the dust slot with the design. */
	public record Modify(int containerId, List<Integer> shades, TunerSettings settings) implements CustomPacketPayload {
		public static final Type<Modify> TYPE = new Type<>(TrimsGalore.id("tuner_modify"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Modify> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Modify::containerId,
			SHADES, Modify::shades,
			TunerSettings.STREAM_CODEC, Modify::settings,
			Modify::new);

		@Override
		public Type<Modify> type() {
			return TYPE;
		}
	}

	/** Write style, glow and params onto the target piece (palette kept; free). */
	public record Apply(int containerId, TunerSettings settings) implements CustomPacketPayload {
		public static final Type<Apply> TYPE = new Type<>(TrimsGalore.id("tuner_apply"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Apply> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Apply::containerId,
			TunerSettings.STREAM_CODEC, Apply::settings,
			Apply::new);

		@Override
		public Type<Apply> type() {
			return TYPE;
		}
	}

	/** What the open tuner's neighbours hold. */
	public record Stock(int containerId, TunerStock stock) implements CustomPacketPayload {
		public static final Type<Stock> TYPE = new Type<>(TrimsGalore.id("tuner_stock"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Stock> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Stock::containerId,
			TunerStock.STREAM_CODEC, Stock::stock,
			Stock::new);

		@Override
		public Type<Stock> type() {
			return TYPE;
		}
	}
}
