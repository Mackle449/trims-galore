package io.github.mackle449.trimsgalore.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TrimmingDustItemTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	/** The item itself can't be built in a bootstrapped test, so this checks what its {@code getName} asks. */
	@Test
	void tunedDataNamesTheDust() {
		ItemStack dust = new ItemStack(Items.STICK);
		assertEquals(Optional.empty(), TrimmingDustItem.tunedName(dust));
		dust.getOrCreateTag().put("trimsgalore:tuned", new CompoundTag());
		assertEquals(Optional.of(Component.translatable("item.trimsgalore.tuned_dust")), TrimmingDustItem.tunedName(dust));
	}
}
