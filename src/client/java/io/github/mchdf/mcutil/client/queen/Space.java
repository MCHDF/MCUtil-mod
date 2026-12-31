package io.github.mchdf.mcutil.client.queen;

/** The place itself: how far the room has turned to glass and come apart, and what is to be seen beyond. */
final class Space {
	/** Seconds since the pieces of walls and ceiling came loose; less than 0 while the room is still closed. */
	double open = 10;
	/** How far the light that draws the engravings has run over floor, walls, ceiling and pillars; past 1 all of it is glass. */
	final double[] grow = {1.06, 1.06, 1.06, 1.06};
	/** The same for the inside of the doorway. */
	double hall = 1.1;
	/** How far the cubes far away have come, how much is to be seen of the edge of the field, the hours round the black sun, and how far the cubes have turned round the room. */
	final double[] far = {1, 1, 1, 0};
	/** The small cube that opens the room: x, y, z, and how large. And how it is turned. */
	final double[] key = {9.5, -.3, 9.5, 0};
	final double[] keyTurn = {0, 0};
	/** A ring of light that runs over all engravings: x, z of its middle, how far, how bright. */
	final double[] pulse = {9.5, 9.5, 0, 0};
	/** How bright the seams between the pieces are, and a light on all lines at once. */
	double seam = 1;
	double flash;
	/** How bright the room's own lamps still are, and how far the void's light has taken their place. */
	double warm;
	double cold = 1;
	/** The black sun: how much of it is there, how strongly it flashes, how much of the light round it, how much of the space at all. */
	final double[] hole = {1, 0, 1, 1};
}
