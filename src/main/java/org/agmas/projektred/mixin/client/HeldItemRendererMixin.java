package org.agmas.projektred.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.agmas.projektred.client.ProjektRedFreeCam;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 自由视角期间不画第一人称的手与手持物。
 * method_22976 = renderHandsWithItems(float, PoseStack, MultiBufferSource.BufferSource, LocalPlayer, int)
 * 形参类型必须与 javap 打出的目标行逐字一致，差一个即 APPLY 阶段崩。
 */
@Mixin(ItemInHandRenderer.class)
public class HeldItemRendererMixin {

	@Inject(method = "method_22976", at = @At("HEAD"), cancellable = true)
	private void projektred$hideFirstPersonHand(float tickDelta, PoseStack poseStack,
			MultiBufferSource.BufferSource buffer, LocalPlayer player, int light, CallbackInfo ci) {
		if (ProjektRedFreeCam.isActive()) {
			ci.cancel();
		}
	}
}
