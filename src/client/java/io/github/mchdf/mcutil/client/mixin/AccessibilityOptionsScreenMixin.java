package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.mchdf.mcutil.client.Settings;
import java.util.Arrays;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Adds 흔들림 제거 to the accessibility options, next to the game's own settings against motion sickness. */
@Mixin(AccessibilityOptionsScreen.class)
abstract class AccessibilityOptionsScreenMixin {
	@ModifyReturnValue(method = "options", at = @At("RETURN"))
	private static OptionInstance<?>[] mcutil$options(OptionInstance<?>[] options) {
		OptionInstance<?>[] more = Arrays.copyOf(options, options.length + 1);
		more[options.length] = Settings.calmOption();
		return more;
	}
}
