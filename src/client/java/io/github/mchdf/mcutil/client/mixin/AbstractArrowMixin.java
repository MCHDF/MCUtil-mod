package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.mchdf.mcutil.client.Session;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** In the dungeon an arrow flies without the stars of a critical one: 서리 사냥꾼 shoots such arrows, and its look is its own. */
@Mixin(AbstractArrow.class)
abstract class AbstractArrowMixin {
	@ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/arrow/AbstractArrow;isCritArrow()Z"))
	private boolean mcutil$noStars(boolean critical) {
		return critical && !Session.playing();
	}
}
