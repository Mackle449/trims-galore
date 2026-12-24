package io.github.mackle449.trimsgalore.mixin;

import com.mojang.datafixers.DSL;
import com.mojang.datafixers.Typed;
import java.util.function.Function;
import net.minecraft.util.datafix.fixes.GameRuleRegistryFix;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Why: old worlds store every game rule as a string; Minecraft's upgrade converts only its own, so ours failed to parse
 * and reset to off. No API adds a rule to that fix.
 */
@Mixin(GameRuleRegistryFix.class)
public class GameRuleRegistryFixMixin {
	// Turns our old string game rule into the boolean the new format reads; no API extends this data fix.
	@ModifyArg(method = "makeRule", index = 2, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/util/datafix/fixes/GameRuleRegistryFix;fixTypeEverywhereTyped(Ljava/lang/String;Lcom/mojang/datafixers/types/Type;Ljava/util/function/Function;)Lcom/mojang/datafixers/TypeRewriteRule;"))
	private Function<Typed<?>, Typed<?>> trimsgalore$easierRecipes(Function<Typed<?>, Typed<?>> vanilla) {
		return vanilla.andThen(level -> level.update(DSL.remainderFinder(), data -> data.update("game_rules",
			rules -> rules.update("trimsgalore:easier_recipes",
				rule -> rule.createBoolean(Boolean.parseBoolean(rule.asString("false")))))));
	}
}
