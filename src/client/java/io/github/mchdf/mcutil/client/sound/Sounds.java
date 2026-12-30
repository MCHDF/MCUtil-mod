package io.github.mchdf.mcutil.client.sound;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Plays {@link Clip}s: {@code volume} from 0 to 1, {@code pitch} from .5 to 2, 1 being the recording as it is. */
public final class Sounds {
	/** Whatever should have been heard longer ago than this is better not heard at all. */
	public static final double LATE = .15;

	private Sounds() {
	}

	/** Out of the world. How far it is heard is in {@code sounds.json}. */
	public static Voice at(Vec3 place, Clip clip, double volume, double pitch) {
		return play(new Voice(clip, SoundSource.PLAYERS, volume, pitch).from(place.x, place.y, place.z));
	}

	/** In the player's own ears. */
	public static Voice inside(Clip clip, double volume, double pitch) {
		return play(new Voice(clip, SoundSource.PLAYERS, volume, pitch).within(0));
	}

	/** Out of a window on the screen, -1 being its left edge and 1 its right one. */
	public static Voice window(double side, Clip clip, double volume, double pitch) {
		return play(new Voice(clip, SoundSource.UI, volume, pitch).within(Math.clamp(side, -1, 1) * .7));
	}

	/** Breaks off what the plugin plays of this sound. It uses the main channel, which the world itself never does. */
	public static void hushPlugin(SoundEvent sound) {
		Minecraft.getInstance().getSoundManager().stop(sound.location(), SoundSource.MASTER);
	}

	private static Voice play(Voice voice) {
		Minecraft.getInstance().getSoundManager().play(voice);
		return voice;
	}
}
