package io.github.mchdf.mcutil.client.mixin;

import io.github.mchdf.mcutil.client.fx.Effects;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Takes the light of the world away from everybody who stands in another place ({@link Effects#shines}). */
@Mixin(LightmapRenderStateExtractor.class)
abstract class LightmapRenderStateExtractorMixin {
	@Inject(method = "extract", at = @At("TAIL"))
	private void mcutil$elsewhere(LightmapRenderState state, float partial, CallbackInfo info) {
		float shines = Effects.shines();
		if (shines > 0) {
			state.ambientColor = new Vector3f(state.ambientColor).lerp(LightmapRenderStateExtractor.WHITE, shines);
			state.darknessEffectScale *= 1 - shines;
			state.bossOverlayWorldDarkening *= 1 - shines;
		}
	}
}
