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
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.client.renderer.RenderPipelines;

/** The engine's draw calls as the graphics card knows them. The game compiles them whenever it loads its resources. */
public final class Pipelines {
	/** The block of {@link Uniforms}. */
	public static final String FRAME = "Frame";
	/** The block of {@link Stage}. */
	static final String STAGE = "Stage";
	/** The block of 공허의 여왕. */
	public static final String QUEEN = "Queen";
	private static final Set<String> BLOCKS = Set.of(FRAME, STAGE, QUEEN);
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
	private static final VertexFormat INK_FORMAT = VertexFormat.builder(0)
			.addAttribute("Position", GpuFormat.RGB32_FLOAT)
			.addAttribute("Spot", GpuFormat.RG32_FLOAT)
			.addAttribute("Kind", GpuFormat.RGBA32_FLOAT)
			.build();
	private static final VertexFormat FAR_FORMAT = VertexFormat.builder(0)
			.addAttribute("Position", GpuFormat.RGB32_FLOAT)
			.addAttribute("UV0", GpuFormat.RG32_FLOAT)
			.addAttribute("Color", GpuFormat.RGBA32_FLOAT)
			.addAttribute("Indoors", GpuFormat.RGBA32_FLOAT)
			.build();
	static final int INK_FLOATS = 9;
	static final int FAR_FLOATS = 13;
	/** The bosses with lines let into their rooms, and those whose rooms break open ({@code ink_…}, {@code sky_…}, {@code far_…}). */
	private static final List<String> INKED = List.of("gale_caster", "swamp_witch", "frost_hunter", "raid_chief", "fang_priest", "bastion_champion",
			"flame_watcher", "black_knight", "pale_tree", "deep_warden");
	private static final List<String> OPENED = List.of("black_knight", "pale_tree", "deep_warden");

	/** Light of every {@link Style}, laid over what is there: its colour is added, its alpha takes away. */
	static final RenderPipeline LIGHT = add(builder("fx/light", FRAME, "WorldDepth", "HandDepth")
			.withVertexBinding(0, LIGHT_FORMAT)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withColorTargetState(target(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, Target.HDR)));
	static final RenderPipeline SOLID = add(builder("fx/solid", FRAME, "Pictures")
			.withVertexBinding(0, SOLID_FORMAT)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withDepthStencilState(DepthStencilState.DEFAULT)
			.withColorTargetState(ColorTargetState.DEFAULT));
	static final RenderPipeline BRIGHT = add(screen("fx/bright", Target.HDR, "From").withFragmentShader(MCUtil.id("fx/down")).withShaderDefine("BRIGHT"));
	static final RenderPipeline DOWN = add(screen("fx/down", Target.HDR, "From"));
	static final RenderPipeline UP = add(screen("fx/up", Target.HDR, "From").withColorTargetState(target(BlendFunction.ADDITIVE, Target.HDR)));
	static final RenderPipeline MERGE = add(screen("fx/merge", Target.HDR, FRAME, "Scene", "WorldDepth", "HandDepth", "Light"));
	static final RenderPipeline POST = add(screen("fx/post", GpuFormat.RGBA8_UNORM, FRAME, "Picture", "Bloom", "Kept", "WorldDepth"));
	/** Only its depth is wanted, but OpenGL does not draw without a colour. */
	static final RenderPipeline FARTHEST = add(screen("fx/farthest", GpuFormat.RGBA8_UNORM, "From")
			.withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, true))
			.withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_NONE)));
	static final List<RenderPipeline> ALL = List.of(LIGHT, SOLID, BRIGHT, DOWN, UP, MERGE, POST, FARTHEST);

	/** Lines on floor, walls and ceiling, over the blocks that are drawn already. */
	static final Map<String, RenderPipeline> INKS = each(INKED, boss -> surface("fx/ink_" + boss, STAGE, "Lightmap")
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
			.withColorTargetState(target(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA, GpuFormat.RGBA8_UNORM)));
	/** What is behind everything beyond a hole; blocks and what is built there; and the depth of the hole itself. */
	static final Map<String, RenderPipeline> SKIES = each(OPENED, boss -> surface("fx/sky_" + boss, STAGE)
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
			.withColorTargetState(ColorTargetState.DEFAULT));
	static final Map<String, RenderPipeline> FARS = each(OPENED, boss -> builder("fx/far_" + boss, STAGE, "Blocks", "Lightmap")
			.withVertexShader(MCUtil.id("fx/far"))
			.withVertexBinding(0, FAR_FORMAT)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withDepthStencilState(DepthStencilState.DEFAULT)
			.withColorTargetState(ColorTargetState.DEFAULT));
	static final RenderPipeline LID = add(surface("fx/lid", STAGE)
			.withDepthStencilState(DepthStencilState.DEFAULT)
			.withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_NONE)));
	/** The same holes over a finished picture. */
	static final RenderPipeline WINDOW = add(surface("fx/window", STAGE, "Beyond", "WorldDepth")
			.withColorTargetState(ColorTargetState.DEFAULT));

	private Pipelines() {
	}

	/** Makes the game know them; to be called before it loads its resources. */
	static void init() {
	}

	/** Lets the game compile it with its resources. If that fails there is just no such pipeline. */
	public static RenderPipeline add(RenderPipeline.Builder builder) {
		return RenderPipelines.registerOptional(builder.build());
	}

	private static Map<String, RenderPipeline> each(List<String> bosses, Function<String, RenderPipeline.Builder> builder) {
		return bosses.stream().collect(Collectors.toUnmodifiableMap(boss -> boss, boss -> add(builder.apply(boss))));
	}

	/** Something that lies on the sides of blocks. */
	private static RenderPipeline.Builder surface(String name, String... uniforms) {
		return builder(name, uniforms)
				.withVertexShader(MCUtil.id("fx/ink"))
				.withVertexBinding(0, INK_FORMAT)
				.withPrimitiveTopology(PrimitiveTopology.QUADS);
	}

	/** One triangle over a whole picture. */
	public static RenderPipeline.Builder screen(String name, GpuFormat to, String... uniforms) {
		return builder(name, uniforms)
				.withVertexShader("core/screenquad")
				.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
				.withColorTargetState(new ColorTargetState(Optional.empty(), to, ColorTargetState.WRITE_ALL));
	}

	/**
	 * What every pipeline has. The name is where its shaders are, {@code folder/name}. Of the uniforms those named after a block
	 * of {@code shaders/include} are that block, {@code Frame}, {@code Stage} or {@code Queen}; every other one is a texture.
	 */
	public static RenderPipeline.Builder builder(String name, String... uniforms) {
		BindGroupLayout.Builder layout = BindGroupLayout.builder();
		for (String uniform : uniforms) {
			layout.withUniform(uniform, BLOCKS.contains(uniform) ? UniformType.UNIFORM_BUFFER : UniformType.COMBINED_IMAGE_SAMPLER);
		}
		return RenderPipeline.builder()
				.withLocation(MCUtil.id("pipeline/" + name))
				.withVertexShader(MCUtil.id(name))
				.withFragmentShader(MCUtil.id(name))
				.withBindGroupLayout(layout.build())
				.withCull(false);
	}

	public static ColorTargetState target(BlendFunction blend, GpuFormat format) {
		return new ColorTargetState(Optional.of(blend), format, ColorTargetState.WRITE_ALL);
	}
}
