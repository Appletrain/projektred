package org.agmas.projektred.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import org.agmas.projektred.logic.ProjektRedUpgrade;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 处决模式（袖剑强化）附带脚步屏蔽：买了强化的红，别人听不见他的脚步声。
 *
 * 为什么在服务端这一层拦：
 * 别人的脚步声是服务端 playStepSound 里 level.playSound(null, ...) 按坐标广播出去的；
 * 而自己听到的那份是客户端本地自己算的，不经过服务端。所以只在服务端取消，
 * 观感正好是"别人听不见，自己照常听得见"，不用改任何发包逻辑。
 *
 * 判定只认 ServerPlayer：客户端 LocalPlayer 走同一个方法，放行即可。
 */
@Mixin(Entity.class)
public abstract class ProjektRedSilentStepMixin {

	@Inject(method = "playStepSound(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
			at = @At("HEAD"), cancellable = true)
	private void projektred$silenceStep(BlockPos pos, BlockState state, CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		if (!(self instanceof ServerPlayer sp)) return;
		if (!ProjektRedUpgrade.has(sp)) return;
		ci.cancel();
	}
}
