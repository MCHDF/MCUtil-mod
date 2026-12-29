package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.mchdf.mcutil.client.relic.Reins;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps the player's hands still while a relic has the mouse and the keys; see {@link Reins}. */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	/** A bow that is drawn stays drawn, and is loosed or drawn on once the player is back. */
	@ModifyExpressionValue(method = "handleKeybinds",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z", ordinal = 0))
	private boolean mcutil$keepDrawn(boolean using) {
		return using && Reins.held() == null;
	}

	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void mcutil$attack(CallbackInfoReturnable<Boolean> info) {
		Reins reins = Reins.held();
		if (reins != null) {
			reins.attack();
			info.setReturnValue(false);
		}
	}

	@ModifyVariable(method = "continueAttack", at = @At("HEAD"), argsOnly = true)
	private boolean mcutil$leaveBlocks(boolean down) {
		return down && Reins.held() == null;
	}

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void mcutil$use(CallbackInfo info) {
		if (Reins.held() != null) {
			info.cancel();
		}
	}
}
