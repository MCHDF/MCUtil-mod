package io.github.mchdf.mcutil.client.fx;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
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

	/** The same without the sides that show their backs to everywhere between {@code low} and {@code high}, once it stands at {@code where}. */
	public Mesh seen(Matrix4d where, Vec3 low, Vec3 high) {
		Vector3d n = new Vector3d();
		Vector3d p = new Vector3d();
		int[] kept = new int[quads()];
		int count = 0;
		for (int q = 0; q < quads(); q++) {
			normal(q, n);
			where.transformDirection(n);
			where.transformPosition(at[q * 12], at[q * 12 + 1], at[q * 12 + 2], p);
			double before = Math.max(n.x * (low.x - p.x), n.x * (high.x - p.x)) + Math.max(n.y * (low.y - p.y), n.y * (high.y - p.y)) + Math.max(n.z * (low.z - p.z), n.z * (high.z - p.z));
			if (before > 0) {
				kept[count++] = q;
			}
		}
		Mesh seen = new Mesh(new float[count * 12], new float[count * 8], new float[count * 4], new float[count * 3], new float[count], new int[count]);
		for (int i = 0; i < count; i++) {
			int q = kept[i];
			System.arraycopy(at, q * 12, seen.at, i * 12, 12);
			System.arraycopy(uv, q * 8, seen.uv, i * 8, 8);
			System.arraycopy(shade, q * 4, seen.shade, i * 4, 4);
			System.arraycopy(normals, q * 3, seen.normals, i * 3, 3);
			seen.glow[i] = glow[q];
			seen.tints[i] = tints[q];
		}
		return seen;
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
