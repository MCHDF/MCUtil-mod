package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.mchdf.mcutil.MCUtil;
import io.github.mchdf.mcutil.client.ShaderPack;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.jspecify.annotations.Nullable;

/**
 * Brings a {@link Frame} onto the screen in two parts. {@link #world}, once the world is drawn: solid things go into the
 * game's picture, and the world's depth is put aside, because the game clears it for the hand. {@link #finish}, once
 * the hand is drawn: the light goes into a picture of its own, blooms, is laid over the game's, and all of it is bent
 * and coloured on its way back. The HUD comes later and is never touched. Where a {@link ShaderPack} draws the world, the
 * solid things wait for the second part too: its picture is only finished in between.
 *
 * <p>A {@link Realm} goes the same way, from {@link #paint} on, and puts the picture together itself.
 */
final class Renderer {
	/** Seconds without an effect after which the memory is given back; the next blow should not have to wait for it. */
	private static final double REST = 20;
	private static final Optional<Vector4fc> CLEAR = Optional.of(new Vector4f(0, 0, 0, 0));
	private final Frame frame;
	private final Vertices vertices = new Vertices();
	private @Nullable Uniforms uniforms;
	private @Nullable Targets targets;
	private GpuBufferSlice[] slices;
	private boolean broken;
	private boolean ready;
	private boolean waiting;
	private boolean keeping;
	private double idle;
	private @Nullable Realm realm;
	/** Whether that is to be seen in this picture. */
	private boolean placed;

	Renderer(Frame frame) {
		this.frame = frame;
	}

	/** Tries again after a failure, because the resources were loaded anew. */
	void reload() {
		broken = false;
	}

	/** Says that nothing has been played for {@code dt} more seconds. */
	void idle(double dt) {
		keeping = false;
		idle += dt;
		if (idle > REST) {
			rest();
		}
	}

	/** Gives back the memory. */
	void rest() {
		if (targets != null) {
			targets.close();
			targets = null;
		}
		keeping = false;
	}

	/** Another place is to be seen from now on, or none. */
	void realm(@Nullable Realm next) {
		if (realm != null) {
			realm.close();
		}
		realm = next;
		placed = false;
	}

	float shines() {
		return realm == null ? 0 : realm.shines();
	}

	void paint(CameraRenderState camera, Matrix4f projection, RenderTarget main, boolean first) {
		if (realm != null) {
			placed = realm.paint(camera, projection, main, first);
		}
	}

	void before(RenderPass pass) {
		if (placed && !ShaderPack.inUse()) {
			realm.before(pass);
		}
	}

	void world(RenderTarget main, double time, double tunnel) {
		ready = false;
		idle = 0;
		if (broken || !compiled()) {
			return;
		}
		if (targets == null || targets.width != main.width || targets.height != main.height) {
			rest();
			targets = new Targets(main.width, main.height);
		}
		if (uniforms == null) {
			uniforms = new Uniforms();
		}
		uniforms.write(frame, main.width, main.height, time, tunnel, placed);
		slices = vertices.upload(frame.world, frame.over, frame.solids, frame.placeWorld, frame.placeOver);
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		waiting = ShaderPack.inUse();
		if (!waiting) {
			things(encoder, main, main.getDepthTextureView());
		}
		if (placed && !waiting) {
			realm.depth(encoder, main.getDepthTextureView(), targets.worldDepth.view());
		} else {
			Target to = waiting ? targets.packDepth() : targets.worldDepth;
			encoder.copyTextureToTexture(main.getDepthTexture(), to.texture(), 0, 0, 0, 0, 0, main.width, main.height);
		}
		ready = true;
	}

	void finish(RenderTarget main) {
		if (ready) {
			ready = false;
			light(main);
		}
		if (placed) {
			placed = false;
			realm.done();
		}
	}

	private void light(RenderTarget main) {
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		if (waiting) {
			if (placed) {
				realm.depth(encoder, targets.packDepth().view(), targets.worldDepth.view());
			} else {
				loosen(encoder, main, targets.packDepth(), targets.worldDepth);
			}
			things(encoder, main, targets.worldDepth.view());
		}
		if (frame.post.kept && !keeping) {
			encoder.copyTextureToTexture(main.getColorTexture(), targets.kept().texture(), 0, 0, 0, 0, 0, main.width, main.height);
		}
		keeping = frame.post.kept;
		// Under a shader pack the hand is part of the world, whose depth is no longer that of the game where a place lies over it.
		Realm.Seen seen = new Realm.Seen(uniforms.buffer(), main.getColorTextureView(), targets.worldDepth.view(),
				placed && waiting ? targets.worldDepth.view() : main.getDepthTextureView());
		boolean apart = placed && realm.apart() && frame.world.vertices() + frame.over.vertices() > 0;
		try (RenderPass pass = encoder.createRenderPass(() -> "Effect light", targets.light.view(), CLEAR)) {
			if (placed) {
				realm.light(pass, seen);
			}
			start(pass, Pipelines.LIGHT);
			depths(pass, seen);
			quads(pass, frame.placeWorld, slices[3]);
			quads(pass, frame.placeOver, slices[4]);
			if (!apart) {
				quads(pass, frame.world, slices[0]);
				quads(pass, frame.over, slices[1]);
			}
			if (placed) {
				realm.lights(pass, seen);
			}
		}
		if (apart) {
			try (RenderPass pass = encoder.createRenderPass(() -> "Effect light apart", targets.apart().view(), CLEAR)) {
				start(pass, Pipelines.LIGHT);
				depths(pass, seen);
				quads(pass, frame.world, slices[0]);
				quads(pass, frame.over, slices[1]);
			}
		}
		bloom(encoder);
		try (RenderPass pass = encoder.createRenderPass(() -> "Effect merge", targets.picture.view(), Optional.empty())) {
			if (placed) {
				realm.merge(pass, seen, targets.light.view(), targets.bloom[0].view(), apart ? targets.apart().view() : null);
			} else {
				start(pass, Pipelines.MERGE);
				depths(pass, seen);
				texture(pass, "Scene", seen.scene(), FilterMode.NEAREST);
				texture(pass, "Light", targets.light.view(), FilterMode.NEAREST);
				pass.draw(3, 1, 0, 0);
			}
		}
		try (RenderPass pass = encoder.createRenderPass(() -> "Effect post", main.getColorTextureView(), Optional.empty())) {
			start(pass, Pipelines.POST);
			texture(pass, "Picture", targets.picture.view(), FilterMode.LINEAR);
			texture(pass, "Bloom", targets.bloom[0].view(), FilterMode.LINEAR);
			texture(pass, "WorldDepth", targets.worldDepth.view(), FilterMode.NEAREST);
			// Without a tear it is bound but never read.
			texture(pass, "Kept", keeping ? targets.kept().view() : targets.picture.view(), FilterMode.LINEAR);
			pass.draw(3, 1, 0, 0);
		}
		uniforms.rotate();
		vertices.rotate();
	}

	/**
	 * Makes the depth of the world that a shader pack has left behind fit to be compared with something. A pack may draw every picture a
	 * little aside, by less than a pixel, to smooth its edges over several of them. So every pixel gets the depth of the farthest one next
	 * to it, and what lies close before a wall is not lost behind it.
	 */
	static void loosen(CommandEncoder encoder, RenderTarget main, Target from, Target to) {
		try (RenderPass pass = encoder.createRenderPass(() -> "Loose depth", main.getColorTextureView(), Optional.empty(), to.view(), OptionalDouble.empty())) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(Pipelines.FARTHEST));
			texture(pass, "From", from.view(), FilterMode.NEAREST);
			pass.draw(3, 1, 0, 0);
		}
	}

	/** Puts the solid things into the game's picture where nothing in {@code depth} hides them, and into that as well. */
	private void things(CommandEncoder encoder, RenderTarget main, GpuTextureView depth) {
		if (frame.solids.vertices() == 0) {
			return;
		}
		GpuTextureView pictures = Pictures.upload();
		try (RenderPass pass = encoder.createRenderPass(() -> "Effect things", main.getColorTextureView(), Optional.empty(), depth, OptionalDouble.empty())) {
			start(pass, Pipelines.SOLID);
			texture(pass, "Pictures", pictures, FilterMode.NEAREST);
			quads(pass, frame.solids, slices[2]);
		}
	}

	private void bloom(CommandEncoder encoder) {
		Target from = targets.light;
		for (Target to : targets.bloom) {
			shrink(encoder, from, to, from == targets.light ? Pipelines.BRIGHT : Pipelines.DOWN, CLEAR);
			from = to;
		}
		for (int i = targets.bloom.length - 1; i > 0; i--) {
			shrink(encoder, targets.bloom[i], targets.bloom[i - 1], Pipelines.UP, Optional.empty());
		}
	}

	private void shrink(CommandEncoder encoder, Target from, Target to, RenderPipeline how, Optional<Vector4fc> clear) {
		try (RenderPass pass = encoder.createRenderPass(() -> "Effect bloom", to.view(), clear)) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(how));
			texture(pass, "From", from.view(), FilterMode.LINEAR);
			pass.draw(3, 1, 0, 0);
		}
	}

	private void start(RenderPass pass, RenderPipeline pipeline) {
		pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
		pass.setUniform(Pipelines.FRAME, uniforms.buffer());
	}

	private static void depths(RenderPass pass, Realm.Seen seen) {
		texture(pass, "WorldDepth", seen.world(), FilterMode.NEAREST);
		texture(pass, "HandDepth", seen.hand(), FilterMode.NEAREST);
	}

	private static void texture(RenderPass pass, String name, GpuTextureView view, FilterMode filter) {
		pass.setUniform(name, view, RenderSystem.getSamplerCache().getClampToEdge(filter));
	}

	private static void quads(RenderPass pass, Batch batch, @Nullable GpuBufferSlice slice) {
		int indices = batch.vertices() / 4 * 6;
		if (indices > 0) {
			RenderSystem.AutoStorageIndexBuffer order = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
			pass.setVertexBuffer(0, slice);
			pass.setIndexBuffer(order.getBuffer(indices), order.type());
			pass.drawIndexed(indices, 1, 0, 0, 0);
		}
	}

	/** Without all of its shaders the engine draws nothing until the resources are loaded again. */
	private boolean compiled() {
		for (RenderPipeline pipeline : Pipelines.ALL) {
			if (RenderSystem.getCompiledPipelineNullable(pipeline) == null) {
				MCUtil.LOGGER.error("No effects, because {} does not work", pipeline.getLocation());
				broken = true;
				return false;
			}
		}
		return true;
	}
}
