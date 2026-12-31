package io.github.mchdf.mcutil.client.fx;

import org.joml.Vector3d;

/** The sides of some blocks that can be seen, four corners each; made by {@link Voxels}. */
public final class Mesh {
	final float[] at;
	final float[] uv;
	/** How dark the corners are where blocks meet, 1 being open. */
	final float[] shade;
	final float[] normals;
	final float[] glow;
	final int[] tints;

	Mesh(float[] at, float[] uv, float[] shade, float[] normals, float[] glow, int[] tints) {
		this.at = at;
		this.uv = uv;
		this.shade = shade;
		this.normals = normals;
		this.glow = glow;
		this.tints = tints;
	}

	public int quads() {
		return glow.length;
	}

	void normal(int quad, Vector3d to) {
		to.set(normals[quad * 3], normals[quad * 3 + 1], normals[quad * 3 + 2]);
	}

	float tint(int quad, int channel) {
		return (tints[quad] >> 16 - channel * 8 & 255) / 255f;
	}
}
