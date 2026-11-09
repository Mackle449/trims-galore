package io.github.mackle449.trimsgalore.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public class TrimsGaloreGameTests {
	@GameTest
	public void emptyStructure(GameTestHelper helper) {
		helper.succeed();
	}
}
