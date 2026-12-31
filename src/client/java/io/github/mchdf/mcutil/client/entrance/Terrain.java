package io.github.mchdf.mcutil.client.entrance;

import io.github.mchdf.mcutil.client.fx.Maths;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.jspecify.annotations.Nullable;

/**
 * The floor, walls and ceiling of a room, which turn into something else block by block and back again. Only this player's
 * game knows of it. For the server nothing has changed, so nothing may change for the player's feet either: whole blocks turn
 * into whole blocks that are neither slippery nor slow.
 */
final class Terrain {
	/** How long a block takes to heave itself out and settle again, and when on the way it has turned. */
	private static final double HEAVE = .42;
	private static final double TURNS = .5;
	/** What the server puts back in between, such as at the end of an attack, is turned again after so many seconds. */
	private static final double CHECK = .5;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	private static final float USUAL = .6f;

	private static final class Change {
		private final Cell cell;
		private final BlockState into;
		private double when;
		private boolean done;

		private Change(Cell cell, BlockState into, double when) {
			this.cell = cell;
			this.into = into;
			this.when = when;
		}
	}

	private final ClientLevel level;
	private final Place place;
	private final List<Change> changes = new ArrayList<>();
	private double t;
	private double checked;
	private boolean back;

	Terrain(ClientLevel level, Place place) {
		this.level = level;
		this.place = place;
	}

	/**
	 * Lets the room turn into something else: {@code into} says what a block becomes, null for nothing, and {@code when} after
	 * how many seconds.
	 */
	void turn(Function<Cell, @Nullable BlockState> into, ToDoubleFunction<Cell> when) {
		for (BlockPos pos : BlockPos.betweenClosed(place.low, place.high)) {
			BlockState was = level.getBlockState(pos);
			Direction out = whole(was, pos) ? out(pos) : null;
			if (out == null) {
				continue;
			}
			Vec3 at = place.here(Vec3.atCenterOf(pos));
			Cell cell = new Cell(pos.immutable(), was, out, at.x, at.y, at.z, Maths.hash(pos.getX() * 31.7 + pos.getY() * 17.3 + pos.getZ() * 7.9));
			BlockState block = into.apply(cell);
			if (block != null && block != was) {
				if (!whole(block, pos)) {
					throw new IllegalArgumentException("Not a block to walk on: " + block);
				}
				changes.add(new Change(cell, block, when.applyAsDouble(cell)));
			}
		}
	}

	/** Lamps stay what they are, or the room would go dark, and so does everything one could stumble over. */
	private boolean whole(BlockState block, BlockPos pos) {
		return block.isSolidRender() && block.isCollisionShapeFullBlock(level, pos) && !block.hasBlockEntity() && block.getLightEmission() == 0
				&& block.getBlock().getFriction() == USUAL && block.getBlock().getSpeedFactor() == 1 && block.getBlock().getJumpFactor() == 1;
	}

	/** The side it shows to the inside of the room, or null if it shows none. */
	private @Nullable Direction out(BlockPos pos) {
		for (Direction way : new Direction[] {Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) {
			BlockPos next = pos.relative(way);
			if (next.getX() > place.low.getX() && next.getX() < place.high.getX() && next.getY() > place.low.getY() && next.getY() < place.high.getY()
					&& next.getZ() > place.low.getZ() && next.getZ() < place.high.getZ() && !level.getBlockState(next).isSolidRender()) {
				return way;
			}
		}
		return null;
	}

	/** Moves on; blocks that burst out leave crumbs unless this is only catching up. */
	void step(double dt, boolean crumbs) {
		t += dt;
		for (Change change : changes) {
			if (!change.done && t >= change.when + HEAVE * TURNS) {
				change.done = true;
				put(change, !back);
				if (crumbs && change.cell.other(9) < .3) {
					crumble(change.cell, back ? change.cell.was() : change.into);
				}
			}
		}
		if (t > checked + CHECK) {
			checked = t;
			for (Change change : changes) {
				if (change.done && !back) {
					put(change, true);
				}
			}
		}
	}

	private void put(Change change, boolean turned) {
		BlockPos pos = change.cell.pos();
		BlockState from = turned ? change.cell.was() : change.into;
		// Whatever else stands there by now is the server's.
		if (level.getBlockState(pos) == from) {
			level.setBlock(pos, turned ? change.into : change.cell.was(), FLAGS);
		}
	}

	private void crumble(Cell cell, BlockState block) {
		Vec3 out = cell.out().getUnitVec3();
		Vec3 at = Vec3.atCenterOf(cell.pos()).add(out.scale(.6));
		for (int i = 0; i < 3; i++) {
			level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, block), at.x + Maths.rnd(-.4, .4), at.y + Maths.rnd(-.1, .3), at.z + Maths.rnd(-.4, .4),
					out.x * 2 + Maths.rnd(-1, 1), out.y * 2 + Maths.rnd(0, 1), out.z * 2 + Maths.rnd(-1, 1));
		}
	}

	/** The blocks that are just heaving themselves out. */
	void draw(Things things) {
		for (Change change : changes) {
			double u = (t - change.when) / HEAVE;
			if (u <= 0 || u >= 1) {
				continue;
			}
			Cell cell = change.cell;
			double high = Math.sin(u * Math.PI) * (cell.floor() ? .30 + .22 * cell.other(1) : .16 + .12 * cell.other(1));
			double lean = Math.sin(u * Math.PI) * .16;
			BlockPos pos = cell.pos();
			Vec3 out = cell.out().getUnitVec3();
			things.block(back ? cell.was() : change.into, new Matrix4d()
					.translate(pos.getX() + .5 + out.x * high, pos.getY() + .5 + out.y * high, pos.getZ() + .5 + out.z * high)
					.rotateX((cell.other(2) - .5) * lean).rotateY((cell.other(3) - .5) * lean).rotateZ((cell.other(4) - .5) * lean)
					.scale(.998).translate(-.5, -.5, -.5));
		}
	}

	/** Lets everything turn back into what it was, {@code when} saying after how many seconds from now. */
	void back(ToDoubleFunction<Cell> when) {
		changes.removeIf(change -> !change.done);
		back = true;
		for (Change change : changes) {
			change.done = false;
			change.when = t + when.applyAsDouble(change.cell);
		}
	}

	/** Whether all of it is what it was again. */
	boolean over() {
		return back && changes.stream().allMatch(change -> change.done && t > change.when + HEAVE);
	}

	/** Puts everything back at once. */
	void undo() {
		for (Change change : changes) {
			if (change.done != back) {
				put(change, false);
			}
		}
		changes.clear();
		back = true;
	}
}
