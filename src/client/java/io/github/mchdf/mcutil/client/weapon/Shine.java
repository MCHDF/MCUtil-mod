package io.github.mchdf.mcutil.client.weapon;

import com.google.common.collect.MapMaker;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.mchdf.mcutil.MCUtil;
import io.github.mchdf.mcutil.client.ShaderPack;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.gui.Hud;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.object.projectile.TridentModel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/**
 * The light in the tier's colour that runs over a weapon from the third tier up, wherever its model is drawn: in
 * anybody's hand, and on a screen. It takes the place of the game's enchantment glint, which only stays where a
 * {@link ShaderPack} draws the weapon.
 */
public final class Shine {
	private static final int LOWEST = 3;
	/** How often it runs over the weapon in a second. */
	private static final double PACE = .34;
	/** The game's own way to draw an item, with the light added at its end. */
	private static final RenderPipeline PIPELINE = RenderPipelines.registerOptional(RenderPipeline.builder(RenderPipelines.ITEM_SNIPPET)
			.withLocation(MCUtil.id("pipeline/weapon/shine"))
			.withFragmentShader(MCUtil.id("weapon/shine"))
			.withColorTargetState(ColorTargetState.DEFAULT)
			.build());
	private static final Map<Weapon, Shine> SHINES = new HashMap<>();

	private final Light light;
	private final Map<Identifier, RenderType> types = new HashMap<>();
	/** The game's models with this light on them, for as long as the game keeps those. */
	private final Map<ItemQuads, ItemQuads> models = new MapMaker().weakKeys().makeMap();

	private Shine(Light light) {
		this.light = light;
	}

	/** Makes the game know how to draw it, before it loads its resources. */
	static void init() {
	}

	/** What runs over this item when it is drawn from {@code output}, or null if it is no weapon, of too low a tier, or left to a pack. */
	public static @Nullable Shine of(ItemStack item, ItemStackRenderState output) {
		Weapon weapon = isLeftToPack(output) ? null : Weapon.of(item);
		return weapon == null || weapon.tier() < LOWEST ? null : SHINES.computeIfAbsent(weapon, Shine::of);
	}

	/** Whether the game's glint makes way on this item. */
	public static boolean replacesGlint(ItemStack item, ItemStackRenderState output) {
		return Weapon.of(item) != null && !isLeftToPack(output);
	}

	/** Only items on a screen are tracked; all others are in the world. */
	private static boolean isLeftToPack(ItemStackRenderState output) {
		return ShaderPack.inUse() && !(output instanceof TrackingItemStackRenderState);
	}

	private static Shine of(Weapon weapon) {
		Light tone = weapon.tone(1);
		Light c = switch (weapon.family()) {
			case TRIDENT -> Hues.SEA.mix(tone, .5);
			case RESONANCE -> Hues.WAVE;
			default -> tone;
		};
		return new Shine(c.fade(.20 + .09 * (weapon.tier() - LOWEST)));
	}

	/** The same model with this light on it. */
	public ItemQuads on(ItemQuads model) {
		return models.computeIfAbsent(model, quads -> ItemQuads.split(quads.all().stream().map(this::on).toList()));
	}

	private BakedQuad on(BakedQuad quad) {
		BakedQuad.MaterialInfo old = quad.materialInfo();
		RenderType type = type(old.sprite().atlasLocation());
		return new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(),
				quad.packedUV0(), quad.packedUV1(), quad.packedUV2(), quad.packedUV3(), quad.direction(),
				new BakedQuad.MaterialInfo(old.sprite(), old.layer(), type, type, type, old.tintIndex(), old.shadeDirectionOverride(), old.lightEmission()));
	}

	/** The trident in a hand is not made of an item's quads. */
	public SpecialModelRenderer<?> on(TridentModel model) {
		return new ShiningTrident(model, type(TridentModel.TEXTURE));
	}

	private RenderType type(Identifier texture) {
		return types.computeIfAbsent(texture, key -> RenderType.create("mcutil_shine", RenderSetup.builder(PIPELINE)
				.withTexture("Sampler0", key)
				.useLightmap()
				.useOverlay()
				.setTextureTransform(new TextureTransform("mcutil_shine", this::now))
				.setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
				.createRenderSetup()));
	}

	/** What the shader wants to know, in the matrix the game would move an enchantment's glint with. */
	private Matrix4f now() {
		return new Matrix4f().zero()
				.m00(light.r()).m01(light.g()).m02(light.b()).m03(light.a())
				.m10((float) (Hud.now() * PACE % 1));
	}
}
