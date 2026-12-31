package io.github.mchdf.mcutil.client.entrance;

import io.github.mchdf.mcutil.client.fx.Stage;
import java.util.function.DoubleUnaryOperator;
import org.jspecify.annotations.Nullable;

/**
 * Lines let into floor, walls and ceiling, drawn by a light that runs through the room; how they look is in
 * {@code shaders/fx/ink_<boss>.fsh}. They lie only on what the scene has made of the room: where the fight puts something of
 * its own, that stays to be seen.
 */
final class Inlay {
	private final String boss;
	private final Terrain terrain;
	private final double from;
	private final double speed;
	private final double x;
	private final double z;
	private @Nullable DoubleUnaryOperator reached;

	/** @param from when the light sets out from {@code x} and {@code z}, {@code speed} blocks a second */
	Inlay(String boss, Terrain terrain, double from, double speed, double x, double z) {
		this.boss = boss;
		this.terrain = terrain;
		this.from = from;
		this.speed = speed;
		this.x = x;
		this.z = z;
	}

	/** Lets the light run unevenly: {@code reached} says how many blocks it has come at a moment. */
	Inlay runs(DoubleUnaryOperator reached) {
		this.reached = reached;
		return this;
	}

	void draw(Stage stage, Object owner, @Nullable Breach breach, double t) {
		stage.motif(boss, reached == null ? from : t - reached.applyAsDouble(t) / speed, speed, x, z);
		// What the fight has put down since is looked for twenty times a second.
		long number = t < from ? -1 : (long) (t * 20) * 1000 + (breach == null ? 0 : breach.loose(t));
		if (!stage.inkAnew(owner, number) || t < from) {
			return;
		}
		for (Face face : terrain.faces()) {
			if (!terrain.lamp(face.cell()) && terrain.ours(face.cell()) && (breach == null || !breach.open(face, t))) {
				stage.ink(face.at(), face.spot(), face.out(), face.side(), 1, face.light());
			}
		}
	}
}
