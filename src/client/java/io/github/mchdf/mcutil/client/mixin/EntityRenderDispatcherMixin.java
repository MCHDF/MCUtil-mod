package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.mchdf.mcutil.client.fx.Unseen;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Leaves out the mob whose eyes the player sees through; see {@link Unseen}. */
@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
	@ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
	private boolean mcutil$leaveOut(boolean shown, Entity entity, Frustum culler, double camX, double camY, double camZ, float partialTicks) {
		return shown && !Unseen.hides(entity.getId());
	}
}
