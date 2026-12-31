package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Eye;
import io.github.mchdf.mcutil.client.fx.Stage;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives the effects their moments: before the camera moves, and after the hand but before the HUD. The hand stays away while the player sees from elsewhere. */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Inject(method = "update", at = @At("HEAD"))
	private void mcutil$step(CallbackInfo info) {
		Effects.step();
	}

	@WrapOperation(method = "renderLevel", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"))
	private GpuBufferSlice mcutil$projection(ProjectionMatrixBuffer buffer, Matrix4f matrix, Operation<GpuBufferSlice> original) {
		Effects.projection(matrix);
		Stage.projection(matrix);
		return original.call(buffer, matrix);
	}

	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void mcutil$hideHand(CallbackInfo info) {
		if (Eye.alone()) {
			info.cancel();
		}
	}

	@Inject(method = "applyPostEffects", at = @At("HEAD"))
	private void mcutil$finish(CallbackInfo info) {
		Stage.finish();
		Effects.finish();
	}
}
