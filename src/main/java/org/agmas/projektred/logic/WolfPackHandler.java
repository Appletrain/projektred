package org.agmas.projektred.logic;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Set;

/**
 * 狼群：传送 + 恐惧 + 打标记
 *
 * 黑屏用原版 DARKNESS，不走 Legion 的 TOTAL_DARKNESS——那个类在 legion 里，
 * 本项目不依赖 legion，硬引会在服务端启动时 NoClassDefFoundError。
 */
public class WolfPackHandler {

	public static final double RANGE = 20.0;
	public static final double FEAR_RADIUS = 8.0;
	/** 恐惧总时长 3 秒，整段全黑。解锁后另有 2 秒渐亮，那段不算恐惧期（见 ProjektRedFearClient.FADE_TICKS） */
	public static final int FEAR_TICKS = 60;
	/** 落点向下偏移的格数 */
	private static final double DROP_HEIGHT = 1.62;
	/** 落点装不下时最多往上抬几格 */

	private static final Logger LOGGER = LoggerFactory.getLogger("projektred");

	private WolfPackHandler() {
	}

	/** 从 pos 竖直向下找可站立的地面，找不到返 null */
	/**
	 * 落点整体能不能装下这个人：把玩家碰撞箱平移到该点，与方块相交就不行。
	 *
	 * 射线只保证视线通畅、中心列只保证脚下与头顶两格，都不覆盖身体宽度；
	 * 斜着贴墙选点时半个身子会插进方块里。这里按箱子复核，不合格就往上找。
	 */
	/** 从眼睛朝目标点夹一条射线，命中方块则退到命中点前 0.35 格，再竖直落到地面 */
	/**
	 * 落点处理：只按视线方向截到技能范围内，其余一律不判。
	 *
	 * 主人 11-18 01:05 裁定「去掉各种限制，直接强制传送到自由视角位置」——
	 * 不做方块射线、不找地面、不按身体宽度复核、不往上抬，选哪就落哪。
	 * 落点若在方块里，由原版碰撞自行把人推出来；落点在虚空里就真的落进虚空。
	 */
	public static Vec3 clampTarget(ServerPlayer sp, Vec3 want) {
		Vec3 from = sp.getEyePosition();
		Vec3 dir = want.subtract(from);
		Vec3 at = want;
		if (dir.length() > RANGE) {
			at = from.add(dir.normalize().scale(RANGE));
		}
		// 落点整体下移一格：自由视角选点时准星通常落在目标方块面上，直接落会站到方块顶上
		return at.subtract(0.0, DROP_HEIGHT, 0.0);
	}

	/** 传送 + 落地恐惧。返回是否成功 */
	public static boolean teleport(ServerPlayer sp, Vec3 want) {
		Vec3 target = clampTarget(sp, want);
		if (target == null) return false;
		if (!(sp.level() instanceof ServerLevel sl)) return false;
		boolean ok = sp.teleportTo(sl, target.x, target.y, target.z,
				Set.of(), sp.getYRot(), sp.getXRot());
		if (!ok) {
			// 落点被别人占住时 teleportTo 会返 false；强制传送绕过占位检查直接落过去，
			// 重叠由原版碰撞自己推开。
			if (sp.connection == null) return false;
			sp.connection.teleport(target.x, target.y, target.z, sp.getYRot(), sp.getXRot());
		}
		sp.resetFallDistance();
		if (sp.level() instanceof ServerLevel sl2) {
			sl2.playSound(null, target.x, target.y, target.z,
					org.agmas.projektred.init.ModSounds.WOLF_TELEPORT,
					net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
		}

		sp.hurtMarked = true;
		ProjektRedSkills.closeWindow(sp);

		SREGameWorldComponent world = SREGameWorldComponent.getInstance(sp);
		Level level = sp.level();
		AABB box = sp.getBoundingBox().inflate(FEAR_RADIUS);
		List<Player> near = level.getEntitiesOfClass(Player.class, box);
		int affected = 0;
		java.util.List<java.util.UUID> feared = new java.util.ArrayList<>();
		for (Player p : near) {
			if (!(p instanceof ServerPlayer other)) continue;
			if (other.getUUID().equals(sp.getUUID())) continue;
			// 包围盒只是粗筛，按球形距离复核（眼睛对眼睛）：对角方向会多覆盖出整整一格
			if (other.getEyePosition().distanceToSqr(sp.getEyePosition()) > FEAR_RADIUS * FEAR_RADIUS) {
				continue;
			}
			// 判不出阵营就跳过这个人：宁可少恐惧一个，也不误伤杀手队友
			if (world == null) continue;
			var role = world.getRole(other);
			if (role != null && role.isKillerTeam()) continue;
			// addEffect 只在「新效果比身上同级的更长」时才生效，返 false 不代表没挂上。
			// 关灯给的是黑暗 200 tick，这里只有 60 tick，用它当总开关会把标记和推力一起挡掉，
			// 所以返回值只用于日志，后续三件事一律照做。
			boolean added = other.addEffect(new MobEffectInstance(MobEffects.DARKNESS, FEAR_TICKS, 0, false, false, false));
			ProjektRedHandler.markFear(other.getUUID());
			ProjektRedFear.apply(other, sp.position(), FEAR_TICKS);
			feared.add(other.getUUID());
			affected++;
		}
		// 层数 = 这一波被打上标记的人里，身上已有标记最多的那个（取最大值，不求和）
		// 必须在打标记之后读，本次刚叠上去的层才算进这次的武器冷却
		int layers = 0;
		for (java.util.UUID id : feared) {
			layers = Math.max(layers, ProjektRedHandler.layersOf(id));
		}
		layers = Math.min(ProjektRedHandler.MAX_STACKS, layers);
		// 强制冷却只作用在袖剑上：不管原本在不在冷却，一律覆盖成 15 - 层数*5 秒
		int cdSeconds = Math.max(0, ProjektRedHandler.WOLF_FORCED_BASE - layers * ProjektRedHandler.WOLF_REDUCE_PER_STACK);
		sp.getCooldowns().addCooldown(org.agmas.projektred.init.ModItems.PROJEKT_RED_SABRE, cdSeconds * 20);
		// 技能传送后进自己的常规冷却，固定 45 秒，不随层数减
		io.wifi.starrailexpress.cca.SREAbilityPlayerComponent ability =
				io.wifi.starrailexpress.cca.SREAbilityPlayerComponent.KEY.get(sp);
		if (ability != null) {
			ability.setSkillCooldown(ProjektRedSkills.WOLF_SKILL_ID, ProjektRedSkills.WOLF_SKILL_COOLDOWN_SECONDS * 20);
			ability.sync();
		}
		// 补发 SRE 的技能 AFTER 事件：走 setSkillCooldown 没走 markSkillUsed，AFTER 事件与回放记录都会漏
		if (world != null) {
			io.wifi.starrailexpress.api.SRERole selfRole = world.getRole(sp);
			if (selfRole != null) {
				io.wifi.starrailexpress.api.RoleSkill.afterUse(sp, selfRole);
			}
		}
		return true;
	}
}
