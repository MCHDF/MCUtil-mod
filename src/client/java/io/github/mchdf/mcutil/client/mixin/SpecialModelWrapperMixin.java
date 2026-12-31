package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.mchdf.mcutil.client.weapon.Shine;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.SpecialModelWrapper;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Lets {@link Shine} run over a dungeon trident in the hand instead of the game's glint. */
@Mixin(SpecialModelWrapper.class)
abstract class SpecialModelWrapperMixin {
	@ModifyExpressionValue(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hasFoil()Z"))
	private boolean mcutil$noGlint(boolean foil, @Local(argsOnly = true) ItemStackRenderState output, @Local(argsOnly = true) ItemStack item) {
		return foil && !Shine.replacesGlint(item, output);
	}

	@ModifyArg(method = "update", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;setupSpecialModel(Lnet/minecraft/client/renderer/special/SpecialModelRenderer;Ljava/lang/Object;)V"))
	private SpecialModelRenderer<?> mcutil$shine(SpecialModelRenderer<?> renderer, @Local(argsOnly = true) ItemStackRenderState output,
			@Local(argsOnly = true) ItemStack item) {
		Shine shine = renderer instanceof TridentSpecialRendererAccessor ? Shine.of(item, output) : null;
		if (shine == null) {
			return renderer;
		}
		output.setAnimated();
		output.appendModelIdentityElement(shine);
		return shine.on(((TridentSpecialRendererAccessor) renderer).getModel());
	}
}
