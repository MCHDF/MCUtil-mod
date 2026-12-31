package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Pipelines.FRAME;
import static io.github.mchdf.mcutil.client.fx.Pipelines.QUEEN;
import static io.github.mchdf.mcutil.client.fx.Pipelines.target;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import io.github.mchdf.mcutil.MCUtil;
import io.github.mchdf.mcutil.client.fx.Pipelines;
import io.github.mchdf.mcutil.client.fx.Target;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Her and the void's draw calls as the graphics card knows them; {@link Painter} says what comes when. */
final class Programs {
	private static final VertexFormat ENGRAVING_FORMAT = VertexFormat.builder(0)
			.addAttribute("Position", GpuFormat.RG32_FLOAT)
			.addAttribute("Box", GpuFormat.RGBA32_FLOAT)
			.addAttribute("Kind", GpuFormat.RG32_FLOAT)
			.build();
	private static final VertexFormat SHELL_FORMAT = VertexFormat.builder(0)
			.addAttribute("Position", GpuFormat.RGB32_FLOAT)
			.addAttribute("Normal", GpuFormat.RGB32_FLOAT)
			.addAttribute("Glyph", GpuFormat.RGB32_FLOAT)
			.addAttribute("Spot", GpuFormat.RGBA32_FLOAT)
			.addAttribute("Piece", GpuFormat.RGBA32_FLOAT)
			.addAttribute("Motion", GpuFormat.RGBA32_FLOAT)
			.build();
	private static final VertexFormat BODY_FORMAT = VertexFormat.builder(0)
			.addAttribute("Position", GpuFormat.RGB32_FLOAT)
			.addAttribute("Normal", GpuFormat.RGB32_FLOAT)
			.addAttribute("Spot", GpuFormat.RGBA32_FLOAT)
			.addAttribute("Box", GpuFormat.RGBA32_FLOAT)
			.addAttribute("Look", GpuFormat.RGBA32_FLOAT)
			.addAttribute("Kind", GpuFormat.RG32_FLOAT)
			.build();
	private static final VertexFormat LIGHT_FORMAT = VertexFormat.builder(0)
			.addAttribute("Position", GpuFormat.RGB32_FLOAT)
			.addAttribute("UV0", GpuFormat.RG32_FLOAT)
			.addAttribute("Color", GpuFormat.RGBA32_FLOAT)
			.addAttribute("Style", GpuFormat.RGBA32_FLOAT)
			.addAttribute("Normal", GpuFormat.RGB32_FLOAT)
			.build();
	/** The corners of an engraving: place 2, box 4, kind and seed 2. */
	static final int ENGRAVING_FLOATS = 8;

	/** What stands before the rest, and what is only to be seen where it does; and what is mirrored in the floor, which lies behind the floor. */
	private static final DepthStencilState SOLID = DepthStencilState.DEFAULT;
	private static final DepthStencilState SEEN = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
	private static final DepthStencilState BEHIND = new DepthStencilState(CompareOp.LESS_THAN, false);
	private static final ColorTargetState FULL = new ColorTargetState(Optional.empty(), Target.HDR, ColorTargetState.WRITE_ALL);
	private static final ColorTargetState OVER = target(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, Target.HDR);
	private static final ColorTargetState ADDED = target(BlendFunction.ADDITIVE, Target.HDR);

	private static final List<RenderPipeline> ALL = new ArrayList<>();

	/** The stars, painted once, and those of the white void, painted anew; the two sheets of engravings, and their smaller sizes. */
	static final RenderPipeline VAULT = add(cover("queen/vault", QUEEN).withColorTargetState(FULL));
	static final RenderPipeline AWAKE_VAULT = add(Pipelines.builder("queen/awake_vault", QUEEN).withPrimitiveTopology(PrimitiveTopology.TRIANGLES).withColorTargetState(FULL));
	static final RenderPipeline ROOM_SHEET = add(sheet("queen/engraving_room").withShaderDefine("ROOM"));
	static final RenderPipeline HER_SHEET = add(sheet("queen/engraving_hers"));
	static final RenderPipeline SHRINK = add(Pipelines.screen("queen/shrink", GpuFormat.RGBA8_UNORM, "From"));

	/** The room and what is beyond it: pieces, sky, the sky of the white void, alone or as the wave brings it, and glass one sees through. */
	static final RenderPipeline SHELL = add(shell("queen/shell").withDepthStencilState(SOLID).withColorTargetState(FULL));
	static final RenderPipeline SKY = add(cover("queen/sky", QUEEN, "Vault").withDepthStencilState(SEEN).withColorTargetState(FULL));
	static final RenderPipeline AWAKE_SKY = add(awakeSky("queen/awake_sky").withColorTargetState(FULL));
	static final RenderPipeline AWAKE_SKY_COMING = add(awakeSky("queen/awake_sky_coming").withShaderDefine("COMING").withColorTargetState(OVER));
	static final RenderPipeline PANE = add(shell("queen/pane").withDepthStencilState(SOLID).withColorTargetState(OVER));

	/** Her: first as the floor mirrors her, then the light on the floor, then herself. */
	static final RenderPipeline BODY_BELOW = add(body("queen/body_below").withShaderDefine("MIRROR").withDepthStencilState(BEHIND).withColorTargetState(ADDED));
	static final RenderPipeline LIGHT_BELOW = add(awake("queen/awake_light_below").withShaderDefine("MIRROR").withDepthStencilState(BEHIND));
	static final RenderPipeline HEAD_BELOW = add(head("queen/head_below").withShaderDefine("MIRROR").withDepthStencilState(BEHIND));
	static final RenderPipeline FLOOR = add(floor("queen/floor"));
	static final RenderPipeline AWAKE_FLOOR = add(floor("queen/awake_floor"));
	static final RenderPipeline BODY = add(body("queen/body").withDepthStencilState(SOLID).withColorTargetState(FULL));
	static final RenderPipeline VEIL = add(body("queen/veil").withDepthStencilState(SEEN).withColorTargetState(OVER));
	static final RenderPipeline LIGHT_BEHIND = add(awake("queen/awake_light").withDepthStencilState(SEEN));
	static final RenderPipeline HEAD = add(head("queen/head").withDepthStencilState(SEEN));

	/** How all of that comes into the game's picture; the names in {@link io.github.mchdf.mcutil.client.fx.Realm} are the same. */
	static final RenderPipeline COMPOSE = add(Pipelines.screen("queen/compose", GpuFormat.RGBA8_UNORM, QUEEN, "Place", "PlaceDepth").withDepthStencilState(SOLID));
	/** Only its depth is wanted, but OpenGL does not draw without a colour. */
	static final RenderPipeline DEPTH = add(depth("queen/depth"));
	static final RenderPipeline FILL = add(fill("queen/fill"));
	/** The same where a shader pack draws the world, and nothing of the void is in the game's picture yet. */
	static final RenderPipeline DEPTH_LATE = add(depth("queen/depth_late").withShaderDefine("LATE"));
	static final RenderPipeline FILL_LATE = add(fill("queen/fill_late").withShaderDefine("LATE"));
	static final RenderPipeline LIGHT = add(light("queen/light"));
	static final RenderPipeline LIGHT_OVER = add(light("queen/light_over").withShaderDefine("OVER"));
	static final RenderPipeline LIGHT_BEFORE = add(awake("queen/awake_light_before", "WorldDepth", "HandDepth").withShaderDefine("FRONT"));
	static final RenderPipeline MERGE = add(merge("queen/merge", QUEEN, FRAME, "Scene", "WorldDepth", "HandDepth", "PlaceDepth", "Light", "Bloom"));
	static final RenderPipeline MERGE_APART = add(merge("queen/merge_apart", QUEEN, FRAME, "Scene", "WorldDepth", "HandDepth", "PlaceDepth", "Light", "Bloom", "Apart")
			.withShaderDefine("APART"));

	private Programs() {
	}

	/** Makes the game know them; to be called before it loads its resources. */
	static void init() {
	}

	/** The first one that the game could not compile, or null if all of them work. */
	static @Nullable RenderPipeline broken() {
		return ALL.stream().filter(one -> RenderSystem.getCompiledPipelineNullable(one) == null).findFirst().orElse(null);
	}

	private static RenderPipeline add(RenderPipeline.Builder builder) {
		RenderPipeline pipeline = Pipelines.add(builder);
		ALL.add(pipeline);
		return pipeline;
	}

	/** One triangle over the whole picture, behind everything. */
	private static RenderPipeline.Builder cover(String name, String... uniforms) {
		return Pipelines.builder(name, uniforms)
				.withVertexShader(MCUtil.id("queen/cover"))
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES);
	}

	private static RenderPipeline.Builder awakeSky(String name) {
		return shaders(Pipelines.builder(name, QUEEN, "Vault"), "awake_sky", "awake_sky")
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
				.withDepthStencilState(SEEN);
	}

	private static RenderPipeline.Builder sheet(String name) {
		return Pipelines.builder(name, QUEEN)
				.withVertexShader(MCUtil.id("queen/engraving"))
				.withVertexBinding(0, ENGRAVING_FORMAT)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				.withColorTargetState(ColorTargetState.DEFAULT);
	}

	private static RenderPipeline.Builder shell(String name) {
		return shaders(Pipelines.builder(name, QUEEN, "Vault", "Sheet"), "shell", "shell")
				.withVertexBinding(0, SHELL_FORMAT)
				.withPrimitiveTopology(PrimitiveTopology.QUADS);
	}

	private static RenderPipeline.Builder body(String name) {
		return shaders(Pipelines.builder(name, QUEEN, "Vault", "Sheet"), "body", "body")
				.withVertexBinding(0, BODY_FORMAT)
				.withPrimitiveTopology(PrimitiveTopology.QUADS);
	}

	private static RenderPipeline.Builder head(String name) {
		return shaders(Pipelines.builder(name, QUEEN, "Vault"), "head", "head")
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
				.withColorTargetState(OVER);
	}

	private static RenderPipeline.Builder floor(String name) {
		return Pipelines.builder(name, QUEEN)
				.withVertexShader(MCUtil.id("queen/floor"))
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
				.withDepthStencilState(SEEN)
				.withColorTargetState(OVER);
	}

	private static RenderPipeline.Builder awake(String name, String... textures) {
		List<String> uniforms = new ArrayList<>(List.of(textures));
		uniforms.addFirst(QUEEN);
		return shaders(Pipelines.builder(name, uniforms.toArray(String[]::new)), "awake_light", "awake_light")
				.withVertexBinding(0, LIGHT_FORMAT)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				.withColorTargetState(OVER);
	}

	private static RenderPipeline.Builder light(String name) {
		return Pipelines.builder(name, QUEEN, FRAME, "WorldDepth", "HandDepth")
				.withVertexShader(MCUtil.id("queen/light"))
				.withFragmentShader(MCUtil.id("fx/light"))
				.withVertexBinding(0, LIGHT_FORMAT)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				.withColorTargetState(OVER);
	}

	private static RenderPipeline.Builder depth(String name) {
		return Pipelines.screen(name, Target.HDR, QUEEN, "GameDepth", "PlaceDepth").withFragmentShader(MCUtil.id("queen/depth"))
				.withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, true))
				.withColorTargetState(new ColorTargetState(Optional.empty(), Target.HDR, ColorTargetState.WRITE_NONE));
	}

	private static RenderPipeline.Builder fill(String name) {
		return Pipelines.screen(name, Target.HDR, QUEEN, "Scene", "WorldDepth", "HandDepth", "Place", "PlaceDepth").withFragmentShader(MCUtil.id("queen/fill"));
	}

	private static RenderPipeline.Builder merge(String name, String... uniforms) {
		return Pipelines.screen(name, Target.HDR, uniforms).withFragmentShader(MCUtil.id("queen/merge"));
	}

	private static RenderPipeline.Builder shaders(RenderPipeline.Builder builder, String vertex, String fragment) {
		return builder.withVertexShader(MCUtil.id("queen/" + vertex)).withFragmentShader(MCUtil.id("queen/" + fragment));
	}
}
