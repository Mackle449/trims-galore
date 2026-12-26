package io.github.mackle449.trimsgalore.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class DevSceneCaptureTest {
	@Test
	void thePropertyCountsOnlyInDevelopment() {
		assertEquals("shots", DevSceneCapture.requestedDir(true, "shots"));
		assertNull(DevSceneCapture.requestedDir(false, "shots"));
		assertNull(DevSceneCapture.requestedDir(true, null));
	}
}
