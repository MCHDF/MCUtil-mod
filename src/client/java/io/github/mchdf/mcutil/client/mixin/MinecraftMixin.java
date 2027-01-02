package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.mchdf.mcutil.client.relic.Reins;
import io.github.mchdf.mcutil.client.weapon.DaggerHand;
import io.github.mchdf.mcutil.client.weapon.Swings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The player's own attacks, at the moment the button goes down. Their hands keep still while a relic has the mouse and
 * the keys; see {@link Reins}.
 */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Shadow
	public @Nullable LocalPlayer player;

	/** A trident or a cannon that is held ready stays so, and is let go or held on once the player is back. */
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

	@Inject(method = "startAttack", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z"))
	private void mcutil$swing(CallbackInfoReturnable<Boolean> info) {
		Swings.begin(player);
		DaggerHand.swing();
	}

	@ModifyVariable(method = "continueAttack", at = @At("HEAD"), argsOnly = true)
	private boolean mcutil$leaveBlocks(boolean down) {
		return down && Reins.held() == null;
	}

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void mcutil$use(CallbackInfo info) {
		if (Reins.held() != null) {
			info.cancel();
		} else {
			DaggerHand.use();
		}
	}
}
