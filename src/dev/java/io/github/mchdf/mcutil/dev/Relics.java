package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.Link;
import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Tries the plugin's relics without their graphics: says what the player does with one, as docs/relics.md lists it,
 * and shows what the plugin answers.
 */
final class Relics {
	private static final List<String> HEARD = new ArrayList<>();
	private static long last;

	private Relics() {
	}

	static void init() {
		Session.on(Wire.RelicFx.class, fx -> {
			long now = System.nanoTime();
			HEARD.add(String.format(Locale.ROOT, "+%.2f %s %s #%d who=%d n=%s mobs=%s%s", last == 0 ? 0 : (now - last) / 1e9, fx.relic(),
					fx.act(), fx.cast(), fx.who(), fx.n(), fx.mobs(), fx.text() == null ? "" : " \"" + fx.text().replace("\n", " | ") + '"'));
			last = now;
		});
	}

	/** What the plugin has sent since the last call, with the seconds since the message before each. */
	static String heard() {
		String text = HEARD.isEmpty() ? "nothing" : String.join("\n     ", HEARD);
		HEARD.clear();
		last = 0;
		return text;
	}

	/**
	 * {@code relic act numbers...}, where {@code look} stands for the direction the player looks in, and
	 * {@code ring}, {@code cut} and {@code bolt} for a whole stroke of the brush round it. The target is the mob
	 * nearest to the crosshair.
	 */
	static void use(String... words) {
		Vec3 look = Minecraft.getInstance().player.getLookAngle();
		List<Double> n = new ArrayList<>();
		for (int i = 2; i < words.length; i++) {
			switch (words[i]) {
				case "look" -> add(n, look);
				case "ring" -> stroke(n, 0, 20, at -> new double[] {Math.cos(at * 2 * Math.PI) * 0.3, Math.sin(at * 2 * Math.PI) * 0.3});
				case "cut" -> stroke(n, 1, 12, at -> new double[] {at * 1.2 - 0.6, 0});
				case "bolt" -> stroke(n, 2, 12, at -> new double[] {at < 0.35 ? -at : at > 0.65 ? 1 - at : at * 2 - 1, 0.6 - at * 1.2});
				default -> n.add(Double.parseDouble(words[i]));
			}
		}
		Link.send(new Wire.RelicUse(words[0], words[1], n, target(look)));
	}

	private interface Shape {
		double[] at(double done);
	}

	private static void stroke(List<Double> n, int shape, int points, Shape line) {
		Vec3 look = Minecraft.getInstance().player.getLookAngle();
		Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
		Vec3 up = right.cross(look);
		n.add((double) shape);
		for (int i = 0; i < points; i++) {
			double[] at = line.at((double) i / (points - 1));
			add(n, look.add(right.scale(at[0])).add(up.scale(at[1])).normalize());
		}
	}

	private static void add(List<Double> n, Vec3 direction) {
		n.addAll(List.of(direction.x, direction.y, direction.z));
	}

	private static int target(Vec3 look) {
		Minecraft client = Minecraft.getInstance();
		int target = -1;
		double nearest = 0.96;
		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity instanceof LivingEntity && entity != client.player) {
				double beside = entity.getBoundingBox().getCenter().subtract(client.player.getEyePosition()).normalize().dot(look);
				if (beside > nearest) {
					nearest = beside;
					target = entity.getId();
				}
			}
		}
		return target;
	}
}
