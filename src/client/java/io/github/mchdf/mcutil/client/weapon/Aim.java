package io.github.mchdf.mcutil.client.weapon;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Scene;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Where a player's weapon is and what it points at. */
final class Aim {
	private static final float MARGIN = .3f;
	/** How far away what is under the crosshair usually is. */
	private static final double FAR = 14;

	private Aim() {
	}

	/** Where the weapon in the right hand sends its shot from. */
	static Vec3 muzzle(Body player) {
		return before(player, .30, 0, -.75).add(0, -.26, 0);
	}

	/** The way from there to what is under the crosshair. */
	static Vec3 way(Body player) {
		return Maths.unit(Maths.add(player.eye(), player.look(), FAR).subtract(muzzle(player)));
	}

	/** Whether the picture is what the one with the weapon sees with their own eyes. */
	static boolean seenByOwner(Scene scene) {
		return scene.own() && Minecraft.getInstance().options.getCameraType().isFirstPerson();
	}

	/** A place before a player's eyes: x to the right, y up, −z ahead. */
	static Vec3 before(Body player, double x, double y, double z) {
		Vec3 right = Maths.look(player.yaw() + Math.PI / 2, 0);
		Vec3 up = Maths.look(player.yaw(), player.pitch() + Math.PI / 2);
		return Maths.add(Maths.add(Maths.add(player.eye(), right, x), up, y), player.look(), -z);
	}

	/** The mob a player with this reach is about to strike, or null. */
	static @Nullable Body target(Scene scene, double reach) {
		Minecraft client = Minecraft.getInstance();
		Body me = scene.me();
		Entity player = client.level == null ? null : client.level.getEntity(me.id());
		if (player == null) {
			return null;
		}
		Vec3 way = me.look().scale(reach);
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(client.level, player, me.eye(), me.eye().add(way),
				player.getBoundingBox().expandTowards(way).inflate(1),
				entity -> entity instanceof LivingEntity mob && !(mob instanceof Player) && mob.isAlive() && mob.isPickable(), MARGIN);
		return hit == null ? null : scene.body(hit.getEntity().getId());
	}
}
