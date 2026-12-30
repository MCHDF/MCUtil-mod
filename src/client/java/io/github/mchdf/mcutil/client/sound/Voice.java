package io.github.mchdf.mcutil.client.sound;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** A {@link Clip} that is playing. */
public final class Voice extends AbstractTickableSoundInstance {
	private static final double TICKS = 20;
	private static final float FADING = 4;

	private final float firstPitch;
	private double lastPitch;
	private double gliding;
	private int age;
	private float fading;

	Voice(Clip clip, SoundSource source, double volume, double pitch) {
		super(SoundEvent.createVariableRangeEvent(clip.id), source, SoundInstance.createUnseededRandom());
		this.volume = (float) volume;
		this.pitch = firstPitch = (float) pitch;
	}

	/** In the player's ears, wherever they are and look: -1 is on their left, 1 on their right. */
	Voice within(double side) {
		relative = true;
		attenuation = Attenuation.NONE;
		x = side;
		z = -Math.sqrt(1 - side * side);
		return this;
	}

	Voice from(double x, double y, double z) {
		this.x = x;
		this.y = y;
		this.z = z;
		return this;
	}

	/** Lets it slide to another pitch within so many seconds. */
	public Voice glide(double pitch, double seconds) {
		lastPitch = pitch;
		gliding = seconds * TICKS;
		return this;
	}

	/** Breaks it off. */
	public void hush() {
		stop();
		Minecraft.getInstance().getSoundManager().stop(this);
	}

	/** Lets it die away within a moment. */
	public void fade() {
		if (fading == 0) {
			fading = volume / FADING;
		}
	}

	@Override
	public void tick() {
		age++;
		volume -= fading;
		if (volume <= 0) {
			stop();
		}
		if (gliding > 0) {
			pitch = (float) (firstPitch * Math.pow(lastPitch / firstPitch, Math.min(1, age / gliding)));
		}
	}
}
