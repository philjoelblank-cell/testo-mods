package de.testo.mods.mixin;

import de.testo.mods.PackMixerConfig;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Low fire: moves the burning overlay down so you can see more. */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
	/**
	 * Low fire: moves the two flame pictures down. Changes the height of vanilla's own move of the flames
	 * (translate(x, -0.3, 0)), so it is certain to reach the flames.
	 */
	@ModifyArg(method = "renderFire", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"), index = 1)
	private static float packmixer$lowFireY(float y) {
		if (de.testo.mods.AutoTest.ENABLED) de.testo.mods.AutoTest.fireCalls++;
		if (PackMixerConfig.settings().lowFire) return y - (float) PackMixerConfig.settings().fireOffset;
		return y;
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
