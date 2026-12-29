package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.mchdf.mcutil.client.Session;
import net.minecraft.client.renderer.entity.ThrownTridentRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** No enchantment glint on a dungeon trident in the air either; it leaves a trail of its own. */
@Mixin(ThrownTridentRenderer.class)
abstract class ThrownTridentRendererMixin {
	@ModifyExpressionValue(method = "extractRenderState(Lnet/minecraft/world/entity/projectile/arrow/ThrownTrident;Lnet/minecraft/client/renderer/entity/state/ThrownTridentRenderState;F)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/arrow/ThrownTrident;isFoil()Z"))
	private boolean mcutil$noGlint(boolean foil) {
		return foil && !Session.playing();
	}
}
