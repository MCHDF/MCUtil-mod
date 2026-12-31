package io.github.mchdf.mcutil.client.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Stage;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the {@link Effects} and the {@link Stage} draw right before the world's blocks and right after them, in the same pass as the game. */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	@Inject(method = "executeSolid", at = @At("HEAD"))
	private void mcutil$beforeBlocks(ChunkSectionsToRender blocks, FeatureRenderDispatcher.PreparedFrame features, RenderPass pass, CallbackInfo info) {
		Effects.before(pass);
		Stage.before(pass);
	}

	@Inject(method = "executeSolid", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;executeSolid(Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
	private void mcutil$afterBlocks(ChunkSectionsToRender blocks, FeatureRenderDispatcher.PreparedFrame features, RenderPass pass, CallbackInfo info) {
		Stage.after(pass);
	}
}
