package io.github.mchdf.mcutil.client.queen;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.mchdf.mcutil.MCUtil;
import io.github.mchdf.mcutil.client.ShaderPack;
import io.github.mchdf.mcutil.client.fx.Batch;
import io.github.mchdf.mcutil.client.fx.Pipelines;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Realm;
import io.github.mchdf.mcutil.client.fx.Target;
import io.github.mchdf.mcutil.client.fx.Vertices;
import io.github.mchdf.mcutil.net.QueenActs;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.jspecify.annotations.Nullable;

/**
 * Paints a {@link Fight}: the void, her and all light, in a picture of their own that takes the place of her room in the world,
 * as {@link Realm} says.
 */
public final class Painter implements Realm {
	/** From further away nothing of the room is to be seen. */
	private static final double SEEN = 64;
	/** The six faces of the sky side by side. They are painted piece by piece, a few with every picture, as long as the room is closed. */
	private static final int FACE = 384;
	private static final int TILE = 128;
	private static final int ACROSS = FACE * 6 / TILE;
	private static final int TILES = ACROSS * FACE / TILE;
	/** The sky of the white void is painted in smaller tiles, of which the shader leaves out all that are not to be seen; so many corners they have. */
	private static final int AWAKE_CORNERS = 6 * (FACE / 16) * (FACE / 16) * 6;
	/** The engravings live; so many seconds each picture of them lasts. */
	private static final double ROOM_LASTS = .038;
	private static final double HERS_LASTS = .09;
	/** Walls and ceiling have flown away for good so long after the room has come apart, and are no longer engraved. */
	private static final double GONE = 6;
	private static final Set<String> FLOWN = Set.of("ceil", "wall");
	private static final int ROOM_SIZES = 5;
	private static final int HER_SIZES = 3;
	private static final double EDGES = .32;
	private static final double CORNERS = .35;
	private static final Optional<Vector4fc> NOTHING = Optional.of(new Vector4f(0, 0, 0, 0));

	private static boolean told;

	private final Fight fight;
	private final MappableRingBuffer block = new MappableRingBuffer(() -> "Void", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, Block.SIZE);
	private final Vertices vertices = new Vertices();
	private final Batch solid = new Batch(Body.FLOATS);
	private final Batch veil = new Batch(Body.FLOATS);
	private final Pen pen = new Pen();
	private final Target vault = Target.of("void sky", Target.HDR, FACE * 6, FACE);
	private final Target awakeVault = Target.of("white void sky", Target.HDR, FACE * 6, FACE);
	private final Sheet room = new Sheet("room", Engraving.ROOM_WIDE, Engraving.ROOM_HIGH, ROOM_SIZES, 8);
	private final Sheet hers = new Sheet("hers", Engraving.HERS_WIDE, Engraving.HERS_HIGH, HER_SIZES, 4);
	private final GpuBuffer shell;
	private final int shellSolid;
	private final int shellAll;
	private final GpuBuffer roomPlan;
	private final GpuBuffer herPlan;
	private @Nullable Target picture;
	private @Nullable Target depth;
	private int painted;
	private GpuBufferSlice[] slices;

	/** A sheet of engravings, with its smaller sizes for what is far away. */
	private static final class Sheet {
		private final Target target;
		private final GpuTextureView[] sizes;
		private final GpuSampler sampler;
		private double drawn = Double.NEGATIVE_INFINITY;
		/** Nothing has been drawn yet, not even around the engravings. */
		private boolean blank = true;

		private Sheet(String name, int wide, int high, int sizes, int askew) {
			target = Target.of("engravings of " + name, GpuFormat.RGBA8_UNORM, wide, high, sizes);
			this.sizes = new GpuTextureView[sizes];
			for (int i = 0; i < sizes; i++) {
				this.sizes[i] = target.level(i);
			}
			int most = RenderSystem.getDevice().getDeviceInfo().limits().maxAnisotropy();
			sampler = RenderSystem.getDevice().createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.NEAREST,
					Math.min(askew, most), OptionalDouble.of(sizes - 1));
		}

		/** Whether it is time for a new one, {@code now} being the seconds of the fight. */
		private boolean old(double now, double lasts) {
			boolean old = now < drawn || now - drawn > lasts;
			if (old) {
				drawn = now;
			}
			return old;
		}

		private void close() {
			sampler.close();
			for (GpuTextureView size : sizes) {
				size.close();
			}
			target.close();
		}
	}

	public Painter(Fight fight) {
		this.fight = fight;
		Batch pieces = new Batch(Shell.FLOATS);
		shellSolid = Shell.build(pieces);
		shellAll = pieces.vertices();
		shell = pieces.toBuffer("Void pieces");
		// The ones that are left out later come last.
		roomPlan = plan(Engraving.ROOM.entrySet().stream().sorted(Comparator.comparing(one -> FLOWN.contains(one.getKey()))).map(one -> one.getValue()).toList(), Engraving.ROOM_BORDER);
		herPlan = plan(Engraving.HERS.values(), Engraving.HERS_BORDER);
	}

	/** Makes the game know her draw calls; to be called before it loads its resources. */
	public static void init() {
		Programs.init();
	}

	/** Whether this computer can draw her. */
	public static boolean works() {
		RenderPipeline broken = Programs.broken();
		if (broken != null && !told) {
			MCUtil.LOGGER.error("The Queen of the Void cannot be drawn, because {} does not work", broken.getLocation());
			told = true;
		}
		return broken == null;
	}

	private static GpuBuffer plan(Collection<Engraving> engravings, int border) {
		Batch to = new Batch(Programs.ENGRAVING_FLOATS);
		for (Engraving e : engravings) {
			double[][] corners = {{e.x() - border, e.y() - border}, {e.x() + e.wide() + border, e.y() - border},
					{e.x() + e.wide() + border, e.y() + e.high() + border}, {e.x() - border, e.y() + e.high() + border}};
			for (double[] corner : corners) {
				to.put(corner[0]).put(corner[1]).put(e.x()).put(e.y()).put(e.wide()).put(e.high()).put(e.kind()).put(e.seed());
			}
		}
		return to.toBuffer("Void engravings");
	}

	/** What lies over all of the view: the light of a blow, and darkness towards its edges, less of it where the void is white. */
	public void over(Post post) {
		post.edges(EDGES * fight.space.cold);
		post.vignette(Void.DEEP[0], CORNERS * fight.space.cold - .2 * fight.passed(fight.me));
		post.flash(Void.C8.times(.8), fight.white * .75);
	}

	// ---- once a picture ----

	@Override
	public boolean paint(CameraRenderState camera, Matrix4f projection, RenderTarget main, boolean first) {
		if (fight.over() || !works()) {
			return false;
		}
		Matrix4f clip = clip(camera, projection);
		Eyes eyes = eyes(clip, main, first);
		if (eyes.at().distanceTo(new Vec3(QueenActs.MIDDLE, 0, QueenActs.MIDDLE)) > SEEN) {
			return false;
		}
		size(main.width, main.height);
		fight.eye = eyes.at();
		solid.clear();
		veil.clear();
		Body.build(solid, veil, fight, eyes);
		pen.begin(eyes);
		Lights.draw(fight, pen);
		try (GpuBufferSlice.MappedView view = block.currentBuffer().map(false, true)) {
			Block.write(view.data(), fight, eyes, clip, RenderSystem.getDevice().getDeviceInfo().isZZeroToOne() ? 0 : -1);
		}
		Batch[] batches = {solid, veil, pen.lights, pen.over, pen.back, pen.glass, pen.front};
		slices = vertices.upload(batches);
		int most = shellAll;
		for (Batch batch : batches) {
			most = Math.max(most, batch.vertices());
		}
		// Grown now, because no buffer can be made while something is drawn.
		RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(most / 4 * 6);
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		sky(encoder);
		if (awakeSky()) {
			try (RenderPass pass = encoder.createRenderPass(() -> "White void sky", awakeVault.view(), NOTHING)) {
				start(pass, Programs.AWAKE_VAULT);
				pass.draw(AWAKE_CORNERS, 1, 0, 0);
			}
		}
		if (room.old(fight.t, ROOM_LASTS)) {
			engrave(encoder, room, Programs.ROOM_SHEET, roomPlan, Engraving.ROOM.size() - (fight.space.open > GONE ? FLOWN.size() : 0));
		}
		if (hers.old(fight.t, HERS_LASTS)) {
			engrave(encoder, hers, Programs.HER_SHEET, herPlan, Engraving.HERS.size());
		}
		try (RenderPass pass = encoder.createRenderPass(() -> "Void", picture.view(), NOTHING, depth.view(), OptionalDouble.of(0))) {
			space(pass);
			queen(pass);
		}
		return true;
	}

	/** From places in the room to the screen. */
	private Matrix4f clip(CameraRenderState camera, Matrix4f projection) {
		QueenActs.Room room = fight.room;
		Matrix4f turn = new Matrix4f(room.towardZ(), 0, -room.towardX(), 0, 0, 1, 0, 0, room.towardX(), 0, room.towardZ(), 0, 0, 0, 0, 1);
		Vec3 at = camera.pos;
		return new Matrix4f(projection).mul(camera.viewRotationMatrix).mul(turn)
				.translate((float) -room.roomX(at.x, at.z), (float) (room.floorY() - at.y), (float) -room.roomZ(at.x, at.z));
	}

	/** Who looks, taken from the matrix, so that the bobbing of the view is in it. */
	private static Eyes eyes(Matrix4f clip, RenderTarget main, boolean first) {
		Matrix3d back = new Matrix3d(clip.m00(), clip.m01(), clip.m03(), clip.m10(), clip.m11(), clip.m13(), clip.m20(), clip.m21(), clip.m23()).invert();
		Vector3d at = back.transform(new Vector3d(-clip.m30(), -clip.m31(), -clip.m33()));
		Vec3 right = new Vec3(back.m00(), back.m01(), back.m02());
		Vec3 up = new Vec3(back.m10(), back.m11(), back.m12());
		Vec3 ahead = new Vec3(back.m20(), back.m21(), back.m22());
		return new Eyes(new Vec3(at.x, at.y, at.z), right.normalize(), up.normalize(), ahead, 1 / up.length(), right.length() / up.length(), main.height, first);
	}

	private void size(int width, int height) {
		if (picture == null || picture.texture().getWidth(0) != width || picture.texture().getHeight(0) != height) {
			closePicture();
			picture = Target.of("void", Target.HDR, width, height);
			depth = Target.of("void depth", GpuFormat.D32_FLOAT, width, height);
		}
	}

	private void sky(CommandEncoder encoder) {
		if (painted == TILES) {
			return;
		}
		boolean needed = fight.space.grow[0] > 0;
		try (RenderPass pass = encoder.createRenderPass(() -> "Void sky", vault.view(), Optional.empty())) {
			start(pass, Programs.VAULT);
			do {
				pass.enableScissor(painted % ACROSS * TILE, painted / ACROSS * TILE, TILE, TILE);
				pass.draw(3, 1, 0, 0);
				painted++;
			} while (needed && painted < TILES);
		}
	}

	/** Whether there is anything of the white void's sky, and whether it is all there is. */
	private boolean awakeSky() {
		return fight.aw.on && fight.aw.r > -1.2;
	}

	private boolean awakeSkyOnly() {
		return awakeSky() && fight.aw.r - 1.2 > Math.max(fight.aw.mid.distanceTo(fight.eye), 14) * 5;
	}

	private void engrave(CommandEncoder encoder, Sheet sheet, RenderPipeline how, GpuBuffer plan, int engravings) {
		try (RenderPass pass = encoder.createRenderPass(() -> "Void engravings", sheet.sizes[0], sheet.blank ? NOTHING : Optional.empty())) {
			start(pass, how);
			quads(pass, engravings * 4, plan.slice(), 0);
		}
		for (int i = 1; i < sheet.sizes.length; i++) {
			GpuTextureView from = sheet.sizes[i - 1];
			try (RenderPass pass = encoder.createRenderPass(() -> "Void engravings", sheet.sizes[i], Optional.empty())) {
				pass.setPipeline(RenderSystem.getCompiledPipeline(Programs.SHRINK));
				texture(pass, "From", from);
				pass.draw(3, 1, 0, 0);
			}
		}
		sheet.blank = false;
	}

	private void space(RenderPass pass) {
		glass(pass, Programs.SHELL, room);
		quads(pass, shellSolid, shell.slice(), 0);
		if (!awakeSkyOnly()) {
			start(pass, Programs.SKY);
			stars(pass);
			pass.draw(3, 1, 0, 0);
		}
		if (awakeSky()) {
			start(pass, awakeSkyOnly() ? Programs.AWAKE_SKY : Programs.AWAKE_SKY_COMING);
			texture(pass, "Vault", awakeVault.view());
			pass.draw(3, 1, 0, 0);
		}
		glass(pass, Programs.PANE, room);
		quads(pass, shellAll - shellSolid, shell.slice(), shellSolid);
	}

	private void queen(RenderPass pass) {
		body(pass, Programs.BODY_BELOW, solid, 0);
		light(pass, Programs.LIGHT_BELOW, pen.glass, 5);
		head(pass, Programs.HEAD_BELOW);
		start(pass, Programs.FLOOR);
		pass.draw(6, 1, 0, 0);
		if (fight.aw.on) {
			start(pass, Programs.AWAKE_FLOOR);
			pass.draw(6, 1, 0, 0);
		}
		body(pass, Programs.BODY, solid, 0);
		body(pass, Programs.VEIL, veil, 1);
		light(pass, Programs.LIGHT_BEHIND, pen.back, 4);
		head(pass, Programs.HEAD);
	}

	private void body(RenderPass pass, RenderPipeline how, Batch batch, int slice) {
		if (batch.vertices() > 0) {
			glass(pass, how, hers);
			quads(pass, batch.vertices(), slices[slice], 0);
		}
	}

	private void light(RenderPass pass, RenderPipeline how, Batch batch, int slice) {
		if (batch.vertices() > 0) {
			start(pass, how);
			quads(pass, batch.vertices(), slices[slice], 0);
		}
	}

	private void head(RenderPass pass, RenderPipeline how) {
		if (!fight.headless) {
			start(pass, how);
			stars(pass);
			pass.draw(6, 1, 0, 0);
		}
	}

	// ---- how it comes into the world ----

	@Override
	public void before(RenderPass pass) {
		start(pass, Programs.COMPOSE);
		texture(pass, "Place", picture.view());
		texture(pass, "PlaceDepth", depth.view());
		pass.draw(3, 1, 0, 0);
	}

	@Override
	public void depth(CommandEncoder encoder, GpuTextureView game, GpuTextureView to) {
		try (RenderPass pass = encoder.createRenderPass(() -> "Void and world", picture.view(), Optional.empty(), to, OptionalDouble.empty())) {
			start(pass, ShaderPack.inUse() ? Programs.DEPTH_LATE : Programs.DEPTH);
			texture(pass, "GameDepth", game);
			texture(pass, "PlaceDepth", depth.view());
			pass.draw(3, 1, 0, 0);
		}
	}

	@Override
	public void light(RenderPass pass, Seen seen) {
		start(pass, ShaderPack.inUse() ? Programs.FILL_LATE : Programs.FILL);
		seen(pass, seen);
		texture(pass, "Scene", seen.scene());
		texture(pass, "Place", picture.view());
		texture(pass, "PlaceDepth", depth.view());
		pass.draw(3, 1, 0, 0);
	}

	@Override
	public void lights(RenderPass pass, Seen seen) {
		light(pass, Programs.LIGHT, pen.lights, 2, seen);
		light(pass, Programs.LIGHT_OVER, pen.over, 3, seen);
		if (pen.front.vertices() > 0) {
			start(pass, Programs.LIGHT_BEFORE);
			seen(pass, seen);
			quads(pass, pen.front.vertices(), slices[6], 0);
		}
	}

	private void light(RenderPass pass, RenderPipeline how, Batch batch, int slice, Seen seen) {
		if (batch.vertices() > 0) {
			start(pass, how);
			pass.setUniform(Pipelines.FRAME, seen.frame());
			seen(pass, seen);
			quads(pass, batch.vertices(), slices[slice], 0);
		}
	}

	@Override
	public float shines() {
		return fight.over() ? 0 : (float) fight.space.cold;
	}

	@Override
	public boolean apart() {
		return fight.aw.on && fight.aw.r > 0;
	}

	@Override
	public void merge(RenderPass pass, Seen seen, GpuTextureView light, GpuTextureView bloom, @Nullable GpuTextureView apart) {
		start(pass, apart == null ? Programs.MERGE : Programs.MERGE_APART);
		pass.setUniform(Pipelines.FRAME, seen.frame());
		seen(pass, seen);
		texture(pass, "Scene", seen.scene());
		texture(pass, "PlaceDepth", depth.view());
		texture(pass, "Light", light);
		pass.setUniform("Bloom", bloom, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
		if (apart != null) {
			texture(pass, "Apart", apart);
		}
		pass.draw(3, 1, 0, 0);
	}

	@Override
	public void done() {
		block.rotate();
		vertices.rotate();
	}

	@Override
	public void close() {
		closePicture();
		solid.close();
		veil.close();
		pen.close();
		vault.close();
		awakeVault.close();
		room.close();
		hers.close();
		block.close();
		vertices.close();
		for (GpuBuffer buffer : List.of(shell, roomPlan, herPlan)) {
			buffer.close();
		}
	}

	private void closePicture() {
		if (picture != null) {
			picture.close();
			depth.close();
		}
	}

	// ---- helpers ----

	private void start(RenderPass pass, RenderPipeline pipeline) {
		pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
		pass.setUniform(Pipelines.QUEEN, block.currentBuffer());
	}

	/** Something with engravings, in which the void shows. */
	private void glass(RenderPass pass, RenderPipeline how, Sheet sheet) {
		start(pass, how);
		stars(pass);
		pass.setUniform("Sheet", sheet.target.view(), sheet.sampler);
	}

	private void stars(RenderPass pass) {
		texture(pass, "Vault", vault.view());
	}

	private static void seen(RenderPass pass, Seen seen) {
		texture(pass, "WorldDepth", seen.world());
		texture(pass, "HandDepth", seen.hand());
	}

	private static void texture(RenderPass pass, String name, GpuTextureView view) {
		pass.setUniform(name, view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
	}

	private static void quads(RenderPass pass, int vertices, GpuBufferSlice slice, int first) {
		if (vertices > 0) {
			RenderSystem.AutoStorageIndexBuffer order = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
			pass.setVertexBuffer(0, slice);
			pass.setIndexBuffer(order.getBuffer(), order.type());
			pass.drawIndexed(vertices / 4 * 6, 1, 0, first, 0);
		}
	}
}
