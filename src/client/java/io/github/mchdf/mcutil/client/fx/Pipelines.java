package io.github.mchdf.mcutil.client.fx;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import io.github.mchdf.mcutil.MCUtil;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.renderer.RenderPipelines;

/** The engine's draw calls as the graphics card knows them. The game compiles them whenever it loads its resources. */
final class Pipelines {
	static final GpuFormat HDR = GpuFormat.RGBA16_FLOAT;
	/** The block of {@link Uniforms}; every other uniform is a texture. */
	static final String FRAME = "Frame";
	private static final VertexFormat LIGHT_FORMAT = VertexFormat.builder(0)
			.addAttribute("Position", GpuFormat.RGB32_FLOAT)
			.addAttribute("UV0", GpuFormat.RG32_FLOAT)
			.addAttribute("Color", GpuFormat.RGBA32_FLOAT)
			.addAttribute("Style", GpuFormat.RGBA32_FLOAT)
			.addAttribute("Normal", GpuFormat.RGBA32_FLOAT)
			.build();
	private static final VertexFormat SOLID_FORMAT = VertexFormat.builder(0)
			.addAttribute("Position", GpuFormat.RGB32_FLOAT)
			.addAttribute("UV0", GpuFormat.RG32_FLOAT)
			.addAttribute("Color", GpuFormat.RGBA32_FLOAT)
			.addAttribute("Wash", GpuFormat.RGBA32_FLOAT)
			.addAttribute("Gone", GpuFormat.RG32_FLOAT)
			.build();

	/** Light of every {@link Style}, laid over what is there: its colour is added, its alpha takes away. */
	static final RenderPipeline LIGHT = add(builder("light", FRAME, "WorldDepth", "HandDepth")
			.withVertexShader(MCUtil.id("fx/light"))
			.withVertexBinding(0, LIGHT_FORMAT)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withColorTargetState(target(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, HDR)));
	static final RenderPipeline SOLID = add(builder("solid", FRAME, "Pictures")
			.withVertexShader(MCUtil.id("fx/solid"))
			.withVertexBinding(0, SOLID_FORMAT)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withDepthStencilState(DepthStencilState.DEFAULT)
			.withColorTargetState(ColorTargetState.DEFAULT));
	static final RenderPipeline BRIGHT = add(screen("bright", HDR, "From").withFragmentShader(MCUtil.id("fx/down")).withShaderDefine("BRIGHT"));
	static final RenderPipeline DOWN = add(screen("down", HDR, "From"));
	static final RenderPipeline UP = add(screen("up", HDR, "From").withColorTargetState(target(BlendFunction.ADDITIVE, HDR)));
	static final RenderPipeline BEFORE = add(screen("before", GpuFormat.RGBA8_UNORM, FRAME, "WorldDepth", "HandDepth")
			.withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, true)));
	static final RenderPipeline ROOM = add(screen("room", HDR, "Room"));
	static final RenderPipeline MERGE = add(screen("merge", HDR, FRAME, "Scene", "WorldDepth", "HandDepth", "Light"));
	static final RenderPipeline POST = add(screen("post", GpuFormat.RGBA8_UNORM, FRAME, "Picture", "Bloom", "Far", "Kept", "WorldDepth"));
	static final List<RenderPipeline> ALL = List.of(LIGHT, SOLID, BRIGHT, DOWN, UP, BEFORE, ROOM, MERGE, POST);

	private Pipelines() {
	}

	/** Makes the game know them; to be called before it loads its resources. */
	static void init() {
	}

	private static RenderPipeline add(RenderPipeline.Builder builder) {
		return RenderPipelines.registerOptional(builder.build());
	}

	private static RenderPipeline.Builder screen(String name, GpuFormat to, String... uniforms) {
		return builder(name, uniforms)
				.withVertexShader("core/screenquad")
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
				.withColorTargetState(new ColorTargetState(Optional.empty(), to, ColorTargetState.WRITE_ALL));
	}

	private static RenderPipeline.Builder builder(String name, String... uniforms) {
		BindGroupLayout.Builder layout = BindGroupLayout.builder();
		for (String uniform : uniforms) {
			layout.withUniform(uniform, uniform.equals(FRAME) ? UniformType.UNIFORM_BUFFER : UniformType.COMBINED_IMAGE_SAMPLER);
		}
		return RenderPipeline.builder()
				.withLocation(MCUtil.id("pipeline/fx/" + name))
				.withFragmentShader(MCUtil.id("fx/" + name))
				.withBindGroupLayout(layout.build())
				.withCull(false);
	}

	private static ColorTargetState target(BlendFunction blend, GpuFormat format) {
		return new ColorTargetState(Optional.of(blend), format, ColorTargetState.WRITE_ALL);
	}
}
