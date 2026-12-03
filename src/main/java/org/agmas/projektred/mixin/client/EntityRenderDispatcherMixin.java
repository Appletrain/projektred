package org.agmas.projektred.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.agmas.projektred.client.ProjektRedFreeCam;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 自由视角期间不渲染本地玩家自己的模型。
 * javap 目标行: public <E extends class_1297> boolean method_3950(E, class_4604, double, double, double)
 * 第二参 class_4604 = Frustum，不是 class_238(AABB)。形参逐字照抄。
 *
 * 注意：这里打周期性日志会把 latest.log 冲到 1MB 以上，诊断完必须摘掉。
 * 真正让身体消失的是 firstperson 模组的假身体开关（见 ProjektRedFirstPersonLock），
 * 这个注入只负责原版那具。
 */
@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {


	@Inject(method = "method_3950", at = @At("HEAD"), cancellable = true)
	private void projektred$hideSelfInFreeCam(Entity entity, Frustum frustum, double x, double y, double z,
			CallbackInfoReturnable<Boolean> cir) {
		if (ProjektRedFreeCam.isActive()) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null && entity == mc.player) {
				cir.setReturnValue(false);
			}
		}
	}
}
