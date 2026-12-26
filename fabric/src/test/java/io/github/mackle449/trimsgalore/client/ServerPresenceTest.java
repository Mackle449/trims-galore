package io.github.mackle449.trimsgalore.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.Test;

class ServerPresenceTest {
	@Test
	void lacksOnlyInAWorldWhoseServerDoesNotTakeOurPayloads() {
		// Outside a world (also after a disconnect) the loader's channel query must not even run: Fabric's throws there.
		assertFalse(ServerPresence.lacks(null, () -> fail("asked without a connection")));
		assertFalse(ServerPresence.lacks(new Object(), () -> true));
		assertTrue(ServerPresence.lacks(new Object(), () -> false));
	}
}
