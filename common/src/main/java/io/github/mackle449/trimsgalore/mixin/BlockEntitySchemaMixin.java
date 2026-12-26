package io.github.mackle449.trimsgalore.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.datafixers.DSL;
import com.mojang.datafixers.schemas.Schema;
import com.mojang.datafixers.types.templates.TypeTemplate;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.util.datafix.schemas.V1460;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Why: Minecraft's world upgrade only walks items inside block entities it knows, so the mortar's bowl stayed in the
 * old item format (a renamed or tuned dust showed its name as raw JSON). No API declares a block entity to the fixer.
 */
@Mixin(V1460.class)
public class BlockEntitySchemaMixin {
	// Tells the world upgrader the mortar holds items; no API reaches the data fixer's schemas.
	@ModifyReturnValue(method = "registerBlockEntities", at = @At("RETURN"))
	private Map<String, Supplier<TypeTemplate>> trimsgalore$mortarItems(Map<String, Supplier<TypeTemplate>> types, Schema schema) {
		schema.register(types, "trimsgalore:mortar_and_pestle",
			() -> DSL.optionalFields("Items", DSL.list(References.ITEM_STACK.in(schema))));
		return types;
	}
}
