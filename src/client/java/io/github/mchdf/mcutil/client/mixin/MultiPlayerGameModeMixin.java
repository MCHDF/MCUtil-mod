package io.github.mchdf.mcutil.client.mixin;

import io.github.mchdf.mcutil.client.relic.BeatingHeart;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the beating heart of every attack before the server hears of it: blows, tridents and the cannon. Daggers fly without one. */
@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeMixin {
	@Inject(method = {"attack", "piercingAttack", "releaseUsingItem"}, at = @At("HEAD"))
	private void mcutil$attack(CallbackInfo info) {
		BeatingHeart.attack();
	}
}
