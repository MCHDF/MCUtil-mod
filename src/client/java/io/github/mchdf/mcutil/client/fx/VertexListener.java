package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;

/** Takes in what the game's renderers draw, so that it can be used for something else. Passes over all that is not overridden. */
abstract class VertexListener implements VertexConsumer {
	@Override
	public VertexConsumer addVertex(float x, float y, float z) {
		return this;
	}

	@Override
	public VertexConsumer setColor(int r, int g, int b, int a) {
		return this;
	}

	@Override
	public VertexConsumer setColor(int color) {
		return this;
	}

	@Override
	public VertexConsumer setUv(float u, float v) {
		return this;
	}

	@Override
	public VertexConsumer setUv1(int u, int v) {
		return this;
	}

	@Override
	public VertexConsumer setUv2(int u, int v) {
		return this;
	}

	@Override
	public VertexConsumer setUv3(float u, float v) {
		return this;
	}

	@Override
	public VertexConsumer setNormal(float x, float y, float z) {
		return this;
	}

	@Override
	public VertexConsumer setLineWidth(float width) {
		return this;
	}
}
