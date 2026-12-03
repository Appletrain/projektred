package org.agmas.projektred.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * GameRenderer#getFov 是 private，读字段拿不到本帧实际视场角（实测读出 1.0），
 * 必须直调方法让它自己算一遍。
 */
@Mixin(GameRenderer.class)
public interface GameRendererFovInvoker {
	@Invoker("getFov")
	double projektred$fov(Camera camera, float tickDelta, boolean changingFov);
}
