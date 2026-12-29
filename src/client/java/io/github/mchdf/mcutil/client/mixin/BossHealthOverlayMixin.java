package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.mchdf.mcutil.client.boss.BossHud;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lets a dungeon boss darken the world as its vanilla bar would, which players with the mod are not sent. */
@Mixin(BossHealthOverlay.class)
abstract class BossHealthOverlayMixin {
	@ModifyReturnValue(method = "shouldDarkenScreen", at = @At("RETURN"))
	private boolean mcutil$darken(boolean dark) {
		return dark || BossHud.darkens();
	}
}
