package org.agmas.projektred.client;

import net.exmo.sre.camera.client.AdvancedCameraDirector;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.agmas.projektred.network.ProjektRedCamPayload;

/**
 * 自由视角选点：只负责算相机位置并交给 SRE 的相机导演。
 * 姿态、插值、抢控制权全在 SRE 里，这里不碰。
 *
 * 确认落点用右键上升沿，不走技能键——技能键被 SRE 的 mixin 整层接管，
 * 在自由视角期间按它只会再触发一次技能。
 */
@Environment(EnvType.CLIENT)
public final class ProjektRedFreeCam {

	private static final double CAM_SPEED = 0.6;
	private static final double MAX_DISTANCE = 20.0;
	/** 落点往下探地面的最大格数（07:46 主人口径：探到就站上去，探不到原样传） */
	private static final double DROP = 1.62;

	private static boolean active;
	private static Vec3 camPos;
	private static Vec3 anchor;
	private static int remainTicks;
	private static boolean lastCancelDown;
	/** 已经发出落点、在等服务端回执 */
	private static boolean pending;

	private ProjektRedFreeCam() {
	}

	public static Vec3 camPos() {
		return camPos;
	}

	public static boolean isActive() {
		return active;
	}

	public static void enter(int durationTicks) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		if (active) return;
		active = true;
		camPos = mc.player.getEyePosition();
		anchor = mc.player.position();
		remainTicks = durationTicks;
		lastCancelDown = true;
		pending = false;
	}

	/**
	 * 技能键第二次按下：把当前相机位置当作落点发出去，然后等服务端回执。
	 *
	 * 不能发完就退：落点可能被竖直地面搜索判成没有、或离原地太近，
	 * 服务端根本没传，人还在原处。退了视角又不说话，观感就是被收回身体。
	 */
	public static void confirm() {
		if (!active || camPos == null) return;
		if (pending) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		pending = true;
		Vec3 pos = camPos;
		Vec3 grounded = ground(mc, pos);
		ClientPlayNetworking.send(new ProjektRedCamPayload(grounded != null ? grounded : pos));
	}

	/** 服务端回执：成了才退，没成留在选点状态，再按一次就是重试。 */
	public static void onResult(boolean ok) {
		if (!active) return;
		pending = false;
		if (ok) exit();
		else {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null)
				mc.player.displayClientMessage(Component.literal("危险区域"), true);
		}
	}

	/** 本地退出，不通知服务端。服务端窗口靠超时或传送成功自己清。 */
	private static void exitLocal() {
		active = false;
		pending = false;
		camPos = null;
		anchor = null;
		remainTicks = 0;
		AdvancedCameraDirector.clearFixedOverride();
	}

	/**
	 * 取消选点：本地退出 + 通知服务端关窗口。
	 *
	 * 只退本地的话，服务端还要等最长 30 秒窗口过期才让再开，玩家会觉得技能没反应。
	 */
	public static void cancel() {
		if (!active) return;
		exitLocal();
		ClientPlayNetworking.send(new org.agmas.projektred.network.ProjektRedCamCancelPayload());
	}

	public static void exit() {
		exitLocal();
	}

	/**
	 * 直接问键盘物理状态，不看游戏内的键值。
	 *
	 * 地图配置封掉跳跃时，平台会把跳跃键压成未按下，isDown() 恒为假，
	 * 自由视角就飞不上去。这里绕过那一层，只在自由视角期间用。
	 * 玩家把上升键改到鼠标上时，退回原判断。
	 */
	/**
	 * 还在不在红这个角色上。拿不到世界组件就当成没变——宁可多留一会，
	 * 也不要因为一次读不到就把镜头收掉。
	 */
	private static boolean isStillRed(Minecraft mc) {
		try {
			var opt = io.wifi.starrailexpress.cca.SREGameWorldComponent.KEY.maybeGet(mc.player);
			if (opt.isEmpty()) return true;
			var world = opt.get();
			if (world.getRole(mc.player) == null) return true;
			return world.isRole(mc.player, org.agmas.projektred.game.roles.killer.ProjektRedRole.PROJEKT_RED);
		} catch (Throwable t) {
			return true;
		}
	}

	/** 落点往下探 DROP 格内的地面：脚与头顶两格都空、脚下有支撑才算数；探不到返 null 按原样传 */
	private static Vec3 ground(Minecraft mc, Vec3 pos) {
		if (mc.level == null) return null;
		net.minecraft.core.BlockPos last = null;
		for (int i = 0; i * 0.05 <= DROP + 1e-9; i++) {
			double dy = i * 0.05;
			net.minecraft.core.BlockPos feet = net.minecraft.core.BlockPos.containing(pos.x, pos.y - dy, pos.z);
			if (feet.equals(last)) continue;
			last = feet;
			net.minecraft.core.BlockPos head = feet.above();
			if (!mc.level.getBlockState(feet).getCollisionShape(mc.level, feet).isEmpty()) return null;
			if (!mc.level.getBlockState(head).getCollisionShape(mc.level, head).isEmpty()) return null;
			net.minecraft.core.BlockPos below = feet.below();
			if (!mc.level.getBlockState(below).getCollisionShape(mc.level, below).isEmpty()) {
				return new Vec3(pos.x, feet.getY(), pos.z);
			}
		}
		return null;
	}

	private static boolean rawDown(Minecraft mc, KeyMapping km) {
		// 读玩家当前绑定，不读默认键：改键之后默认键是空的，问它永远问不到
		InputConstants.Key key = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.getBoundKeyOf(km);
		if (key.getType() == InputConstants.Type.KEYSYM) {
			return InputConstants.isKeyDown(mc.getWindow().getWindow(), key.getValue());
		}
		return km.isDown();
	}

	public static void tick(Minecraft mc) {
		if (!active) return;
		if (mc.player == null || remainTicks-- <= 0) {
			exit();
			return;
		}
		// 选点期间被击杀 / 变旁观 / 换角色：立刻收镜头，别让位置锁和藏模型拖到超时
		if (mc.player.isDeadOrDying() || mc.player.isSpectator()) {
			exit();
			return;
		}
		if (!isStillRed(mc)) {
			exit();
			return;
		}

		if (anchor != null) {
			mc.player.setDeltaMovement(Vec3.ZERO);
			mc.player.setPos(anchor.x, anchor.y, anchor.z);
			mc.player.fallDistance = 0f;
		}

		Vec3 look = mc.player.getViewVector(1.0f);
		double speed = mc.player.isSprinting() ? CAM_SPEED * 2 : CAM_SPEED;
		double fx = -Math.sin(Math.toRadians(mc.player.getYRot()));
		double fz = Math.cos(Math.toRadians(mc.player.getYRot()));
		double rx = -Math.cos(Math.toRadians(mc.player.getYRot()));
		double rz = -Math.sin(Math.toRadians(mc.player.getYRot()));

		double dx = 0, dy = 0, dz = 0;
		if (mc.options.keyUp.isDown()) { dx += fx; dz += fz; }
		if (mc.options.keyDown.isDown()) { dx -= fx; dz -= fz; }
		if (mc.options.keyRight.isDown()) { dx += rx; dz += rz; }
		if (mc.options.keyLeft.isDown()) { dx -= rx; dz -= rz; }
		if (rawDown(mc, mc.options.keyJump)) dy += 1;
		if (rawDown(mc, mc.options.keyShift)) dy -= 1;

		Vec3 offset = new Vec3(dx, dy, dz);
		if (offset.lengthSqr() > 1e-6) {
			camPos = camPos.add(offset.normalize().scale(speed));
		}

		Vec3 origin = mc.player.getEyePosition();
		Vec3 delta = camPos.subtract(origin);
		if (delta.length() > MAX_DISTANCE) {
			camPos = origin.add(delta.normalize().scale(MAX_DISTANCE));
		}

		AdvancedCameraDirector.setFixedOverride(camPos,
				mc.player.getYRot(),
				Mth.clamp(mc.player.getXRot(), -89f, 89f), 0f);

		// 右键 = 取消。要连服务端窗口一起关，否则 30 秒内开不回来。
		boolean cancelDown = mc.options.keyUse.isDown();
		if (cancelDown && !lastCancelDown) {
			cancel();
			return;
		}
		lastCancelDown = cancelDown;
	}
}
