package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/**
 * Shows what the effect engine can do, one piece at a time: {@code tools/play do 'call
 * io.github.mchdf.mcutil.dev.EffectGallery#lights' 'shot lights'}. Each scene plays for {@link #SECONDS}, in front of
 * the player.
 */
final class EffectGallery {
	private static final double SECONDS = 6;
	private static final Light GOLD = Light.of(0xFFB43C, 3);
	private static final Light FIRE = Light.of(0xFF6A24, 4);
	private static final Light CYAN = Light.of(0x37E6F5, 2.6);
	private static final Light VIOLET = Light.of(0x9A6BFF, 3);
	private static final Light BLACK = Light.rgb(0, 0, 0);

	private interface Picture {
		void draw(Scene scene, Draw d, Post post);
	}

	private EffectGallery() {
	}

	private static String play(Picture picture) {
		return play(scene -> {
		}, picture);
	}

	private static String play(Consumer<Scene> step, Picture picture) {
		Effects.start(new Effect() {
			@Override
			public boolean step(Scene scene, double dt) {
				step.accept(scene);
				return scene.t < SECONDS;
			}

			@Override
			public void draw(Scene scene, Draw d, Post post) {
				picture.draw(scene, d, post);
			}
		}, player().getId());
		return "playing";
	}

	private static LocalPlayer player() {
		return Minecraft.getInstance().player;
	}

	static String clear() {
		Effects.clear();
		return "cleared";
	}

	// ---- light ----

	/** Every style once: twelve boards in front of the player, the bands below them. */
	static String lights() {
		return play((scene, d, post) -> {
			flat(d, 0, Style.GLOW, GOLD, 1, 0, 0);
			flat(d, 1, Style.WAVE, CYAN, .6, .1, 3);
			flat(d, 2, Style.CIRCLE, FIRE, 1, scene.t, 2);
			flat(d, 3, Style.CIRCLE, GOLD, Maths.clamp(scene.t / 3), scene.t * .4, 0);
			flat(d, 4, Style.SMOKE, VIOLET, .3, .8, 2);
			flat(d, 5, Style.VORTEX, FIRE, 1, 0, 0);
			flat(d, 6, Style.CRACK, FIRE, 1.15, 1.5, 4);
			flat(d, 7, Style.SHADOW, BLACK, 0, 0, 0);
			flat(d, 8, Style.BLACK, BLACK, 0, 0, 0);
			flat(d, 9, Style.FRAME, CYAN, 0, 0, 0);
			band(d, 0, Style.ENERGY, GOLD, .2, 6, 2, 0);
			band(d, 1, Style.LIGHTNING, CYAN, .3, 6, .8, 1);
			band(d, 2, Style.MIST, VIOLET, .3, 0, 0, 1);
			band(d, 3, Style.SWEEP, GOLD, .3, 7, .2, 3);
			band(d, 4, Style.INK, VIOLET.times(.3), .2, 8, 0, 1);
			d.streak(d.view(0, -1.35, -4), d.right(), 2.4, .08, CYAN);
		});
	}

	private static void flat(Draw d, int i, Style style, Light c, double a, double b, double q) {
		d.flat(d.view((i % 5 - 2) * 1.05, .95 - i / 5 * 1.02, -4), .48, c, style, a, b, q, d.right(), d.up());
	}

	private static void band(Draw d, int i, Style style, Light c, double wide, double a, double b, double q) {
		List<Vec3> points = new ArrayList<>();
		for (int j = 0; j <= 12; j++) {
			points.add(d.view((i - 2) * 1.05 - .45 + j / 12.0 * .9, -.9, -4));
		}
		d.ribbon(points, u -> wide, u -> c, style, a, b, q);
	}

	/** Shield, bolt, a relic's icon, sparks, smoke and a lamp, standing in the world. */
	static String things() {
		return play((scene, d, post) -> {
			Vec3 f = scene.me().ahead();
			Vec3 side = new Vec3(-f.z, 0, f.x);
			Vec3 middle = Maths.add(scene.me().feet(), f, 6);
			d.dome(Maths.add(middle, side, -3).add(0, 1, 0), 1.2, CYAN, Style.SHIELD, 1, 22, 0, -.5);
			d.bolt(Maths.add(middle, side, -1).add(0, 4, 0), Maths.add(middle, side, -.5), Math.floor(scene.t * 12), .05, Light.of(0x6FA0FF, 5), 4, .16);
			d.sprite("mcutil:textures/icon/relic/greed_idol.png", new Matrix4d().translation(middle.x + side.x, middle.y + 1.2, middle.z + side.z)
					.rotateY(scene.t), 1, Light.NONE, Maths.clamp((scene.t - 3) / 2));
			d.flat(Maths.add(middle, side, 1).add(0, .04, 0), 1.2, GOLD, Style.CIRCLE, 1, scene.t, 3);
			d.lamp(Maths.add(middle, side, 1).add(0, 1.2, 0), 6, GOLD.times(.6));
			if (Maths.chance(40, 1 / 30.0)) {
				scene.burst(Maths.add(middle, side, 3).add(0, .3, 0), 1, Burst.of(FIRE).kind(Burst.Kind.SMOKE).speed(.4).up(1.2).gravity(-1).size(.4).life(1.4).dark(.4));
				scene.burst(Maths.add(middle, side, 2.4).add(0, 1, 0), 4, Burst.of(GOLD, FIRE).speed(3));
			}
		});
	}

	/** The looks on the mobs around the player: a rim of light, one through walls, a colour laid over, and a ghost of the player. */
	static String mobs() {
		return play((scene, d, post) -> {
			int i = 0;
			for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
				if (entity instanceof Mob) {
					switch (i++ % 4) {
						case 0 -> d.aura(entity.getId(), CYAN.fade(.8), 0, .5);
						case 1 -> d.through().aura(entity.getId(), VIOLET.fade(.8), .2, .5);
						case 2 -> d.wash(entity.getId(), Light.rgb(.16, .42, .75).fade(.5));
						default -> d.wash(entity.getId(), Light.rgb(.8, .01, .03).fade(.45));
					}
				}
			}
			Vec3 beside = Maths.add(scene.me().feet(), scene.me().ahead(), 4).add(2.5, 0, 0);
			d.ghost(player().getId(), beside, state -> state.bodyRot = 0, GOLD.fade(.6), .1, .5);
		});
	}

	/** A wave with a bend in it, cracks, and a swing of the sword. */
	static String wave() {
		Effects.start(new Effect() {
			private boolean struck;

			@Override
			public boolean step(Scene scene, double dt) {
				if (!struck) {
					struck = true;
					Vec3 at = Maths.add(scene.me().floor(), scene.me().ahead(), 5);
					scene.wave(at, 5.5, FIRE).bend(.06).crack(3.6).life(.8);
					scene.burst(at, 70, Burst.of(GOLD, FIRE).speed(8).life(.8).up(2));
					scene.swing(GOLD, 1);
					scene.call("greed_idol", GOLD);
					scene.shake(1);
				}
				return scene.t < 1;
			}

			@Override
			public void draw(Scene scene, Draw d, Post post) {
			}
		}, player().getId());
		return "playing";
	}

	// ---- the finished picture ----

	/** Nothing at all, to compare the picture with one without the engine. */
	static String nothing() {
		return play((scene, d, post) -> {
		});
	}

	static String shock() {
		return play((scene, d, post) -> post.shock(Maths.add(scene.me().eye(), scene.me().look(), 6), 1 + scene.t % 2, .2));
	}

	static String hole() {
		return play((scene, d, post) -> {
			Vec3 at = Maths.add(scene.me().eye(), scene.me().look(), 6);
			post.hole(at, .6, 1);
			d.flat(at, 2.9, FIRE.fade(.42), Style.VORTEX, 1, 0, 0, d.right(), Maths.unit(Maths.add(d.forward(), d.up(), .3)));
		});
	}

	static String lens() {
		return play((scene, d, post) -> {
			post.lens(0, 0, .3, Maths.ease(scene.t), VIOLET);
			d.far().flat(Maths.add(scene.me().eye(), scene.me().look(), 5), 1, CYAN, Style.CIRCLE, 1, scene.t, 3, d.right(), d.up());
		});
	}

	static String tear() {
		return play((scene, d, post) -> post.tear(Maths.ease(scene.t / 3), 4.2, VIOLET.times(.8)));
	}

	/** Keeps the picture, turns the player away after half a second and tears the old picture open. */
	static String teleport() {
		float yaw = player().getYRot();
		return play((scene, d, post) -> {
			post.keep();
			if (scene.t > .5) {
				player().setYRot(yaw + 90);
				player().yRotO = yaw + 90;
			}
			post.tear(Maths.ease((scene.t - .5) / 3), 4.2, VIOLET.times(.8));
		});
	}

	static String scan() {
		return play((scene, d, post) -> post.scan(scene.me().chest(), scene.t * 5, CYAN));
	}

	static String lamp() {
		return play((scene, d, post) -> {
			Vec3 at = Maths.add(scene.me().eye(), scene.me().look(), 4);
			d.lamp(at, 9, GOLD);
			d.glow(at, .4, GOLD);
		});
	}

	static String tint() {
		return play((scene, d, post) -> post.tint(.55, .92, 1.15, .75));
	}

	static String vignette() {
		return play((scene, d, post) -> post.vignette(Light.rgb(.5, .16, .02), .7));
	}

	static String flash() {
		return play((scene, d, post) -> post.flash(Light.rgb(1.3, .12, .06), .45));
	}

	static String hand() {
		return play((scene, d, post) -> {
			post.hand(Light.rgb(2, .25, .08), .4);
			post.shine(CYAN, .8);
		});
	}

	static String grey() {
		return play((scene, d, post) -> post.grey(1));
	}

	static String speed() {
		return play((scene, d, post) -> {
			post.speed(1.6);
			post.rush();
		});
	}

	static String rewind() {
		return play((scene, d, post) -> post.rewind(1));
	}

	static String veins() {
		return play((scene, d, post) -> post.veins(1));
	}

	static String ice() {
		return play((scene, d, post) -> post.ice(1));
	}

	static String chroma() {
		return play((scene, d, post) -> post.chroma(.03));
	}

	static String slow() {
		return play((scene, d, post) -> post.slow(1));
	}

	/** Tilts and widens the view as far as any relic does, and shakes it all the while. */
	static String view() {
		return play(scene -> {
			scene.shake(1);
			scene.fov = 98;
			scene.roll = .3;
		}, (scene, d, post) -> {
		});
	}

	/** Sees through the eyes of the nearest mob, without the player's hand. */
	static String elsewhere() {
		int mob = nearest();
		return play(scene -> {
			Body body = scene.body(mob);
			if (body != null) {
				scene.seeFrom(Maths.add(body.eye(), body.look(), .4), body.yaw(), 0);
			}
		}, (scene, d, post) -> {
		});
	}

	/** Stops the nearest mob in its pose. */
	static String still() {
		int mob = nearest();
		return play(scene -> scene.hold(mob), (scene, d, post) -> d.wash(mob, CYAN.fade(.3)));
	}

	private static int nearest() {
		LocalPlayer player = player();
		int nearest = -1;
		double least = Double.MAX_VALUE;
		for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
			if (entity instanceof Mob && entity.distanceToSqr(player) < least) {
				least = entity.distanceToSqr(player);
				nearest = entity.getId();
			}
		}
		return nearest;
	}

	// ---- how it holds up ----

	/** Fails after half a second; only it may end. */
	static String failing() {
		return play((scene, d, post) -> {
			d.glow(Maths.add(scene.me().eye(), scene.me().look(), 4), .5, FIRE);
			if (scene.t > .5) {
				throw new IllegalStateException("meant to fail");
			}
		});
	}

	/** A dozen effects at once. */
	static String dozen() {
		for (int i = 0; i < 4; i++) {
			lights();
			things();
			wave();
		}
		return "playing";
	}

	// ---- 돌진 뿔 ----

	/**
	 * The film of the design: gathers from .6 to 2 seconds, then dashes ten blocks north, striking whatever is within
	 * reach. The server's part, carrying the player along, throwing mobs aside and saying who is struck, is played here.
	 */
	static String horn() {
		LocalPlayer player = player();
		Vec3 start = player.position();
		Vec3 ahead = Maths.look((player.getYRot() + 180) * Maths.RAD, 0);
		Map<Entity, Vec3> thrown = new HashMap<>();
		Effects.start(new Effect() {
			private int part;

			@Override
			public boolean step(Scene scene, double dt) {
				if (part == 0 && scene.t > .6) {
					part = 1;
					say(player, "aim", List.of(), List.of());
				}
				if (part == 1 && scene.t > 2) {
					part = 2;
					say(player, "dash", List.of(1.0, 10.0, .4, start.x, start.y, start.z, ahead.x, ahead.z), List.of());
				}
				if (part == 2 && scene.t > 2.45) {
					part = 3;
					Vec3 end = Maths.add(start, ahead, 10);
					say(player, "land", List.of(end.x, end.y, end.z), List.of());
				}
				if (part >= 2) {
					Vec3 at = Maths.add(start, ahead, 10 * Maths.out3((scene.t - 2) / .42));
					player.setPos(at);
					player.setOldPosAndRot();
					player.setDeltaMovement(Vec3.ZERO);
					for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
						Vec3 away = entity.position().subtract(at);
						if (entity instanceof Mob mob && away.horizontalDistance() < 1.9 && !thrown.containsKey(mob)) {
							double side = away.x * -ahead.z + away.z * ahead.x > 0 ? 1 : -1;
							thrown.put(mob, new Vec3(ahead.x - ahead.z * side, 0, ahead.z + ahead.x * side).scale(9));
							mob.hurtTime = 8;
							say(player, "hit", List.of(mob.getX(), mob.getY(), mob.getZ()), List.of(mob.getId()));
						}
					}
					thrown.replaceAll((mob, speed) -> {
						mob.setPos(mob.position().add(speed.scale(dt)));
						mob.setOldPosAndRot();
						// Every three seconds the server repeats where a mob is, as a step from here: without this it would be put back.
						mob.getPositionCodec().setBase(mob.position());
						return speed.scale(Math.exp(-dt * 5));
					});
				}
				return scene.t < 2.5;
			}

			@Override
			public void draw(Scene scene, Draw d, Post post) {
			}
		}, player.getId());
		return "playing";
	}

	private static void say(LocalPlayer player, String act, List<Double> n, List<Integer> mobs) {
		Session.accept(new Wire.RelicFx("charge_horn", act, 1, player.getId(), n, mobs, null));
	}
}
