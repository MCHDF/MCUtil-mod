package io.github.mchdf.mcutil.client.fx;

import com.mojang.renderpearl.api.GpuFormat;
import org.jspecify.annotations.Nullable;

/** The textures the engine draws into, as large as the game's picture. They exist only while effects are played and a little longer. */
final class Targets {
	private static final int BLOOMS = 5;
	final int width;
	final int height;
	final Target worldDepth;
	final Target light;
	final Target picture;
	final Target[] bloom = new Target[BLOOMS];
	private @Nullable Target kept;
	private @Nullable Target apart;
	private @Nullable Target packDepth;

	Targets(int width, int height) {
		this.width = width;
		this.height = height;
		worldDepth = Target.of("world depth", GpuFormat.D32_FLOAT, width, height);
		light = Target.of("light", Target.HDR, width, height);
		picture = Target.of("picture", Target.HDR, width, height);
		for (int i = 0; i < BLOOMS; i++) {
			bloom[i] = Target.of("bloom " + i, Target.HDR, Math.max(2, width >> i + 1), Math.max(2, height >> i + 1));
		}
	}

	/** The picture from before a tear; only one effect needs it. */
	Target kept() {
		if (kept == null) {
			kept = Target.of("kept picture", GpuFormat.RGBA8_UNORM, width, height);
		}
		return kept;
	}

	/** The light of whatever does not belong to a {@link Realm}, while that wants it for itself. */
	Target apart() {
		if (apart == null) {
			apart = Target.of("light apart", Target.HDR, width, height);
		}
		return apart;
	}

	/** The world's depth as a shader pack has left it. */
	Target packDepth() {
		if (packDepth == null) {
			packDepth = Target.of("shader pack's depth", GpuFormat.D32_FLOAT, width, height);
		}
		return packDepth;
	}

	void close() {
		worldDepth.close();
		light.close();
		picture.close();
		for (Target target : bloom) {
			target.close();
		}
		for (Target target : new Target[] {kept, apart, packDepth}) {
			if (target != null) {
				target.close();
			}
		}
	}
}
