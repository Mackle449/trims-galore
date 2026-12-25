package io.github.mackle449.trimsgalore.pricing;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Payload;
import java.util.List;
import net.minecraft.nbt.NbtOps;

/**
 * Server to client: the server's {@link PigmentTable} and {@link DustTuning} (incl. {@code mix_tolerance} and
 * {@code mix_lightness}) and the {@code easier_recipes} game rule, sent on join, after each reload and rule change so the Dust Tuner screen prices exactly like the server.
 */
public record PricingDataPayload(List<Pigment> pigments, DustTuning tuning, boolean easierRecipes) implements Payload {
	public static final Type<PricingDataPayload> TYPE = new Type<>(TrimsGalore.id("pricing_data"), PricingDataPayload.class,
		buf -> new PricingDataPayload(Payload.readCodec(buf, NbtOps.INSTANCE, Pigment.CODEC.listOf()),
			Payload.readCodec(buf, NbtOps.INSTANCE, DustTuning.CODEC), buf.readBoolean()),
		(buf, p) -> {
			Payload.writeCodec(buf, NbtOps.INSTANCE, Pigment.CODEC.listOf(), p.pigments());
			Payload.writeCodec(buf, NbtOps.INSTANCE, DustTuning.CODEC, p.tuning());
			buf.writeBoolean(p.easierRecipes());
		});

	public PricingDataPayload {
		pigments = List.copyOf(pigments);
	}

	/** The running server's data. */
	public static PricingDataPayload current(boolean easierRecipes) {
		return new PricingDataPayload(List.copyOf(PigmentTable.current().pigments().values()), DustTuning.current(), easierRecipes);
	}

	@Override
	public Type<PricingDataPayload> type() {
		return TYPE;
	}
}
