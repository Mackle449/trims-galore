package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Split from {@link StyleRendererTest} until item trims are ported (B3). */
class ItemTrimVariantTest {
	@Test
	void itemQuadVariantsFollowTheLook() {
		assertEquals(ItemTrimQuads.Variant.PLAIN, ItemTrimQuads.Variant.of(StyleRenderer.Look.NONE));
		assertEquals(new ItemTrimQuads.Variant(false, 15), ItemTrimQuads.Variant.of(StyleRenderer.look(Optional.empty(), true)));
	}
}
