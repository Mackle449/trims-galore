package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.trim.RegistryView;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;

/** Vanilla's trim on a stack: NBT on 1.20.1, read and written by vanilla's own methods. */
final class VanillaTrim {
	private VanillaTrim() {
	}

	static void set(ItemStack stack, ArmorTrim trim) {
		if (!ArmorTrim.setTrim(RegistryView.current(), stack, trim)) {
			throw new AssertionError("vanilla refused a trim on " + stack);
		}
	}

	static ArmorTrim get(ItemStack stack) {
		return ArmorTrim.getTrim(RegistryView.current(), stack).orElse(null);
	}

	/** The tag is there, readable or not: what 1.21.1's {@code has} of the component tells. */
	static boolean has(ItemStack stack) {
		return stack.getTag() != null && stack.getTag().contains(ArmorTrim.TAG_TRIM_ID);
	}
}
