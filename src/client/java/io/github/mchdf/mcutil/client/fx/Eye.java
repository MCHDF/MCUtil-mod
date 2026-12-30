package io.github.mchdf.mcutil.client.fx;

import io.github.mchdf.mcutil.client.Settings;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** What the effects do to the view itself: a slight shake, tilt and width. With 흔들림 제거 none of it happens. */
public final class Eye {
	/** Another place to see from. {@code alone}: the player's body and hand stay behind. */
	record Elsewhere(Vec3 at, double yaw, double pitch, boolean alone) {
	}

	/** How much of the tilt and width an effect asks for is shown. */
	private static final double SWAY = .2;
	private static final double WIDER = .3;
	private static double shake;
	private static double fov;
	private static double roll;
	/** What was left of the last effect's width and tilt when it ended; it goes back by itself. */
	private static double fovLeft;
	private static double rollLeft;
	private static double tunnel;
	private static @Nullable Elsewhere elsewhere;

	private Eye() {
	}

	static void shake(double strength) {
		shake = Math.max(shake, strength);
	}

	/** Begins a new picture, {@code dt} seconds after the last. */
	static void begin(double dt) {
		shake = Math.max(0, shake - dt * 2.6);
		double keep = Math.exp(-dt * 5);
		fovLeft *= keep;
		rollLeft *= keep;
		fov = fovLeft;
		roll = rollLeft;
		elsewhere = null;
	}

	static void add(Scene scene) {
		fov += scene.fov - 70;
		roll += scene.roll;
		if (scene.elsewhere != null) {
			elsewhere = scene.elsewhere;
		}
	}

	/** Takes over what an effect leaves behind when it ends. */
	static void inherit(Scene scene) {
		fovLeft += scene.fov - 70;
		rollLeft += scene.roll;
	}

	static void reset() {
		shake = fov = roll = fovLeft = rollLeft = tunnel = 0;
		elsewhere = null;
	}

	/** How far the edges close in, moving on by {@code dt} towards what is wanted now. */
	static double tunnel(boolean rushing, double dt) {
		tunnel = Maths.lerp(tunnel, rushing && Settings.calm() ? 1 : 0, Math.min(1, dt * 12));
		return tunnel < .001 ? 0 : tunnel * .97;
	}

	/** How much wider than usual the view is. */
	public static float width() {
		return Settings.calm() ? 1 : (float) (1 + Maths.clamp(fov, -40, 60) * WIDER / 70);
	}

	/** Where the camera is put instead of its usual place, if anywhere. */
	public static @Nullable Vec3 place() {
		return elsewhere == null ? null : elsewhere.at;
	}

	/** Whether the eyes have left the body, so that it is seen where it stands and the hand is not. */
	public static boolean alone() {
		return elsewhere != null && elsewhere.alone;
	}

	/** Turns the camera from where it looks to where it is to look. */
	public static boolean turn(Quaternionf rotation, double now) {
		if (elsewhere != null) {
			rotation.rotationYXZ((float) -elsewhere.yaw, (float) elsewhere.pitch, 0);
		}
		double strength = Math.pow(Math.min(1, shake), 2) * .018;
		if (Settings.calm() || strength == 0 && roll == 0) {
			return elsewhere != null;
		}
		rotation.rotateY((float) (-jig(now, 1) * strength * .5));
		rotation.rotateX((float) (jig(now, 2) * strength * .5));
		rotation.rotateZ((float) (roll * SWAY + jig(now, 3) * strength * .2));
		return true;
	}

	private static double jig(double now, int axis) {
		return Math.sin(now * 61 + axis * 2.1) + Math.sin(now * 43 + axis * 5.7);
	}
}
