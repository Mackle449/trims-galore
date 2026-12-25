package io.github.mackle449.trimsgalore.tuner;

import io.netty.handler.codec.DecoderException;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Payload;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.Item;

/**
 * The Dust Tuner's packets, all client to server: Craft (design + count), Modify (the dust in the slot), Layout (which
 * item each bill slot takes). The client never sends a price: the server prices every design itself ({@link DustTuner}).
 */
public final class TunerPayloads {
	private TunerPayloads() {
	}

	/** Eight shades (ARGB) as sent; the server rejects any that are not opaque. */
	private static void writeShades(FriendlyByteBuf buf, List<Integer> shades) {
		buf.writeCollection(shades, FriendlyByteBuf::writeInt);
	}

	private static List<Integer> readShades(FriendlyByteBuf buf) {
		return buf.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, TrimPalette.SIZE), FriendlyByteBuf::readInt);
	}

	/** Craft {@code count} tuned dusts of the design into the output. */
	public record Craft(int containerId, List<Integer> shades, TunerSettings settings, int count) implements Payload {
		public static final Type<Craft> TYPE = new Type<>(TrimsGalore.id("tuner_craft"), Craft.class,
			buf -> new Craft(buf.readVarInt(), readShades(buf), TunerSettings.read(buf), buf.readVarInt()),
			(buf, p) -> {
				buf.writeVarInt(p.containerId());
				writeShades(buf, p.shades());
				TunerSettings.write(buf, p.settings());
				buf.writeVarInt(p.count());
			});

		@Override
		public Type<Craft> type() {
			return TYPE;
		}
	}

	/** Rewrite the dust in the dust slot with the design. */
	public record Modify(int containerId, List<Integer> shades, TunerSettings settings) implements Payload {
		public static final Type<Modify> TYPE = new Type<>(TrimsGalore.id("tuner_modify"), Modify.class,
			buf -> new Modify(buf.readVarInt(), readShades(buf), TunerSettings.read(buf)),
			(buf, p) -> {
				buf.writeVarInt(p.containerId());
				writeShades(buf, p.shades());
				TunerSettings.write(buf, p.settings());
			});

		@Override
		public Type<Modify> type() {
			return TYPE;
		}
	}

	/**
	 * The client's bill changed: the row icons in bill order, one per ingredient slot. Only where items may go; the
	 * server checks it ({@link DustTunerMenu#setLayout}) and still prices every craft itself.
	 */
	public record Layout(int containerId, List<Item> items) implements Payload {
		public static final Type<Layout> TYPE = new Type<>(TrimsGalore.id("tuner_layout"), Layout.class,
			buf -> new Layout(buf.readVarInt(), buf.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, TunerBill.MAX_ROWS),
				Layout::readItem)),
			(buf, p) -> {
				buf.writeVarInt(p.containerId());
				buf.writeCollection(p.items(), (b, item) -> b.writeId(BuiltInRegistries.ITEM, item));
			});

		/** An unknown id is refused, as on 26.3: {@code readById} would turn it into air. */
		private static Item readItem(FriendlyByteBuf buf) {
			int id = buf.readVarInt();
			return BuiltInRegistries.ITEM.getHolder(id).orElseThrow(() -> new DecoderException("Unknown item id " + id)).value();
		}

		@Override
		public Type<Layout> type() {
			return TYPE;
		}
	}
}
