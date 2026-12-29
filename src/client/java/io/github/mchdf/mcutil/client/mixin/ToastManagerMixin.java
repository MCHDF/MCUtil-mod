package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.mchdf.mcutil.client.info.InfoHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;

/** Lets toasts come in below the dungeon's map instead of over it. */
@Mixin(ToastManager.class)
abstract class ToastManagerMixin {
	@WrapMethod(method = "extractRenderState")
	private void mcutil$belowMap(GuiGraphicsExtractor graphics, Operation<Void> original) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(0, InfoHud.toastDrop(graphics.guiHeight()));
		original.call(graphics);
		graphics.pose().popMatrix();
	}
}
