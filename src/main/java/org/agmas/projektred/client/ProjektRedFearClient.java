package org.agmas.projektred.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;

import java.util.HashSet;
import java.util.Set;

/**
 * 恐惧期间的本地锁：所有移动键按下无效、朝向被强行按住。
 *
 * 移动键的屏蔽在 KeyMappingMixin 里做（method_1434 是"这个键此刻是否按下"的总入口，
 * method_1435 是判断两个键是否绑在同一物理键上，别写错），
 * 这里只负责朝向覆盖与倒计时。剩余时间由客户端自己数，掉包也不会永久锁住。
 */
@Environment(EnvType.CLIENT)
public final class ProjektRedFearClient {

	/** 解锁后的渐亮时长：2 秒。恐惧本身只有 3 秒，这段不属于恐惧期 */
	private static final int FADE_TICKS = 40;

	private static boolean locked;
	private static float lockYaw;
	private static int remainTicks;
	/** 解锁后的渐亮剩余 tick。0 表示不画 */
	private static int fadeRemain;
	/** 服务端推过来的水平基准，只在下一 tick 应用一次 */
	private static double pendingX;
	private static double pendingZ;
	private static boolean hasPending;
	private static Set<KeyMapping> movementKeys;

	private ProjektRedFearClient() {
	}

	/** 首次 tick 时抓一遍移动键引用，后面只做身份比较 */
	private static void buildKeys(Minecraft mc) {
		if (movementKeys != null) return;
		Set<KeyMapping> set = new HashSet<>();
		set.add(mc.options.keyUp);
		set.add(mc.options.keyDown);
		set.add(mc.options.keyLeft);
		set.add(mc.options.keyRight);
		set.add(mc.options.keyJump);
		set.add(mc.options.keyShift);
		set.add(mc.options.keySprint);
		movementKeys = set;
	}

	public static boolean isLocked() {
		return locked;
	}

	/**
	 * 全屏黑的 ARGB 透明度，0 表示不画。
	 *
	 * 两个阶段分开算：锁定期间恒为满黑（恐惧 3 秒整段全黑，不做任何淡化）；
	 * 解锁之后再走 FADE_TICKS 的渐亮。渐亮不属于恐惧期，只是画面恢复过程。
	 */
	public static int overlayAlpha() {
		if (locked) return 0xFF000000;
		if (fadeRemain <= 0) return 0;
		float progress = Math.min(fadeRemain / (float) FADE_TICKS, 1f);
		if (progress <= 0f) return 0;
		return ((int) (progress * 255f)) << 24;
	}

	/** 只锁移动键，聊天、背包、技能键不碰 */
	public static boolean blocks(KeyMapping key) {
		if (!locked || key == null) return false;
		Minecraft mc = Minecraft.getInstance();
		buildKeys(mc);
		return movementKeys.contains(key);
	}

	/** 服务端推了一格，只改水平 */
	public static void pushTo(double x, double z) {
		pendingX = x;
		pendingZ = z;
		hasPending = true;
	}

	public static void lock(float yaw, int ticks) {
		locked = true;
		lockYaw = yaw;
		remainTicks = ticks;
		fadeRemain = 0;
	}

	/** 只从锁定态进入渐亮；重复收到解锁包不会重置渐亮进度 */
	public static void unlock() {
		if (locked) {
			fadeRemain = FADE_TICKS;
		}
		locked = false;
		remainTicks = 0;
	}

	public static void tick(Minecraft mc) {
		// 只对齐水平分量，y 保持客户端自己算出来的值——服务端不走重力，
		// 一旦把 y 也钉死，被推的人就会悬空平移。
		if (hasPending) {
			if (mc.player != null) {
				mc.player.setPos(pendingX, mc.player.position().y, pendingZ);
			}
			hasPending = false;
		}
		if (!locked) {
			if (fadeRemain > 0) {
				fadeRemain--;
			}
			return;
		}
		if (mc.player == null || --remainTicks <= 0) {
			unlock();
			return;
		}
		// 兜底：主手段是 MouseHandlerMixin 拦 method_1606，这一层只防键盘转向与外部改朝向。
		// 注意它只压水平朝向，俯仰（xRot / xRotO）不经过这里，别指望它锁视角。
		mc.player.setYRot(lockYaw);
		mc.player.setYHeadRot(lockYaw);
		mc.player.yBodyRot = lockYaw;
		mc.player.yBodyRotO = lockYaw;
	}
}
