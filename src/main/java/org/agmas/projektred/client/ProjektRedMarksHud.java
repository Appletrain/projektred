package org.agmas.projektred.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.agmas.projektred.mixin.client.GameRendererFovInvoker;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 狩猎标记的狼爪印：画在被标记玩家头顶，一层一个爪印。
 *
 * 层数由服务端推过来（ProjektRedMarksPayload），客户端只负责画。
 * 屏幕 UI 只有自己看得见，不需要再做可见性过滤。
 */
@Environment(EnvType.CLIENT)
public final class ProjektRedMarksHud {

	private static final Map<UUID, Integer> MARKS = new ConcurrentHashMap<>();
	private static final int COLOR = 0xFFB81024;
	private static final int CLAW_W = 9;

	private ProjektRedMarksHud() {
	}

	public static void apply(Map<UUID, Integer> next) {
		MARKS.clear();
		MARKS.putAll(next);
	}

	public static void init() {
		HudRenderCallback.EVENT.register(ProjektRedMarksHud::render);
	}

	private static void render(GuiGraphics gfx, DeltaTracker tracker) {
		if (MARKS.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer me = mc.player;
		if (me == null || mc.level == null) return;
		float partialTick = tracker.getGameTimeDeltaPartialTick(false);

		for (Map.Entry<UUID, Integer> e : MARKS.entrySet()) {
			AbstractClientPlayer target = null;
			if (mc.level.getPlayerByUUID(e.getKey()) instanceof AbstractClientPlayer found) {
				target = found;
			}
			if (target == null || !target.isAlive() || target.isSpectator()) continue;
			int layers = Math.min(3, Math.max(0, e.getValue()));
			if (layers <= 0) continue;

			Vec3 base = target.getPosition(partialTick);
			double top = target.getBbHeight() + 0.55;
			Vector3f p = worldToScreen(base.x, base.y + top, base.z, partialTick, mc);
			if (Float.isNaN(p.x)) continue;

			// 距离取相机到目标：自由视角时本体被钉在原地不动，用本体算会把
			// 已经推远的爪印当成近处，缩放和前后遮挡都对不上。
			Vec3 eyeNow = mc.gameRenderer.getMainCamera().getPosition();
			double dist = Math.sqrt(eyeNow.distanceToSqr(base.x, base.y + top, base.z));
			if (dist > 20.0) continue;
			float k = (float) Mth.clamp(1.0 - (dist / 20.0) * 0.55, 0.45, 1.0);
			drawClaws(gfx, Math.round(p.x), Math.round(p.y), layers, k);
		}
	}

	/** 层数个爪印，横向居中排列 */
	private static void drawClaws(GuiGraphics gfx, int cx, int cy, int layers, float k) {
		int step = Math.max(6, Math.round(CLAW_W * k));
		int total = layers * step;
		int left = cx - total / 2;
		for (int i = 0; i < layers; i++) {
			drawOne(gfx, left + i * step + step / 2, cy, k);
		}
	}

	/** 一个爪印：一道竖直短痕 */
	private static void drawOne(GuiGraphics gfx, int cx, int cy, float k) {
		int h = Math.max(5, Math.round(9 * k));
		int w = Math.max(1, Math.round(2 * k));
		gfx.fill(cx, cy, cx + w, cy + h, COLOR);
	}

	/** 世界坐标转 GUI 像素；相机空间先反旋，再乘投影矩阵，w<=0 在身后 */
	public static Vector3f worldToScreen(double x, double y, double z, float partialTick, Minecraft mc) {
		Camera cam = mc.gameRenderer.getMainCamera();
		Vec3 eye = cam.getPosition();
		Vector3f v = new Vector3f((float) (x - eye.x), (float) (y - eye.y), (float) (z - eye.z));
		cam.rotation().conjugate(new Quaternionf()).transform(v);
		double fov = ((GameRendererFovInvoker) mc.gameRenderer).projektred$fov(cam, partialTick, true);
		Matrix4f proj = mc.gameRenderer.getProjectionMatrix(fov);
		Vector4f clip = new Vector4f(v.x, v.y, v.z, 1.0f).mul(proj);
		if (clip.w <= 0.0f) return new Vector3f(Float.NaN, Float.NaN, -1.0f);
		clip.div(clip.w);
		int gw = mc.getWindow().getGuiScaledWidth();
		int gh = mc.getWindow().getGuiScaledHeight();
		return new Vector3f((clip.x * 0.5f + 0.5f) * gw, (clip.y * -0.5f + 0.5f) * gh, clip.z);
	}
}
