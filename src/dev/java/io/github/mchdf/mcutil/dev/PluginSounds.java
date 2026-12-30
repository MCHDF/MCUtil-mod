package io.github.mchdf.mcutil.dev;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** The sounds the plugin plays for everybody, for the films that play its part here: {@code RelicCast.sound}. */
final class PluginSounds {
	private PluginSounds() {
	}

	static void play(Vec3 at, SoundEvent sound, double volume, double pitch) {
		Minecraft.getInstance().level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.MASTER, (float) volume, (float) pitch, false);
	}
}
