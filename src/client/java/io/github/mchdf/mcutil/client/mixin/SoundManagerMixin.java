package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.mchdf.mcutil.client.sound.Sounds;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;

/** Leaves out what the plugin plays where the mod has a sound of its own. */
@Mixin(SoundManager.class)
abstract class SoundManagerMixin {
	@WrapMethod(method = "play")
	private SoundEngine.PlayResult mcutil$play(SoundInstance sound, Operation<SoundEngine.PlayResult> original) {
		return Sounds.replaced(sound) ? SoundEngine.PlayResult.NOT_STARTED : original.call(sound);
	}
}
