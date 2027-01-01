package io.github.mchdf.mcutil.client.queen;

import io.github.mchdf.mcutil.net.QueenActs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Everything about her that can move, as it stands at this moment. */
final class Queen {
	/** The eye that is her head. */
	static final class Head {
		/** 1 while it is the black sun in the sky, 0 once it has come down to her. */
		double sky = 1;
		double r = Shape.EYE_R;
		/** How far the lid is open. */
		double open;
		/** Where it looks, against where her head points: to the side and up, −1 to 1. */
		final double[] gaze = new double[2];
		/** How narrow the pupil is; past 1 it is the black hole. */
		double narrow;
		double charge;
		double hurt;
		double eclipse;
		double beam;
		/** How far from its place it is. */
		final double[] off = new double[3];
	}

	/** Where a crystal of her crown is. */
	enum Where {
		/** It does not belong to her yet: one of the hours round the black sun. */
		SKY,
		/** On its way to the crown, {@link Crystal#u} from 0 to 1. */
		FLY, CROWN,
		/** On its way down to a place on the floor. */
		FALL, STUCK,
		/** Struck back, on its way to her. */
		BACK, GONE,
		/** Awake: on its way to stand upright on the floor, and standing there. */
		MOVE, POST
	}

	static final class Crystal {
		Where at = Where.SKY;
		double u;
		/** 0 in the crown, 1 in the ring round the awakened eye. */
		double wheel;
		/** How bright its lines are besides. */
		double hot;
		/** How far it has crumbled. */
		double gone;
		/** Where it falls or stands. */
		double x;
		double z;
		/** Seconds until it is down, and how many that were in all. */
		double left;
		double all;
		double age;
		/** Seconds it sticks in the floor. */
		double stay = QueenActs.STAYS;
		/** Seconds until it comes back into the crown. */
		double wait;
		/** Whether it keeps the old teal in the white void, because it can be struck back. */
		boolean calm;
		/** Its foot, the way it points and its side; and where it set out from and goes to. */
		Vec3 p = Vec3.ZERO;
		Vec3 d = new Vec3(0, -1, 0);
		Vec3 s = new Vec3(1, 0, 0);
		Vec3 from = Vec3.ZERO;
		Vec3 to = Vec3.ZERO;
		Vec3 d0 = Vec3.ZERO;
		double tall = 2.7;
		double wide = .25;
	}

	/** One plate of the dress: {@code u} how far it has flown to her, {@code off} how far it has fallen from her. */
	static final class Plate {
		double u;
		double off;
		double hot;
		double rest;
	}

	static final class Heart {
		/** How far it has risen to her out of the floor, from {@link #from}. */
		double u;
		double bare;
		double hurt;
		/** Whether there is nothing of it, 1, and how large it is against its size where it hangs alone. */
		double gone;
		double grow = 1;
		boolean calm;
		final Vec3 from = new Vec3(9.5, .1, 9.5);
		/** Where it hangs if that is not in her breast. */
		@Nullable Vec3 at;
	}

	/** A hand of hers: a cube that comes apart into eight. */
	static final class Hand {
		double u;
		double open;
		/** How far it reaches outwards, up and ahead. */
		final double[] reach = new double[3];
		double roll;
		/** Where it is, once it has been built. */
		Vec3 p = Vec3.ZERO;
	}

	/** The star of eight blades round the awakened eye. */
	static final class Halo {
		double open;
		double turn;
		double charge;
		/** Which great blade is drawn first, which are in their place, and how far it was open before. */
		int first;
		int locked;
		double was;
		/** How far they are thrust out at the moment. */
		double stab;
	}

	/** The box that closes round somebody. */
	static final class Box {
		double x;
		double z;
		double size = 3.5;
		/** The walls in the order of {@link QueenActs#boxWall}. */
		final double[] up = new double[4];
		double lid;
		double crack;
		double hot;
		double gone;
	}

	/** A splinter: a flat piece with its middle, its two edges, and the part of the engraving on it. */
	static final class Shard {
		Vec3 at;
		final Vec3 a;
		final Vec3 b;
		final double[] rect;
		Vec3 v;
		final Vec3 axis;
		final double spin;
		final double life;
		final int id;
		double age;

		Shard(Vec3 at, Vec3 a, Vec3 b, double[] rect, Vec3 v, Vec3 axis, double spin, double life, int id) {
			this.at = at;
			this.a = a;
			this.b = b;
			this.rect = rect;
			this.v = v;
			this.axis = axis;
			this.spin = spin;
			this.life = life;
			this.id = id;
		}
	}

	double x = QueenActs.MIDDLE;
	double y;
	double z = QueenActs.HOME_Z;
	/** Which way she is turned, 0 towards the doorway. */
	double turn;
	final double[] lag = new double[2];
	double spin;
	double twist;
	double spread;
	double bow;
	double up;
	double collar;
	/** How far the ring round the awakened eye has turned. */
	double wheel;
	double face;
	final Head head = new Head();
	final Crystal[] crown = new Crystal[12];
	final Plate[] gown = new Plate[Shape.PLATES.size()];
	double fins;
	final Heart heart = new Heart();
	final Hand[] hands = {new Hand(), new Hand()};
	final Halo halo = new Halo();
	/** How far she is the black hole. */
	double hole;
	/** 1 from the moment on in which the white void comes out of her. */
	double awake;
	double veil;
	/** A band of light that runs down her: how high it is, and since when a new one runs, or less than 0. */
	double band = -9;
	double bandAt = -1;
	double light;
	double flash;
	final List<Shard> shards = new ArrayList<>();
	@Nullable Box box;
	/** Where her heart was last; null as long as she has none. */
	@Nullable Vec3 heartP;

	Queen() {
		for (int i = 0; i < crown.length; i++) {
			crown[i] = new Crystal();
		}
		for (int i = 0; i < gown.length; i++) {
			gown[i] = new Plate();
		}
	}
}
