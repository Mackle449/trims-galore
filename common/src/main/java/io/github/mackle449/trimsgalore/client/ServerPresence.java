package io.github.mackle449.trimsgalore.client;

import io.github.mackle449.trimsgalore.journal.SaveHeldDustPayload;
import io.github.mackle449.trimsgalore.platform.ClientServices;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;

/** Client only: whether the connected server has Trims Galore. */
public final class ServerPresence {
	private ServerPresence() {
	}

	/**
	 * True in a world whose server lacks Trims Galore: send it nothing of ours and offer nothing that needs it. False in
	 * singleplayer, on servers with the mod and outside a world. Asked of the live connection, so there is nothing to reset.
	 */
	public static boolean serverLacksTrimsGalore() {
		// Any client-to-server payload of ours would do: a server with the mod declares them all.
		return lacks(Minecraft.getInstance().getConnection(), () -> ClientServices.NETWORK.serverTakes(SaveHeldDustPayload.TYPE));
	}

	static boolean lacks(Object connection, BooleanSupplier serverTakesOurs) {
		return connection != null && !serverTakesOurs.getAsBoolean();
	}
}
