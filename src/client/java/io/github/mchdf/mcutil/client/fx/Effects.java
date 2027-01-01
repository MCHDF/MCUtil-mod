package io.github.mchdf.mcutil.client.fx;

import com.mojang.renderpearl.api.commands.RenderPass;
import io.github.mchdf.mcutil.MCUtil;
import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.Settings;
import io.github.mchdf.mcutil.client.gui.Canvas;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.gui.View;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/** Plays the effects: moves them on, draws them, and puts them away when they end, fail, or the player leaves. */
public final class Effects {
	private static final int MOST = 48;
	/** The longest step an effect gets, and the longest time it catches up on after a hitch. */
	private static final double STEP = 1 / 30.0;
	private static final double HITCH = .5;

	private static final class Playing {
		private final Effect effect;
		private final Scene scene;
		private boolean ended;

		private Playing(Effect effect, Scene scene) {
			this.effect = effect;
			this.scene = scene;
		}
	}

	/** The light on whoever stands in another place, as beside a torch; shader packs differ much in what they make of one. */
	private static final int SHONE_ON = 14;
	private static final List<Playing> PLAYING = new ArrayList<>();
	private static final Frame FRAME = new Frame();
	private static final Renderer RENDERER = new Renderer(FRAME);
	private static final Canvas MARKS = new Canvas("effect_marks", 1, 1);
	private static @Nullable ClientLevel level;
	private static @Nullable Matrix4f projection;
	/** Whom the {@link Realm} belongs to that is to be seen now. */
	private static @Nullable Effect owner;
	private static double last;
	private static double passed;

	private Effects() {
	}

	public static void init() {
		Pipelines.init();
		LevelRenderEvents.COLLECT_SUBMITS.register(Effects::paint);
		LevelRenderEvents.END_MAIN.register(Effects::drawWorld);
		LevelRenderEvents.END_MAIN.register(context -> Stage.worldDrawn());
		Hud.add(Effects::drawMarks);
		Hud.hide(VanillaHudElements.CROSSHAIR, () -> PLAYING.stream().anyMatch(one -> marked(one) && !((Marked) one.effect).crosshair()));
		Session.onLeave(Effects::clear);
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(Effects::clear));
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
			if (client.getResourceManager() instanceof ReloadableResourceManager resources) {
				resources.registerReloadListener((ResourceManagerReloadListener) manager -> {
					RENDERER.reload();
					Stage.reload();
					Pictures.forget();
					Shape.forget();
				});
			}
		});
	}

	// ---- for the effects' owners ----

	/** Plays an effect that belongs to this entity, and gives it back. Without the entity there is nothing to play. */
	public static <E extends Effect> E start(E effect, int who) {
		Minecraft client = Minecraft.getInstance();
		Entity entity = client.level == null ? null : client.level.getEntity(who);
		if (entity != null) {
			if (PLAYING.size() == MOST) {
				Eye.inherit(PLAYING.remove(PLAYING.getFirst().effect == owner ? 1 : 0).scene);
			}
			Playing playing = new Playing(effect, new Scene(who, Body.of(entity, 1)));
			playing.scene.locate(watching(client));
			PLAYING.add(playing);
		}
		return effect;
	}

	/** The effect of this kind that is playing for this entity, to tell it what the server says next; null if none is. */
	public static <E extends Effect> @Nullable E find(Class<E> kind, int who) {
		for (int i = PLAYING.size() - 1; i >= 0; i--) {
			Playing playing = PLAYING.get(i);
			if (!playing.ended && playing.scene.who() == who && kind.isInstance(playing.effect)) {
				return kind.cast(playing.effect);
			}
		}
		return null;
	}

	/** Whether an effect still goes on: it has not ended, and has not been put away either because it failed. */
	public static boolean plays(Effect effect) {
		return PLAYING.stream().anyMatch(playing -> playing.effect == effect && !playing.ended);
	}

	/** Ends an effect now; what is still in the air burns out. */
	public static void stop(Effect effect) {
		for (Playing playing : PLAYING) {
			if (playing.effect == effect && !playing.ended) {
				end(playing);
			}
		}
	}

	/** Lets another place be seen where a room is, for as long as the effect goes on that it belongs to. */
	public static void realm(Realm realm, Effect owner) {
		RENDERER.realm(realm);
		Effects.owner = owner;
	}

	private static void noRealm() {
		RENDERER.realm(null);
		owner = null;
	}

	/** How far the light of another place has taken the place of the world's, 0 to 1; see {@link Realm#shines}. */
	public static float shines() {
		return RENDERER.shines();
	}

	/** The light on somebody, as the game packs it into a number: that of the world, or more if the other place is brighter. */
	public static int lightOn(int light) {
		int there = Math.round(shines() * SHONE_ON);
		return there > LightCoordsUtil.block(light) ? LightCoordsUtil.withBlock(light, there) : light;
	}

	/** Puts everything away at once. */
	public static void clear() {
		noRealm();
		PLAYING.forEach(playing -> playing.scene.hush());
		PLAYING.clear();
		Eye.reset();
		RENDERER.rest();
	}

	/** Where a place in the world is on the HUD, in GUI pixels, and how far away; null behind the camera. */
	public static @Nullable Vec3 spot(Vec3 at, View view) {
		if (FRAME.sight == null) {
			return null;
		}
		Vec3 p = FRAME.sight.spot(at);
		return p.z < .1 ? null : new Vec3(view.width() / 2.0 + p.x * view.height(), view.height() / 2.0 - p.y * view.height(), p.z);
	}

	// ---- for the game, once a picture, in this order ----

	/** Moves everything on, before the camera is placed. */
	public static void step() {
		Minecraft client = Minecraft.getInstance();
		double now = Hud.now();
		passed = Maths.clamp(now - last, 0, HITCH);
		last = now;
		if (client.level != level) {
			level = client.level;
			clear();
		}
		Eye.begin(passed);
		Stillness.begin();
		Tumble.begin();
		Poses.begin();
		Unseen.begin();
		if (PLAYING.isEmpty()) {
			RENDERER.idle(passed);
			return;
		}
		int watching = watching(client);
		// By index, and in a copy, because an effect may start another.
		for (Playing playing : List.copyOf(PLAYING)) {
			guard(playing, one -> step(one, watching));
		}
		PLAYING.removeIf(playing -> playing.ended && playing.scene.quiet());
	}

	private static void step(Playing playing, int watching) {
		playing.scene.locate(watching);
		int steps = Math.max(1, (int) Math.ceil(passed / STEP - 1e-6));
		for (int i = 0; i < steps; i++) {
			double dt = passed / steps;
			playing.scene.behind = passed - (i + 1) * dt;
			playing.scene.step(dt);
			if (!playing.ended && !playing.effect.step(playing.scene, dt)) {
				end(playing);
			}
		}
		if (!playing.ended) {
			Eye.add(playing.scene);
		}
	}

	private static void end(Playing playing) {
		playing.ended = true;
		Eye.inherit(playing.scene);
		if (playing.effect == owner) {
			noRealm();
		}
	}

	/** The level's projection for this picture, with its bobbing. */
	public static void projection(Matrix4f matrix) {
		projection = PLAYING.isEmpty() ? null : new Matrix4f(matrix);
	}

	private static void paint(LevelRenderContext context) {
		if (owner == null || projection == null) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		try {
			RENDERER.paint(context.levelState().cameraRenderState, projection, client.gameRenderer.mainRenderTarget(), first(client));
		} catch (RuntimeException e) {
			MCUtil.LOGGER.error("A room stays as it is, because {} cannot be painted", owner.getClass().getSimpleName(), e);
			noRealm();
		}
	}

	/** Right before the game draws the world's blocks, in its own pass. */
	public static void before(RenderPass pass) {
		RENDERER.before(pass);
	}

	/** From another place the player always sees as if out of eyes, whatever the camera usually does. */
	private static boolean first(Minecraft client) {
		return Eye.place() != null || client.options.getCameraType().isFirstPerson();
	}

	private static void drawWorld(LevelRenderContext context) {
		if (PLAYING.isEmpty() || projection == null) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		CameraRenderState camera = context.levelState().cameraRenderState;
		FRAME.begin(new Sight(camera, projection, client.options.fov().get()));
		int watching = watching(client);
		for (Playing playing : List.copyOf(PLAYING)) {
			playing.scene.locate(watching);
			FRAME.hold(playing.scene.me(), playing.scene.own(), first(client), playing.effect == owner);
			guard(playing, Effects::draw);
		}
		PLAYING.removeIf(playing -> playing.ended && playing.scene.quiet());
		FRAME.post.settle(Settings.calm());
		RENDERER.world(client.gameRenderer.mainRenderTarget(), last, Eye.tunnel(FRAME.post.rushing, passed));
	}

	private static void draw(Playing playing) {
		playing.scene.draw(FRAME.draw, FRAME.post);
		if (!playing.ended) {
			playing.effect.draw(playing.scene, FRAME.draw, FRAME.post);
		}
	}

	/** Lays the light over the world and the hand, before the HUD. */
	public static void finish() {
		if (projection != null) {
			projection = null;
			RENDERER.finish(Minecraft.getInstance().gameRenderer.mainRenderTarget());
		}
	}

	private static void drawMarks(GuiGraphicsExtractor graphics, View view) {
		if (PLAYING.stream().anyMatch(Effects::marked)) {
			paintMarks(view);
			MARKS.draw(graphics, 0, 0);
		}
		for (Playing playing : List.copyOf(PLAYING)) {
			if (playing.effect instanceof Placed placed && !playing.ended && playing.scene.own()) {
				guard(playing, one -> placed.place(one.scene, view, graphics));
			}
		}
	}

	private static void paintMarks(View view) {
		MARKS.resize(view.width(), view.height());
		MARKS.paint(px -> {
			for (Playing playing : List.copyOf(PLAYING)) {
				if (marked(playing)) {
					guard(playing, one -> ((Marked) one.effect).marks(one.scene, view, px));
				}
			}
		});
	}

	private static boolean marked(Playing playing) {
		return playing.effect instanceof Marked && !playing.ended && playing.scene.own();
	}

	/** Does something for one effect. If that fails, only this effect ends, and with it everything of it. */
	private static void guard(Playing playing, Consumer<Playing> task) {
		try {
			task.accept(playing);
		} catch (RuntimeException e) {
			MCUtil.LOGGER.error("An effect failed and is put away: {}", playing.effect.getClass().getSimpleName(), e);
			playing.scene.hush();
			PLAYING.remove(playing);
			if (playing.effect == owner) {
				noRealm();
			}
		}
	}

	private static int watching(Minecraft client) {
		Entity eyes = client.gameRenderer.mainCamera().entity();
		return eyes != null ? eyes.getId() : client.player == null ? -1 : client.player.getId();
	}
}
