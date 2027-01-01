package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.gui.FullScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Hides the HUD behind a {@link FullScreen} the way F1 does, which leaves the subtitles; and leaves the edges alone where the world's light is not. */
@Mixin(Hud.class)
abstract class HudMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@ModifyExpressionValue(method = "extractRenderState",
			at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/client/gui/Hud;isHidden:Z"))
	private boolean mcutil$hide(boolean hidden) {
		return hidden || minecraft.gui.screen() instanceof FullScreen;
	}

	@ModifyExpressionValue(method = "extractVignette",
			at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/client/gui/Hud;vignetteBrightness:F"))
	private float mcutil$edges(float dark) {
		return dark * (1 - Effects.shines());
	}
}
