package de.testo.mods.mixin;

import de.testo.mods.PackMixerConfig;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Low fire: moves the burning overlay down. */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
	/**
	 * Low fire: Minecraft 26.2 builds the flames in buildFireQuad from the matrix of the screen; the flames get a
	 * matrix that is moved down (a copy, the screen's own matrix stays as it is).
	 */
	@ModifyArg(method = "buildFireQuad", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;buildSpriteQuad(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lorg/joml/Matrix4f;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;FFFFFI)V"), index = 1)
	private static Matrix4f packmixer$lowFire(Matrix4f m) {
		if (de.testo.mods.AutoTest.ENABLED) de.testo.mods.AutoTest.fireCalls++;
		if (!PackMixerConfig.settings().lowFire) return m;
		return new Matrix4f(m).translate(0.0F, (float) -PackMixerConfig.settings().fireOffset, 0.0F);
	}

	/** Totem pop: size of the totem that flies over the screen (the three arguments of its scale call). */
	@ModifyArg(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"), index = 0)
	private float packmixer$totemPopX(float v) {
		return v * (float) PackMixerConfig.settings().totemPopScale;
	}

	@ModifyArg(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"), index = 1)
	private float packmixer$totemPopY(float v) {
		return v * (float) PackMixerConfig.settings().totemPopScale;
	}

	@ModifyArg(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"), index = 2)
	private float packmixer$totemPopZ(float v) {
		return v * (float) PackMixerConfig.settings().totemPopScale;
	}
}
