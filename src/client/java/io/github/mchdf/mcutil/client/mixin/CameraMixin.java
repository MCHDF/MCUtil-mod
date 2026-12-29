package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.mchdf.mcutil.client.fx.Eye;
import io.github.mchdf.mcutil.client.gui.Hud;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the effects shake, tilt and widen the view; see {@link Eye}. */
@Mixin(Camera.class)
abstract class CameraMixin {
	@Shadow
	@Final
	private static Vector3fc FORWARDS;
	@Shadow
	@Final
	private static Vector3fc UP;
	@Shadow
	@Final
	private static Vector3fc LEFT;
	@Shadow
	@Final
	private Quaternionf rotation;
	@Shadow
	@Final
	private Vector3f forwards;
	@Shadow
	@Final
	private Vector3f up;
	@Shadow
	@Final
	private Vector3f left;
	@Shadow
	private int matrixPropertiesDirty;

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void mcutil$turn(CallbackInfo info) {
		Vec3 place = Eye.place();
		if (place != null) {
			setPosition(place);
		}
		if (Eye.turn(rotation, Hud.now())) {
			FORWARDS.rotate(rotation, forwards);
			UP.rotate(rotation, up);
			LEFT.rotate(rotation, left);
			matrixPropertiesDirty |= 3;
		}
	}

	/** Away from their own eyes the player sees their own body. */
	@ModifyReturnValue(method = "isDetached", at = @At("RETURN"))
	private boolean mcutil$leaveBody(boolean detached) {
		return detached || Eye.place() != null;
	}

	@ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
	private float mcutil$widen(float fov) {
		return fov * Eye.width();
	}
}
