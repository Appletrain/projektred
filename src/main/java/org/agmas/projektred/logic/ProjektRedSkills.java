package org.agmas.projektred.logic;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.projektred.ProjektRed;
import org.agmas.projektred.game.roles.killer.ProjektRedRole;
import org.agmas.projektred.network.ProjektRedFreeCamPayload;

/**
 * 狼群技能：按下进自由视角选点，客户端确认后回传落点。
 *
 * 第一下必须返 false —— handler 返 false 是"我检查了、不执行、不吃冷却"，
 * 冷却改由回包那步按层数写进 SREAbilityPlayerComponent，用 setSkillCooldown。
 *
 * 窗口内再按一次不再被拒：服务端把 enter 包再发一遍，客户端收到时已经处于
 * 自由视角，就当成确认。这样"两次技能键"的操作说明才成立；防刷靠确认包那侧
 * 的 tryConsumeWindow() 一次性消费会话，改包连发也只会成功一次。
 */
public class ProjektRedSkills {

	public static final int FREECAM_TICKS = 20 * 30;
	/** 狼群技能冷却：45 秒，与层数无关 */
	public static final int WOLF_SKILL_COOLDOWN_SECONDS = 45;
	public static final net.minecraft.resources.ResourceLocation WOLF_SKILL_ID = ProjektRed.id("wolf_pack");

	/** 服务端记的自由视角窗口到期 tick，用来挡重复开，不只靠客户端 */
	private static final java.util.Map<java.util.UUID, Long> WINDOWS = new java.util.concurrent.ConcurrentHashMap<>();

	public static void clearWindows() {
		WINDOWS.clear();
	}

		/** 红是否还在自由视角窗口内。语音那边拿它当判据，不另存状态。 */
	public static boolean isInWindow(ServerPlayer sp) {
		if (sp == null) return false;
		Long until = WINDOWS.get(sp.getUUID());
		if (until == null) return false;
		return sp.level().getGameTime() < until;
	}

	public static void closeWindow(ServerPlayer sp) {
		if (sp != null) WINDOWS.remove(sp.getUUID());
	}

	public static void init() {
		RoleSkill.Definition def = RoleSkill.skill(
						WOLF_SKILL_ID,
						"skill.projektred.wolf_pack",
						ProjektRedSkills::onUse)
				.cooldownSeconds(WOLF_SKILL_COOLDOWN_SECONDS)
				.showOnHud(true)
				.build();

		RoleSkill.register(ProjektRedRole.PROJEKT_RED_ID, def);
	}

	private static boolean onUse(RoleSkill.RoleSkillContext ctx) {
		ServerPlayer sp = ctx.player();
		if (sp == null) return false;
		if (sp.isSpectator()) return false;
		long now = sp.level().getGameTime();
		Long until = WINDOWS.get(sp.getUUID());
		if (until != null && now < until) {
			// 窗口内再按一次 = 请求确认。客户端已经在自由视角里，收到 enter 包会走 confirm
			ServerPlayNetworking.send(sp, new ProjektRedFreeCamPayload(true, (int) (until - now)));
			return false;
		}
		WINDOWS.put(sp.getUUID(), now + FREECAM_TICKS);
		ServerPlayNetworking.send(sp, new ProjektRedFreeCamPayload(true, FREECAM_TICKS));
		return false;
	}

	/**
	 * 确认包的服务端授权：窗口存在且未过期、技能真的可用、会话只消费一次。
	 * 返回 false 时调用方必须什么都不做（不传送、不恐惧、不叠标记、不写冷却）。
	 */
	public static boolean tryConsumeWindow(ServerPlayer sp) {
		if (sp == null) return false;
		if (!sp.isAlive() || sp.isSpectator()) return false;
		long now = sp.level().getGameTime();
		Long until = WINDOWS.get(sp.getUUID());
		if (until == null || now >= until) {
			WINDOWS.remove(sp.getUUID());
			return false;
		}
		SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(sp);
		if (ability == null) return false;
		if (!ability.canUseSkill(WOLF_SKILL_ID)) return false;
		WINDOWS.remove(sp.getUUID());
		return true;
	}

	/** 传送成功后按当前层数写冷却 */
	public static void applyWolfCooldown(ServerPlayer sp) {
		if (sp == null) return;
		SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(sp);
		if (ability == null) return;
		int ticks = WOLF_SKILL_COOLDOWN_SECONDS * 20;
		ability.setSkillCooldown(WOLF_SKILL_ID, ticks);
		ability.sync();
	}
}
