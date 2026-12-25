package io.github.mackle449.trimsgalore.trim;

import net.minecraft.core.RegistryAccess;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;

public final class TrimResolver {
	/** Stack tag key of a preview stack's mark. */
	static final String PREVIEW_KEY = "trimsgalore:preview";
	/** This run's random token, so no real item can carry it. */
	static final String PREVIEW = UUID.randomUUID().toString();
	/** The client option showDrawnTrims, pushed by the client config (server code never changes it). */
	private static volatile boolean showDrawnTrims = true;

	private TrimResolver() {
	}

	public static void setShowDrawnTrims(boolean show) {
		showDrawnTrims = show;
	}

	/** Marks a client-built preview of the player's own work: its drawing shows even with the player option off. */
	public static void markPreview(ItemStack stack) {
		stack.getOrCreateTag().putString(PREVIEW_KEY, PREVIEW);
	}

	/** True if a drawn trim is not to be shown on a stack with this tag; the server's switch hides previews too. */
	static boolean hidden(PatternSource pattern, CompoundTag tag) {
		return pattern instanceof PatternSource.Design
			&& (!TrimsGaloreConfig.syncedAllowDrawnTrims()
				|| !showDrawnTrims && (tag == null || !PREVIEW.equals(tag.getString(PREVIEW_KEY))));
	}

	/** True if the stack's drawn trim is switched off: draw plain armor, not a {@code minecraft:trim} under it. */
	public static boolean hidden(ItemStack stack) {
		TrimsGaloreTrim ours = TrimsGaloreComponents.TRIM.get(stack);
		return ours != null && hidden(ours.pattern(), stack.getTag());
	}

	/**
	 * Our component wins; otherwise vanilla {@code minecraft:trim} becomes a {@link PaletteSource.Ref}. A hidden drawn
	 * trim gives empty even over a vanilla one: callers then draw plain armor.
	 */
	public static Optional<ResolvedTrim> resolve(ItemStack stack) {
		TrimsGaloreTrim ours = TrimsGaloreComponents.TRIM.get(stack);
		if (ours != null) {
			if (hidden(ours.pattern(), stack.getTag())) {
				return Optional.empty();
			}
			return Optional.of(new ResolvedTrim(ours.pattern(), ours.palette(), ours.style(),
				ours.glow() && TrimsGaloreConfig.syncedAllowGlow(), ours.styleParams()));
		}
		RegistryAccess registries = RegistryView.current();
		ArmorTrim vanilla = registries == null ? null : ArmorTrim.getTrim(registries, stack).orElse(null);
		if (vanilla != null) {
			return Optional.of(new ResolvedTrim(
				new PatternSource.Vanilla(vanilla.pattern()),
				new PaletteSource.Ref(PaletteIds.of(vanilla.material())),
				Optional.empty()));
		}
		return Optional.empty();
	}
}
