package io.github.mackle449.trimsgalore.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public class AllItemsTrimGameTests {
	@GameTest
	public void designWithDustThatIsAMaterialKeepsColorsAndStyle(GameTestHelper helper) {
		AllItemsTrim.designWithDustThatIsAMaterial(helper, Knows.player(helper));
	}

	@GameTest
	public void additiveThatIsAMaterialStillStyles(GameTestHelper helper) {
		AllItemsTrim.additiveThatIsAMaterial(helper);
	}
}
