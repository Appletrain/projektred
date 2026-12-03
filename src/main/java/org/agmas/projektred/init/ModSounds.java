package org.agmas.projektred.init;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import org.agmas.projektred.ProjektRed;

public class ModSounds {
	public static final ResourceLocation WOLF_TELEPORT_ID = ProjektRed.id("wolf_teleport");
	public static final SoundEvent WOLF_TELEPORT = SoundEvent.createVariableRangeEvent(WOLF_TELEPORT_ID);

	public static final ResourceLocation SABRE_DRAW_ID = ProjektRed.id("sabre_draw");
	public static final SoundEvent SABRE_DRAW = SoundEvent.createVariableRangeEvent(SABRE_DRAW_ID);

	public static final ResourceLocation BLACKOUT_ID = ProjektRed.id("blackout");
	public static final SoundEvent BLACKOUT = SoundEvent.createVariableRangeEvent(BLACKOUT_ID);

	public static void init() {
		Registry.register(BuiltInRegistries.SOUND_EVENT, WOLF_TELEPORT_ID, WOLF_TELEPORT);
		Registry.register(BuiltInRegistries.SOUND_EVENT, SABRE_DRAW_ID, SABRE_DRAW);
		Registry.register(BuiltInRegistries.SOUND_EVENT, BLACKOUT_ID, BLACKOUT);
	}
}
