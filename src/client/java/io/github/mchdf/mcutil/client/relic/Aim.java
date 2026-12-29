package io.github.mchdf.mcutil.client.relic;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Maths;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The first thing a line of sight meets, for what is drawn while a player aims; the plugin looks for itself.
 *
 * @param mob the mob's entity id, or -1 for a block
 * @param at the middle of the mob or the point on the block
 * @param normal which way the block's side faces
 */
record Aim(int mob, Vec3 at, Vec3 normal) {
	/** What this player looks at within {@code reach} blocks, or null. */
	static @Nullable Aim of(Body eyes, double reach) {
		ClientLevel level = Minecraft.getInstance().level;
		Entity player = level == null ? null : level.getEntity(eyes.id());
		if (player == null) {
			return null;
		}
		Vec3 from = eyes.eye();
		Vec3 way = eyes.look().scale(reach);
		BlockHitResult wall = level.clip(new ClipContext(from, from.add(way), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		EntityHitResult met = ProjectileUtil.getEntityHitResult(level, player, from, wall.getLocation(),
				player.getBoundingBox().expandTowards(way).inflate(1), entity -> entity instanceof Mob mob && mob.isAlive() && mob.isPickable(), Say.MARGIN);
		if (met != null) {
			Entity mob = met.getEntity();
			return new Aim(mob.getId(), mob.position().add(0, mob.getBbHeight() * .56, 0), Maths.UP);
		}
		return wall.getType() == HitResult.Type.MISS ? null : new Aim(-1, wall.getLocation(), wall.getDirection().getUnitVec3());
	}

	/** Two directions in the plane of a block's side, for what lies flat on it. */
	static Vec3[] plane(Vec3 normal) {
		return Math.abs(normal.y) > .5 ? new Vec3[] {new Vec3(1, 0, 0), new Vec3(0, 0, 1)}
				: new Vec3[] {new Vec3(Math.abs(normal.z), 0, Math.abs(normal.x)), Maths.UP};
	}
}
