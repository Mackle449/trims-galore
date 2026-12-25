package io.github.mackle449.trimsgalore.item;

import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Trimming dust; tuned dust is named for its data (1.21.1 sets {@code item_name} on the stacks it makes). */
public class TrimmingDustItem extends Item {
	public TrimmingDustItem(Properties properties) {
		super(properties);
	}

	/** The name of a tuned dust; empty for any other. */
	public static Optional<Component> tunedName(ItemStack stack) {
		CompoundTag tag = stack.getTag(); // the raw key: a name needs no registries
		return tag != null && tag.contains(TrimsGaloreComponents.TUNED.key())
			? Optional.of(Component.translatable("item.trimsgalore.tuned_dust")) : Optional.empty();
	}

	@Override
	public Component getName(ItemStack stack) {
		return tunedName(stack).orElseGet(() -> super.getName(stack));
	}
}
