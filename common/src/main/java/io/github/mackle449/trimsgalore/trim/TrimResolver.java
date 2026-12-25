package io.github.mackle449.trimsgalore.trim;

import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.component.CustomData;

public final class TrimResolver {
	/** CUSTOM_DATA of a preview stack: this run's random token, so no real item can carry it. */
	static final CustomData PREVIEW = preview();
	/** The client option showDrawnTrims, pushed by the client config (server code never changes it). */
	private static volatile boolean showDrawnTrims = true;

	private TrimResolver() {
	}

	private static CustomData preview() {
		CompoundTag tag = new CompoundTag();
		tag.putString("trimsgalore:preview", UUID.randomUUID().toString());
		return CustomData.of(tag);
	}

	public static void setShowDrawnTrims(boolean show) {
		showDrawnTrims = show;
	}

	/** Marks a client-built preview of the player's own work: its drawing shows even with the player option off. */
	public static void markPreview(ItemStack stack) {
		stack.set(DataComponents.CUSTOM_DATA, PREVIEW);
	}

	/** True if a drawn trim is not to be shown on a stack with this CUSTOM_DATA; the server's switch hides previews too. */
	static boolean hidden(PatternSource pattern, CustomData data) {
		return pattern instanceof PatternSource.Design
			&& (!TrimsGaloreConfig.syncedAllowDrawnTrims() || !showDrawnTrims && !PREVIEW.equals(data));
	}

	/** True if the stack's drawn trim is switched off: draw plain armor, not a {@code minecraft:trim} under it. */
	public static boolean hidden(ItemStack stack) {
		TrimsGaloreTrim ours = stack.get(TrimsGaloreComponents.TRIM.get());
		return ours != null && hidden(ours.pattern(), stack.get(DataComponents.CUSTOM_DATA));
	}

	/**
	 * Our component wins; otherwise vanilla {@code minecraft:trim} becomes a {@link PaletteSource.Ref}. A hidden drawn
	 * trim gives empty even over a vanilla one: callers then draw plain armor.
	 */
	public static Optional<ResolvedTrim> resolve(ItemStack stack) {
		TrimsGaloreTrim ours = stack.get(TrimsGaloreComponents.TRIM.get());
		if (ours != null) {
			if (hidden(ours.pattern(), stack.get(DataComponents.CUSTOM_DATA))) {
				return Optional.empty();
			}
			return Optional.of(new ResolvedTrim(ours.pattern(), ours.palette(), ours.style(),
				ours.glow() && TrimsGaloreConfig.syncedAllowGlow(), ours.styleParams()));
		}
		ArmorTrim vanilla = stack.get(DataComponents.TRIM);
		if (vanilla != null) {
			return Optional.of(new ResolvedTrim(
				new PatternSource.Vanilla(vanilla.pattern()),
				new PaletteSource.Ref(PaletteIds.of(vanilla.material())),
				Optional.empty()));
		}
		return Optional.empty();
	}
}
