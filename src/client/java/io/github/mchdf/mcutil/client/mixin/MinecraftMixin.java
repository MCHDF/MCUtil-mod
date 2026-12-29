package io.github.mchdf.mcutil.client.mixin;

import io.github.mchdf.mcutil.client.weapon.Swings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The player's own attacks, at the moment the button goes down. */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Shadow
	public @Nullable LocalPlayer player;

	@Inject(method = "startAttack", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z"))
	private void mcutil$swing(CallbackInfoReturnable<Boolean> info) {
		Swings.begin(player);
	}
}
