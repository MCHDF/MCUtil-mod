package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import io.github.mchdf.mcutil.MCUtil;
import io.github.mchdf.mcutil.client.ShaderPack;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * What is drawn into the world together with its blocks, so that everything else, from bodies to particles, stands before it:
 * lines let into floor, walls and ceiling (the ink), and rooms whose walls have broken open, with all that lies beyond.
 *
 * <p>Nothing of the world is taken away for that. Before the game draws its blocks, what lies beyond is painted where a hole
 * is, and then a lid is laid over it that has no colour, only a depth: just before the wall. So the wall behind it is not
 * drawn, while whatever stands in the room is. The ink comes after the blocks.
 *
 * <p>Everything here is counted in blocks from a place in the room, {@code x} to the {@code right} and {@code z}
 * {@code ahead}. Somebody fills it once a picture, between {@link #open} and {@link #close}; what stands still, the ink on
 * the walls and the holes, is kept until it changes.
 */
public final class Stage {
	/** Seconds after which the memory is given back. */
	private static final double REST = 20;
	/** How far a lid lies before the wall, and how far ink. */
	private static final double LID = .004;
	private static final double INK = .006;
	private static final int SIZE = size();
	private static final Stage STAGE = new Stage();
	private static @Nullable Matrix4f projection;

	private final Batch holes = new Batch(Pipelines.INK_FLOATS);
	private final Batch ink = new Batch(Pipelines.INK_FLOATS);
	private final Batch glimmer = new Batch(Pipelines.INK_FLOATS);
	private final Batch looseInk = new Batch(Pipelines.INK_FLOATS);
	private final Batch loose = new Batch(Pipelines.FAR_FLOATS);
	private final Batch rim = new Batch(Pipelines.FAR_FLOATS);
	private final Vertices vertices = new Vertices();
	private final Vector3d corner = new Vector3d();
	private @Nullable MappableRingBuffer uniforms;
	private GpuBufferSlice[] slices;
	private @Nullable Object owner;
	private long inked;
	private long holed;
	private @Nullable Scenery scenery;
	private @Nullable String motif;
	private @Nullable String beyond;
	private boolean ready;
	private boolean waiting;
	private boolean broken;
	private long used;
	// The room and the moment, as the shaders know them.
	private final Matrix4f clip = new Matrix4f();
	private Vec3 eye = Vec3.ZERO;
	private final float[] room = new float[4];
	private final float[] state = new float[4];
	private final float[] front = new float[4];
	private final float[] cues = new float[8];
	private double time;
	// Only while a shader pack draws the world. Its depth, as it is and so that something can be compared with it.
	private @Nullable Target packDepth;
	private @Nullable Target depth;
	private @Nullable Target far;
	private @Nullable Target farDepth;

	private Stage() {
	}

	private static int size() {
		return new Std140SizeCalculator().putMat4f().putVec4().putVec4().putVec4().putVec4().putVec4().putVec4().get();
	}

	// ---- for whoever fills it, while the game gathers what it draws ----

	/** Begins a new picture around {@code spot}; null if nothing can be drawn. */
	public static @Nullable Stage open(CameraRenderState camera, Vec3 spot, Direction right, Direction ahead) {
		return projection == null || STAGE.broken ? null : STAGE.begin(camera, spot, right, ahead);
	}

	private Stage begin(CameraRenderState camera, Vec3 spot, Direction right, Direction ahead) {
		for (Batch batch : new Batch[] {glimmer, looseInk, loose}) {
			batch.clear();
		}
		scenery = null;
		motif = beyond = null;
		Vec3 off = spot.subtract(camera.pos);
		Matrix4d turned = new Matrix4d(right.getStepX(), 0, right.getStepZ(), 0, 0, 1, 0, 0, ahead.getStepX(), 0, ahead.getStepZ(), 0, off.x, off.y, off.z, 1);
		Matrix4d seen = new Matrix4d(projection).mul(new Matrix4d(camera.viewRotationMatrix)).mul(turned);
		clip.set(seen);
		eye = eye(seen);
		return this;
	}

	/**
	 * Where all lines of sight meet, taken from the matrix, so that the bobbing of the view is in it. The camera's own place will not do: the
	 * sky is painted onto the holes in the walls, and would sway with them at every step instead of keeping as still as what is far away.
	 */
	private static Vec3 eye(Matrix4d clip) {
		Vector3d at = new Matrix3d(clip.m00(), clip.m01(), clip.m03(), clip.m10(), clip.m11(), clip.m13(), clip.m20(), clip.m21(), clip.m23()).invert()
				.transform(new Vector3d(-clip.m30(), -clip.m31(), -clip.m33()));
		return new Vec3(at.x, at.y, at.z);
	}

	/** Where the camera is, with the bobbing of the view. */
	public Vec3 eye() {
		return eye;
	}

	/** The inner sides of the walls, and the height of the ceiling. */
	public void room(double left, double back, double right, double front, double top) {
		room[0] = (float) left;
		room[1] = (float) back;
		room[2] = (float) right;
		room[3] = (float) front;
		state[0] = (float) top;
	}

	/** How much of it all is there, how far the room has opened, and eight numbers whose meaning the shaders of a scene know. */
	public void moment(double t, double there, double open, boolean calm, double[] cues) {
		time = t;
		state[1] = (float) there;
		state[2] = (float) open;
		state[3] = calm ? 1 : 0;
		for (int i = 0; i < this.cues.length; i++) {
			this.cues[i] = i < cues.length ? (float) cues[i] : 0;
		}
	}

	/**
	 * Whether the ink on what still stands has to be put down again. It stays from picture to picture as long as the same
	 * {@code owner} comes with the same number.
	 */
	public boolean inkAnew(Object owner, long number) {
		own(owner);
		if (number == inked) {
			return false;
		}
		inked = number;
		ink.clear();
		return true;
	}

	/** The same for the holes and what is seen in their rims. */
	public boolean holesAnew(Object owner, long number) {
		own(owner);
		if (number == holed) {
			return false;
		}
		holed = number;
		holes.clear();
		rim.clear();
		return true;
	}

	private void own(Object owner) {
		if (owner != this.owner) {
			this.owner = owner;
			inked = holed = Long.MIN_VALUE;
			ink.clear();
			holes.clear();
			rim.clear();
		}
	}

	/** What the ink looks like, and how it spreads: from {@code x} and {@code z}, beginning at {@code from}, so many blocks a second. */
	public void motif(String motif, double from, double speed, double x, double z) {
		this.motif = motif;
		front[0] = (float) from;
		front[1] = (float) speed;
		front[2] = (float) x;
		front[3] = (float) z;
	}

	/** What lies beyond the holes: the sky of this name, and what is built there. */
	public void beyond(String beyond, @Nullable Scenery scenery) {
		this.beyond = beyond;
		this.scenery = scenery;
	}

	/**
	 * Ink on one block's side that still stands. {@code at} has the four corners, {@code spot} where they are on the surface,
	 * {@code out} the direction it looks into; {@code kind} says which surface it is, and {@code light} where the light on it
	 * is in the game's own table of light.
	 */
	public void ink(double[] at, double[] spot, Vec3 out, double kind, double fade, double[] light) {
		surface(ink, at, spot, out, INK, kind, fade, light);
	}

	/** Cracks, and the air in a hole: like {@link #ink}, but new in every picture. */
	public void glimmer(double[] at, double[] spot, Vec3 out, double kind, double fade, double[] light) {
		surface(glimmer, at, spot, out, INK, kind, fade, light);
	}

	/** A hole, just as large as one block's side. */
	public void hole(double[] at, double[] spot, Vec3 out, double kind) {
		surface(holes, at, spot, out, LID, kind, 1, null);
	}

	private static void surface(Batch to, double[] at, double[] spot, Vec3 out, double before, double kind, double fade, double @Nullable [] light) {
		if (!to.room()) {
			return;
		}
		for (int i = 0; i < 4; i++) {
			to.put(at[i * 3] + out.x * before).put(at[i * 3 + 1] + out.y * before).put(at[i * 3 + 2] + out.z * before).put(spot[i * 2]).put(spot[i * 2 + 1])
					.put(kind).put(fade).put(light == null ? 0 : light[0]).put(light == null ? 0 : light[1]);
		}
	}

	/** Ink on something that has broken loose; {@code m} says where it is by now. */
	public void ink(Matrix4d m, double[] at, double[] spot, Vec3 out, double kind, double fade, double[] light) {
		if (!looseInk.room()) {
			return;
		}
		for (int i = 0; i < 4; i++) {
			m.transformPosition(at[i * 3] + out.x * INK, at[i * 3 + 1] + out.y * INK, at[i * 3 + 2] + out.z * INK, corner);
			looseInk.put(corner.x).put(corner.y).put(corner.z).put(spot[i * 2]).put(spot[i * 2 + 1]).put(kind).put(fade).put(light[0]).put(light[1]);
		}
	}

	/**
	 * Blocks that move, beyond the walls or on their way there. {@code indoors} says how much of the light on them is still that
	 * of the room, which is at {@code light} in the game's table; the rest is the light of {@code look}. {@code gone} from 0
	 * to 1 lets them fall to dust.
	 */
	public void blocks(Mesh mesh, Matrix4d m, Look look, double indoors, double[] light, double gone) {
		if (gone < 1) {
			fill(loose, mesh, m, look, indoors, light, gone);
		}
	}

	/** Blocks in the rim of a hole, which stay as long as the holes do. */
	public void rim(Mesh mesh, Matrix4d m, Look look, double indoors, double[] light) {
		fill(rim, mesh, m, look, indoors, light, 0);
	}

	private static void fill(Batch to, Mesh mesh, Matrix4d m, Look look, double indoors, double[] light, double gone) {
		Vector3d n = new Vector3d();
		Vector3f lit = new Vector3f();
		for (int q = 0; q < mesh.quads(); q++) {
			if (!to.room()) {
				return;
			}
			mesh.normal(q, n);
			m.transformDirection(n).normalize();
			look.on(n, lit).mul((float) (1 - indoors));
			float glow = mesh.glow[q];
			float red = mesh.tint(q, 0);
			float green = mesh.tint(q, 1);
			float blue = mesh.tint(q, 2);
			double shade = indoors * Look.shade(n) * (1 - Math.min(1, glow));
			for (int i = q * 4; i < q * 4 + 4; i++) {
				double x = mesh.at[i * 3];
				double y = mesh.at[i * 3 + 1];
				double z = mesh.at[i * 3 + 2];
				float ao = mesh.shade[i];
				to.put(m.m00() * x + m.m10() * y + m.m20() * z + m.m30()).put(m.m01() * x + m.m11() * y + m.m21() * z + m.m31())
						.put(m.m02() * x + m.m12() * y + m.m22() * z + m.m32()).put(mesh.uv[i * 2]).put(mesh.uv[i * 2 + 1])
						.put(Math.max(lit.x * ao, glow) * red).put(Math.max(lit.y * ao, glow) * green).put(Math.max(lit.z * ao, glow) * blue).put(glow)
						.put(shade * ao).put(light[0]).put(light[1]).put(gone);
			}
		}
	}

	/** Brings it to the graphics card, to be drawn in this picture. */
	public void close() {
		if (holes.vertices() + ink.vertices() + glimmer.vertices() == 0 || !compiled()) {
			return;
		}
		if (uniforms == null) {
			uniforms = new MappableRingBuffer(() -> "Stage uniforms", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, SIZE);
		}
		try (GpuBufferSlice.MappedView view = uniforms.currentBuffer().map(false, true)) {
			Std140Builder out = Std140Builder.intoBuffer(view.data());
			out.putMat4f(clip).putVec4((float) eye.x, (float) eye.y, (float) eye.z, (float) time);
			for (float[] four : new float[][] {room, state, front}) {
				out.putVec4(four[0], four[1], four[2], four[3]);
			}
			out.putVec4(cues[0], cues[1], cues[2], cues[3]).putVec4(cues[4], cues[5], cues[6], cues[7]);
		}
		slices = vertices.upload(holes, loose, looseInk, ink, glimmer, rim);
		int most = 0;
		for (Batch batch : new Batch[] {holes, loose, looseInk, ink, glimmer, rim}) {
			most = Math.max(most, batch.vertices());
		}
		if (scenery != null) {
			most = Math.max(most, scenery.upload());
		}
		// Grown now, because no buffer can be made while the game draws.
		RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(Math.max(6, most / 4 * 6));
		ready = true;
		waiting = ShaderPack.inUse();
		used = System.nanoTime();
	}

	// ---- for the game, once a picture, in this order ----

	/** The level's projection for this picture, with its bobbing. */
	public static void projection(Matrix4f matrix) {
		projection = new Matrix4f(matrix);
	}

	/** Right before the game draws the world's blocks. */
	public static void before(RenderPass pass) {
		if (STAGE.ready && !STAGE.waiting && STAGE.holes.vertices() > 0) {
			STAGE.beyond(pass);
			STAGE.start(pass, Pipelines.LID);
			STAGE.quads(pass, STAGE.holes, 0);
		}
	}

	/** Right after them, before anything else. */
	public static void after(RenderPass pass) {
		if (STAGE.ready && !STAGE.waiting) {
			STAGE.standing(pass);
		}
	}

	/** Once the world is drawn: the game clears its depth for the hand soon. */
	public static void worldDrawn() {
		if (STAGE.ready && STAGE.waiting) {
			STAGE.keepDepth(Minecraft.getInstance().gameRenderer.mainRenderTarget());
		}
	}

	/** After the hand, before the HUD. */
	public static void finish() {
		if (STAGE.ready) {
			if (STAGE.waiting) {
				STAGE.late(Minecraft.getInstance().gameRenderer.mainRenderTarget());
			}
			STAGE.uniforms.rotate();
			STAGE.vertices.rotate();
			STAGE.ready = false;
		} else if (STAGE.depth != null && System.nanoTime() - STAGE.used > REST * 1e9) {
			STAGE.rest();
		}
	}

	/** Tries again after a failure, because the resources were loaded anew. */
	static void reload() {
		STAGE.broken = false;
		STAGE.owner = null;
	}

	// ---- how it is drawn ----

	private void beyond(RenderPass pass) {
		start(pass, Pipelines.SKIES.get(beyond));
		quads(pass, holes, 0);
		if (loose.vertices() + rim.vertices() > 0 || scenery != null && scenery.vertices() > 0) {
			start(pass, Pipelines.FARS.get(beyond));
			pass.setUniform("Blocks", Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView(),
					RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST, true));
			lightmap(pass);
			if (scenery != null && scenery.vertices() > 0) {
				quads(pass, scenery.vertices(), scenery.slice());
			}
			quads(pass, rim, 5);
			quads(pass, loose, 1);
		}
		ink(pass, looseInk, 2);
	}

	private void standing(RenderPass pass) {
		ink(pass, ink, 3);
		ink(pass, glimmer, 4);
	}

	private void ink(RenderPass pass, Batch batch, int slice) {
		if (motif != null && batch.vertices() > 0) {
			start(pass, Pipelines.INKS.get(motif));
			lightmap(pass);
			quads(pass, batch, slice);
		}
	}

	private void keepDepth(RenderTarget main) {
		if (depth == null || depth.texture().getWidth(0) != main.width || depth.texture().getHeight(0) != main.height) {
			rest();
			packDepth = Target.of("stage's shader pack's depth", GpuFormat.D32_FLOAT, main.width, main.height);
			depth = Target.of("stage depth", GpuFormat.D32_FLOAT, main.width, main.height);
			far = Target.of("beyond", GpuFormat.RGBA8_UNORM, main.width, main.height);
			farDepth = Target.of("beyond depth", GpuFormat.D32_FLOAT, main.width, main.height);
		}
		RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(main.getDepthTexture(), packDepth.texture(), 0, 0, 0, 0, 0, main.width, main.height);
	}

	/** Under a shader pack: what lies beyond goes into a picture of its own, and that through the holes over the finished world. */
	private void late(RenderTarget main) {
		if (depth == null) {
			return;
		}
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		Renderer.loosen(encoder, main, packDepth, depth);
		if (holes.vertices() > 0) {
			try (RenderPass pass = encoder.createRenderPass(() -> "Beyond", far.view(), Optional.of(new Vector4f(0, 0, 0, 0)), farDepth.view(), OptionalDouble.of(0))) {
				beyond(pass);
			}
			try (RenderPass pass = encoder.createRenderPass(() -> "Windows", main.getColorTextureView(), Optional.empty())) {
				start(pass, Pipelines.WINDOW);
				pass.setUniform("Beyond", far.view(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
				pass.setUniform("WorldDepth", depth.view(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
				quads(pass, holes, 0);
			}
		}
		if (ink.vertices() + glimmer.vertices() > 0) {
			try (RenderPass pass = encoder.createRenderPass(() -> "Ink", main.getColorTextureView(), Optional.empty(), depth.view(), OptionalDouble.empty())) {
				standing(pass);
			}
		}
	}

	private void rest() {
		for (Target target : new Target[] {packDepth, depth, far, farDepth}) {
			if (target != null) {
				target.close();
			}
		}
		packDepth = depth = far = farDepth = null;
	}

	private void start(RenderPass pass, RenderPipeline pipeline) {
		pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
		pass.setUniform(Pipelines.STAGE, uniforms.currentBuffer());
	}

	private static void lightmap(RenderPass pass) {
		pass.setUniform("Lightmap", Minecraft.getInstance().gameRenderer.levelLightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
	}

	private void quads(RenderPass pass, Batch batch, int slice) {
		quads(pass, batch.vertices(), slices[slice]);
	}

	private static void quads(RenderPass pass, int vertices, @Nullable GpuBufferSlice slice) {
		int indices = vertices / 4 * 6;
		if (indices > 0) {
			RenderSystem.AutoStorageIndexBuffer order = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
			pass.setVertexBuffer(0, slice);
			pass.setIndexBuffer(order.getBuffer(), order.type());
			pass.drawIndexed(indices, 1, 0, 0, 0);
		}
	}

	private boolean compiled() {
		for (RenderPipeline pipeline : new RenderPipeline[] {Pipelines.LID, Pipelines.WINDOW, Pipelines.FARTHEST, motif == null ? null : Pipelines.INKS.get(motif),
				beyond == null ? null : Pipelines.SKIES.get(beyond), beyond == null ? null : Pipelines.FARS.get(beyond)}) {
			if (pipeline != null && RenderSystem.getCompiledPipelineNullable(pipeline) == null) {
				MCUtil.LOGGER.error("A boss's room stays as it is, because {} does not work", pipeline.getLocation());
				broken = true;
				return false;
			}
		}
		return true;
	}
}
