package io.github.mchdf.mcutil.client.fx;

import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** How this picture sees the world. */
final class Sight {
	/** The design's eye: 70 degrees from top to bottom. */
	private static final double DESIGN = Math.tan(35 * Maths.RAD);
	final CameraRenderState camera;
	final Vec3 at;
	final Vec3 right;
	final Vec3 up;
	final Vec3 forward;
	final Matrix4f projection;
	final Matrix4f viewProj;
	final double aspect;
	/** The cotangent of half the field of view. */
	final double focus;
	/** How much wider the player likes to see than the design; things held before the eye are moved outwards by it. */
	final double widening;

	/**
	 * @param projection the level's projection with its bobbing
	 * @param fov the player's own field of view, without what effects do to it
	 */
	Sight(CameraRenderState camera, Matrix4f projection, double fov) {
		this.camera = camera;
		this.projection = projection;
		at = camera.pos;
		right = new Vec3(camera.orientation.transform(new Vector3f(1, 0, 0)));
		up = new Vec3(camera.orientation.transform(new Vector3f(0, 1, 0)));
		forward = new Vec3(camera.orientation.transform(new Vector3f(0, 0, -1)));
		viewProj = new Matrix4f(projection).mul(camera.viewRotationMatrix);
		focus = camera.projectionMatrix.m11();
		aspect = focus / camera.projectionMatrix.m00();
		widening = Math.tan(fov * Maths.RAD / 2) / DESIGN;
	}

	/** Where a place is on the screen: x and y from the middle, y upwards, the screen being 1 high; z how far away. */
	Vec3 spot(Vec3 p) {
		Vector4f q = viewProj.transform(new Vector4f((float) (p.x - at.x), (float) (p.y - at.y), (float) (p.z - at.z), 1));
		return new Vec3(q.x / q.w / 2 * aspect, q.y / q.w / 2, q.w);
	}
}
