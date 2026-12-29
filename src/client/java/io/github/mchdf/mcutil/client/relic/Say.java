package io.github.mchdf.mcutil.client.relic;

import io.github.mchdf.mcutil.client.Link;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Says to the plugin what the player does with the relic they wear. */
final class Say {
	/** No relic reaches farther, lightning_rod's 24 blocks included. */
	private static final double REACH = 26;
	/** How far beside a mob still counts, in blocks; the plugin allows for more. */
	private static final float MARGIN = .3f;

	private Say() {
	}

	static void what(String relic, String act, double... n) {
		List<Double> numbers = new ArrayList<>(n.length);
		for (double number : n) {
			numbers.add(number);
		}
		Link.send(new Wire.RelicUse(relic, act, numbers, -1));
	}

	/** With the direction the player looks in, the mob under the crosshair, and then {@code more}. */
	static void where(String relic, String act, double... more) {
		LocalPlayer player = Minecraft.getInstance().player;
		Vec3 look = player.getLookAngle();
		List<Double> numbers = new ArrayList<>(List.of(look.x, look.y, look.z));
		for (double number : more) {
			numbers.add(number);
		}
		Link.send(new Wire.RelicUse(relic, act, numbers, target(player)));
	}

	/** The entity id of the mob under the crosshair, behind walls too, or -1. The plugin decides whether it can be reached. */
	static int target(LocalPlayer player) {
		Vec3 from = player.getEyePosition();
		Vec3 way = player.getLookAngle().scale(REACH);
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, from, from.add(way),
				player.getBoundingBox().expandTowards(way).inflate(1),
				entity -> entity instanceof LivingEntity living && living.isAlive() && entity.isPickable(), MARGIN);
		return hit == null ? -1 : hit.getEntity().getId();
	}
}
