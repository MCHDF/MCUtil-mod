package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Poses;
import io.github.mchdf.mcutil.client.weapon.Marks;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Leaves the game's flames away from a mob that a weapon has set on fire, because the weapon's own burn on it, lets effects
 * pose a mob, see {@link Poses}, and lights whoever stands in another place, see {@link Effects#shines}.
 */
@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;displayFireAnimation()Z"))
	private boolean mcutil$ownFire(boolean burning, @Local(argsOnly = true) Entity entity) {
		return burning && !Marks.burning(entity.getId());
	}

	/** A shader pack asks only how much light falls on somebody, not how bright the game makes that. */
	@ModifyReturnValue(method = "getPackedLightCoords", at = @At("RETURN"))
	private int mcutil$elsewhere(int light) {
		return Effects.lightOn(light);
	}

	/** Only now have the renderers of the single mobs written down what their own state holds. */
	@Inject(method = "createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;finalizeRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;)V"))
	private void mcutil$pose(Entity entity, float partial, CallbackInfoReturnable<EntityRenderState> info, @Local EntityRenderState state) {
		if (state instanceof LivingEntityRenderState living) {
			Poses.note(entity.getId(), living);
		}
	}
}
