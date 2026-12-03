package org.agmas.projektred.logic;

import io.wifi.starrailexpress.cca.SREWorldBlackoutComponent;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 黑灯延长工具。
 *
 * SREWorldBlackoutComponent.serverTick 每 tick 先把 blackOutRemainingTicks 置 0，
 * 再遍历 blackouts 列表逐条 tick，每条 time 递减，取 max 回填。
 * 所以剩余时间是派生量，不是独立递减的字段——想延长，只能改条目里的 time。
 *
 * BlackoutDetails.time 是 private 且没有 setter，只能反射写。
 * 场上可能同时有多条灯（各自位置不同），全部延长——剩余量取 max，
 * 所以整体黑屏会延后 add tick 结束。
 */
public final class ProjektRedBlackout {

	private ProjektRedBlackout() {
	}

	/** 场上所有灯条目的剩余时间各加 add tick，返回改到几条 */
	public static int extendAll(SREWorldBlackoutComponent blackout, int add) {
		if (blackout == null || blackout.blackouts == null || add <= 0) return 0;
		int n = 0;
		for (Object d : blackout.blackouts) {
			if (addOne(d, add)) n++;
		}
		return n;
	}

	private static boolean addOne(Object details, int add) {
		if (details == null) return false;
		try {
			Field f = details.getClass().getDeclaredField("time");
			f.setAccessible(true);
			f.setInt(details, f.getInt(details) + add);
			return true;
		} catch (Throwable ignored) {
			return false;
		}
	}

	/** 场上最长那条灯还剩多少 tick，没有灯返回 0 */
	public static int maxTime(SREWorldBlackoutComponent blackout) {
		if (blackout == null || blackout.blackouts == null) return 0;
		int max = 0;
		for (Object d : blackout.blackouts) {
			if (d == null) continue;
			try {
				Field f = d.getClass().getDeclaredField("time");
				f.setAccessible(true);
				max = Math.max(max, f.getInt(d));
			} catch (Throwable ignored) {
			}
		}
		return max;
	}
}
