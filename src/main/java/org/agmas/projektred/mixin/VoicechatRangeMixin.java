package org.agmas.projektred.mixin;

import de.maxhenkel.voicechat.voice.server.ServerPlayerManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.agmas.projektred.game.roles.killer.ProjektRedRole;
import org.agmas.projektred.logic.ProjektRedSkills;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;

/**
 * 红进自由视角后，语音挑人那步把她一并带上。
 *
 * 衰减由客户端按主相机算，服务端只管发不发，所以这里补进集合就够。
 * 只在窗口内补：平时红跟普通玩家一样按本体位置收。
 *
 * 软依赖，voicechat 没装时这份配置整个不加载。
 */
@Mixin(ServerPlayerManager.class)
public class VoicechatRangeMixin {

	@Inject(method = "getPlayersInRange", at = @At("RETURN"), cancellable = true)
	private static void projektred$keepFreeCamRed(ServerLevel level, Vec3 pos, double range,
			Predicate<ServerPlayer> filter, CallbackInfoReturnable<Collection<ServerPlayer>> cir) {
		try {
			Collection<ServerPlayer> original = cir.getReturnValue();
			if (original == null || level == null) return;
			List<ServerPlayer> out = null;
			for (ServerPlayer p : level.players()) {
				if (!ProjektRedSkills.isInWindow(p)) continue;
				var world = io.wifi.starrailexpress.cca.SREGameWorldComponent.getInstance(p);
				if (world == null) continue;
				if (!world.isRole(p, ProjektRedRole.PROJEKT_RED)) continue;
				if (filter != null && !filter.test(p)) continue;
				if (original.contains(p)) continue;
				if (out == null) out = new ArrayList<>(original);
				out.add(p);
			}
			if (out != null) cir.setReturnValue(out);
		} catch (Throwable ignored) {
		}
	}
}
