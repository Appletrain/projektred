package org.agmas.projektred.logic;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREWorldBlackoutComponent;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * 关灯延长的「陪绑」部分。
 *
 * 原版 playBlackoutSound 只在触发那一刻跑一次，给每个符合条件的玩家各塞
 * BLINDNESS 200 跳和 DARKNESS 200 跳，之后不再跟着条目走。所以我们把
 * BlackoutDetails.time 拉长，只续了灯，眼睛该亮还是亮。
 *
 * 这里把在场玩家身上已有的这两种效果拉长到跟条目同期：只调时长，不重新给，
 * 巫师自己那份 extendShadowDarkness 加的不会被重置成短时。
 *
 * 筛选与上游 SREWorldBlackoutComponent.isBlackoutExemptRole 保持一致，
 * 避免波及杀手、帮杀手中立、熄灯豁免角色（如魔术师）以及具备杀手透视的独立中立阵营。
 */
public final class ProjektRedBlackoutFx {

	/** 比条目多留一点，避免灯灭了眼睛还黑一瞬间 */
	private static final int SLACK = 20;

	private ProjektRedBlackoutFx() {
	}

	/** 把全场符合条件玩家的黑暗与失明续到 targetTicks，返回受影响人数 */
	public static int extendAll(ServerLevel level, int targetTicks) {
		if (level == null || targetTicks <= 0) return 0;
		SREGameWorldComponent game;
		try {
			game = SREGameWorldComponent.KEY.get(level);
		} catch (Throwable t) {
			return 0;
		}
		if (game == null) return 0;
		int n = 0;
		for (ServerPlayer p : level.players()) {
			if (!PlayerParticipation.isActive(p)) continue;
			SRERole role = game.getRole(p);
			if (role == null) continue;
			if (SREWorldBlackoutComponent.isBlackoutExemptRole(role, p)) continue;
			boolean a = push(p, MobEffects.BLINDNESS, targetTicks + SLACK);
			boolean b = push(p, MobEffects.DARKNESS, targetTicks + SLACK);
			if (a || b) n++;
		}
		return n;
	}

	/**
	 * 只拉长已有的那份，没有就不给——没被关灯波及的人不该因为我们续灯而突然黑屏。
	 */
	private static boolean push(ServerPlayer p, Holder<MobEffect> effect, int target) {
		MobEffectInstance cur = p.getEffect(effect);
		if (cur == null) return false;
		if (cur.getDuration() >= target) return false;
		p.addEffect(new MobEffectInstance(effect, target, cur.getAmplifier(),
				cur.isAmbient(), cur.isVisible(), cur.showIcon()));
		return true;
	}
}
