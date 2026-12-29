package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.mchdf.mcutil.client.relic.Reins;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Gives the mouse to a relic that wants it instead of the player's eyes; see {@link Reins}. */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	/** What {@code Entity.turn} makes of the numbers it is given. */
	@Unique
	private static final double DEGREES = .15;

	@WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void mcutil$turn(LocalPlayer player, double x, double y, Operation<Void> original) {
		Reins reins = Reins.held();
		if (reins == null) {
			original.call(player, x, y);
		} else {
			reins.turn(x * DEGREES, y * DEGREES);
		}
	}
}
