package io.github.mackle449.trimsgalore.knowledge;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * The knowledge gate: what level a craft, smithing result or block needs, and the refusal feedback (action bar
 * "Needs knowledge N" plus a soft fail sound). Levels come from {@link KnowledgeLevels}; missing = 0 = ungated.
 */
public final class KnowledgeGate {
	public static final Identifier TRIMMING_STATION = TrimsGalore.id("trimming_station");
	/** Reserved for the Dust Tuner (not built yet). */
	public static final Identifier DUST_TUNER = TrimsGalore.id("dust_tuner");

	/** At most one refusal message + sound per player per this many ticks. */
	private static final int REFUSAL_COOLDOWN_TICKS = 20;
	private static final Map<UUID, Long> LAST_REFUSAL = new ConcurrentHashMap<>();

	private KnowledgeGate() {
	}

	/** Level a style needs (0 if none). */
	public static int styleLevel(Optional<Holder<TrimStyle>> style) {
		return style.flatMap(Holder::unwrapKey).map(ResourceKey::identifier)
			.map(id -> KnowledgeLevels.current().style(id)).orElse(0);
	}

	/** Level for dust: its style, glow and (no composition) special. */
	public static int dustLevel(ItemStack dust) {
		KnowledgeLevels levels = KnowledgeLevels.current();
		TrimStyleComponent style = dust.get(TrimsGaloreComponents.STYLE);
		int needed = 0;
		if (style != null) {
			needed = styleLevel(style.style());
			if (style.glow()) {
				needed = Math.max(needed, levels.glowLevel());
			}
		}
		if (dust.get(TrimsGaloreComponents.DUST) == null && dust.get(TrimsGaloreComponents.TUNED) == null
				&& style != null && style.style().isPresent()) {
			needed = Math.max(needed, levels.specialLevel());
		}
		return needed;
	}

	/** Level for a trim a smithing recipe applied: its style, glow and (palette None) special. */
	public static int trimLevel(TrimsGaloreTrim trim) {
		KnowledgeLevels levels = KnowledgeLevels.current();
		int needed = styleLevel(trim.style());
		if (trim.glow()) {
			needed = Math.max(needed, levels.glowLevel());
		}
		if (trim.palette() instanceof PaletteSource.None) {
			needed = Math.max(needed, levels.specialLevel());
		}
		return needed;
	}

	/** Level a crafting recipe's result needs: the recipe's own level, and a dust result's style/glow/special. */
	public static int craftLevel(Identifier recipeId, ItemStack result) {
		int needed = KnowledgeLevels.current().recipe(recipeId);
		return result.is(TrimsGaloreItems.TRIMMING_DUST) ? Math.max(needed, dustLevel(result)) : needed;
	}

	/** Level a smithing result needs: the recipe's own level, and its trim's style/glow/special. */
	public static int smithingLevel(RecipeHolder<?> holder, ItemStack result) {
		int needed = KnowledgeLevels.current().recipe(holder.id().identifier());
		TrimsGaloreTrim trim = result.get(TrimsGaloreComponents.TRIM);
		if (trim != null) { // any recipe that writes a trimsgalore:trim (dust trims, designs) is checked for style/glow/special
			needed = Math.max(needed, trimLevel(trim));
		}
		return needed;
	}

	/** True if {@code player} may use something needing {@code needed}; else shows the refusal and returns false. */
	public static boolean allow(ServerPlayer player, int needed) {
		if (Knowledge.has(player, needed)) {
			return true;
		}
		long now = player.level().getGameTime();
		Long last = LAST_REFUSAL.get(player.getUUID());
		if (last != null && now - last >= 0 && now - last < REFUSAL_COOLDOWN_TICKS) {
			return false; // recipe-book fills, shift-click loops and onTake recompute the result many times
		}
		LAST_REFUSAL.put(player.getUUID(), now);
		player.sendOverlayMessage(Component.translatable("trimsgalore.knowledge.needed", needed));
		player.connection.send(new ClientboundSoundPacket(Holder.direct(SoundEvents.DISPENSER_FAIL), SoundSource.PLAYERS,
			player.getX(), player.getY(), player.getZ(), 0.5F, 0.8F, player.getRandom().nextLong()));
		return false;
	}

	/** A block or feature gated by {@code trimsgalore:knowledge_levels} {@code features}. */
	public static boolean allowFeature(ServerPlayer player, Identifier feature) {
		return allow(player, KnowledgeLevels.current().feature(feature));
	}

	/**
	 * The level a crafting recipe's result needs. Only our recipes can have a gated result style, so only they are
	 * assembled here (a second assemble: the vanilla one happens after the wrapped call, and the mixin's capture point
	 * has no result yet; hooking assemble instead would lose the recipe id).
	 */
	private static int requiredCraftLevel(RecipeHolder<?> holder, CraftingInput input) {
		Identifier id = holder.id().identifier();
		ItemStack result = ItemStack.EMPTY;
		if (TrimsGalore.MOD_ID.equals(id.getNamespace()) && holder.value() instanceof CraftingRecipe recipe) {
			result = recipe.assemble(input);
		}
		return craftLevel(id, result);
	}

	/** Crafters have no player, so they craft only ungated recipes: false if the recipe or its dust result needs any level. */
	public static boolean crafterMayCraft(RecipeHolder<?> holder, CraftingInput input) {
		return requiredCraftLevel(holder, input) <= 0;
	}

	/** Whether {@code player} may craft {@code holder}'s result from {@code input} (the result slot stays empty if not). */
	public static boolean allowCraft(ServerPlayer player, RecipeHolder<?> holder, CraftingInput input) {
		return allow(player, requiredCraftLevel(holder, input));
	}

	/** Forgets a player's refusal cooldown (on disconnect). */
	public static void forget(ServerPlayer player) {
		LAST_REFUSAL.remove(player.getUUID());
	}

	/**
	 * After a smithing menu computed its result: if the player may not make it, empty the slot and tell the owning
	 * client (it computed the result itself and would otherwise keep showing it). Server side only.
	 */
	public static void gateSmithing(AbstractContainerMenu menu, Player player, ResultContainer results, int resultSlot) {
		if (!(player instanceof ServerPlayer server)) {
			return;
		}
		ItemStack result = results.getItem(0);
		RecipeHolder<?> holder = results.getRecipeUsed();
		if (result.isEmpty() || holder == null || allow(server, smithingLevel(holder, result))) {
			return;
		}
		results.setItem(0, ItemStack.EMPTY);
		results.setRecipeUsed(null); // a denied recipe must never be awarded
		menu.setRemoteSlot(resultSlot, ItemStack.EMPTY);
		server.connection.send(new ClientboundContainerSetSlotPacket(menu.containerId, menu.incrementStateId(), resultSlot, ItemStack.EMPTY));
	}
}
