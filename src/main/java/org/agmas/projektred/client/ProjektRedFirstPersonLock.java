package org.agmas.projektred.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * 自由视角期间关掉 firstperson 模组（等价于按一次 F6），退出后恢复。
 *
 * 用反射接 dev.tr7zw.firstperson.FirstPersonModelCore，因为 firstperson 是软依赖，
 * 装不装都要能启动。只有当前状态确实要变时才写，避免每 tick 覆盖玩家手动按的 F6。
 * 2026-11-17 01:49 实测：自由视角期间按 F6 后原地那个身体消失，确认是它画的。
 */
@Environment(EnvType.CLIENT)
public final class ProjektRedFirstPersonLock {

    private static Object core;
    private static Method isEnabled;
    private static Method setEnabled;
    private static boolean available;
    private static boolean probed;
    /** 当前关闭状态是不是我们造成的；不是就不负责打开。 */
    private static boolean ownedOff;

    private ProjektRedFirstPersonLock() {
    }

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        if (!probed) {
            probe();
        }
        if (!available) {
            return;
        }
        boolean wantOff = ProjektRedFreeCam.isActive();
        try {
            boolean now = (Boolean) isEnabled.invoke(core);
            if (wantOff && now) {
                setEnabled.invoke(core, Boolean.FALSE);
                ownedOff = true;
            } else if (!wantOff && ownedOff && !now) {
                setEnabled.invoke(core, Boolean.TRUE);
                ownedOff = false;
            }
        } catch (Throwable throwable) {
            available = false;
            System.out.println("[projektred] firstperson toggle unavailable: " + throwable);
        }
    }

    private static void probe() {
        probed = true;
        try {
            Class type = Class.forName("dev.tr7zw.firstperson.FirstPersonModelCore");
            Field instanceField = type.getField("instance");
            core = instanceField.get(null);
            if (core == null) {
                return;
            }
            isEnabled = type.getMethod("isEnabled");
            setEnabled = type.getMethod("setEnabled", boolean.class);
            available = true;
            System.out.println("[projektred] firstperson toggle hooked");
        } catch (Throwable ignored) {
            available = false;
        }
    }
}
