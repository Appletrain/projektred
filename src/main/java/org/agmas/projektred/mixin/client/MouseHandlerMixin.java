package org.agmas.projektred.mixin.client;

import net.minecraft.client.MouseHandler;
import org.agmas.projektred.client.ProjektRedFearClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 恐惧期间冻结鼠标转向。
 *
 * turnPlayer(method_1606) 是原版把鼠标位移换算成玩家 yaw/pitch 的唯一入口，
 * 在它 HEAD 直接 cancel 就等于整段鼠标转向不执行——比事后覆盖 setYRot 干净，
 * 后者只是把结果改回去，pitch 会漏。
 *
 * 只拦转向，不拦点击：attack/use 走的是另一条路径。
 */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

	@Inject(method = "method_1606", at = @At("HEAD"), cancellable = true)
	private void projektred$lockMouseTurn(double d, CallbackInfo ci) {
		if (ProjektRedFearClient.isLocked()) {
			ci.cancel();
		}
	}
}
