package org.agmas.projektred.mixin.client;

import net.minecraft.client.KeyMapping;
import org.agmas.projektred.client.ProjektRedFearClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 恐惧期间让移动键读出来是「没按下」。
 *
 * javap 目标行: public boolean method_1434()   -- 无参，只读 field_1653
 * 这是 isDown 的实体，也是唯一一个「这个键现在是不是按着」的判定。
 *
 * 不要注 method_1435(KeyMapping): 那是 same(other)，比较两个键是不是绑在同一个物理键上，
 * 与「按没按」无关。这一点已用字节码确认，SRE 自己的 MobEffectKeyMixin 注的也是
 * method_1434 / method_1436 / method_1417 三处，不含 1435。
 *
 * 两边都是「不要跑」的方向，谁先 cancel 都合意，不需要 priority。
 */
@Mixin(KeyMapping.class)
public class KeyMappingMixin {

	@Inject(method = "method_1434", at = @At("HEAD"), cancellable = true)
	private void projektred$fearBlockMove(CallbackInfoReturnable<Boolean> cir) {
		if (ProjektRedFearClient.blocks((KeyMapping) (Object) this)) {
			cir.setReturnValue(false);
		}
	}
}
