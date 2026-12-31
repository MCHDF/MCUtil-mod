package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.mchdf.mcutil.client.weapon.Shine;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Lets {@link Shine} run over dungeon weapons instead of the game's glint. */
@Mixin(CuboidItemModelWrapper.class)
abstract class CuboidItemModelWrapperMixin {
	@ModifyExpressionValue(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hasFoil()Z"))
	private boolean mcutil$noGlint(boolean foil, @Local(argsOnly = true) ItemStackRenderState output, @Local(argsOnly = true) ItemStack item) {
		return foil && !Shine.replacesGlint(item, output);
	}

	@ModifyArg(method = "update", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;setQuads(Lnet/minecraft/client/resources/model/geometry/ItemQuads;)V"))
	private ItemQuads mcutil$shine(ItemQuads quads, @Local(argsOnly = true) ItemStackRenderState output, @Local(argsOnly = true) ItemStack item) {
		Shine shine = Shine.of(item, output);
		if (shine == null) {
			return quads;
		}
		output.setAnimated();
		output.appendModelIdentityElement(shine);
		return shine.on(quads);
	}
}
