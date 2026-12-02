package net.tangotek.tektopia;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModSoundEvents {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Tektopia.MODID);

    public static final RegistryObject<SoundEvent> villagerSleep = SOUNDS.register("villager_sleep", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "villager_sleep")));
    public static final RegistryObject<SoundEvent> villagerAngry = SOUNDS.register("villager_angry", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "villager_angry")));
    public static final RegistryObject<SoundEvent> villagerHappy = SOUNDS.register("villager_happy", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "villager_happy")));
    public static final RegistryObject<SoundEvent> villagerSocialize = SOUNDS.register("villager_socialize", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "villager_socialize")));
    public static final RegistryObject<SoundEvent> villagerGrunt = SOUNDS.register("villager_grunt", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "villager_grunt")));
    public static final RegistryObject<SoundEvent> bigAttack = SOUNDS.register("big_attack", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "big_attack")));
    public static final RegistryObject<SoundEvent> slamGround = SOUNDS.register("slam_ground", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "slam_ground")));
    public static final RegistryObject<SoundEvent> courageAura = SOUNDS.register("courage_aura", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "courage_aura")));
    public static final RegistryObject<SoundEvent> villagerAfraid = SOUNDS.register("villager_afraid", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "villager_afraid")));
    public static final RegistryObject<SoundEvent> villagerEnchant = SOUNDS.register("villager_enchant", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "villager_enchant")));
    public static final RegistryObject<SoundEvent> villagerEnchantApply = SOUNDS.register("villager_enchant_apply", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "villager_enchant_apply")));
    public static final RegistryObject<SoundEvent> villagerHeartMagic = SOUNDS.register("villager_heart_magic", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "villager_heart_magic")));
    public static final RegistryObject<SoundEvent> twinkle = SOUNDS.register("twinkle", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "twinkle")));
    public static final RegistryObject<SoundEvent> healingSource = SOUNDS.register("healing_source", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "healing_source")));
    public static final RegistryObject<SoundEvent> healingTarget = SOUNDS.register("healing_target", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "healing_target")));
    public static final RegistryObject<SoundEvent> earthRumble = SOUNDS.register("earth_rumble", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "earth_rumble")));
    public static final RegistryObject<SoundEvent> earthBlast = SOUNDS.register("earth_blast", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "earth_blast")));
    public static final RegistryObject<SoundEvent> deathSummon = SOUNDS.register("death_summon", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "death_summon")));
    public static final RegistryObject<SoundEvent> deathSummonTarget = SOUNDS.register("death_summon_target", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "death_summon_target")));
    public static final RegistryObject<SoundEvent> deathSkullArrive = SOUNDS.register("death_skull_arrive", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "death_skull_arrive")));
    public static final RegistryObject<SoundEvent> deathSkullLeave = SOUNDS.register("death_skull_leave", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "death_skull_leave")));
    public static final RegistryObject<SoundEvent> deathSkullRebound = SOUNDS.register("death_skull_rebound", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "death_skull_rebound")));
    public static final RegistryObject<SoundEvent> deathShield = SOUNDS.register("death_shield", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "death_shield")));
    public static final RegistryObject<SoundEvent> deathCircle = SOUNDS.register("death_circle", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "death_circle")));
    public static final RegistryObject<SoundEvent> deathFullSkulls = SOUNDS.register("death_full_skulls", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "death_full_skulls")));
    public static final RegistryObject<SoundEvent> deathSummonEnd = SOUNDS.register("death_summon_end", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "death_summon_end")));
    public static final RegistryObject<SoundEvent> necroDead = SOUNDS.register("necro_dead", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "necro_dead")));
    public static final RegistryObject<SoundEvent> fluteShort1 = SOUNDS.register("flute_short_1", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "flute_short_1")));
    public static final RegistryObject<SoundEvent> fluteShort2 = SOUNDS.register("flute_short_2", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "flute_short_2")));
    public static final RegistryObject<SoundEvent> fluteShort3 = SOUNDS.register("flute_short_3", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "flute_short_3")));
    public static final RegistryObject<SoundEvent> fluteShort4 = SOUNDS.register("flute_short_4", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "flute_short_4")));
    public static final RegistryObject<SoundEvent> fluteShort5 = SOUNDS.register("flute_short_5", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "flute_short_5")));
    public static final RegistryObject<SoundEvent> fluteShort6 = SOUNDS.register("flute_short_6", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "flute_short_6")));
    public static final RegistryObject<SoundEvent> fluteShort7 = SOUNDS.register("flute_short_7", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "flute_short_7")));
    public static final RegistryObject<SoundEvent> fluteTavern1 = SOUNDS.register("flute_tavern_1", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "flute_tavern_1")));
    public static final RegistryObject<SoundEvent> fluteTavern2 = SOUNDS.register("flute_tavern_2", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "flute_tavern_2")));
    public static final RegistryObject<SoundEvent> fluteTavern3 = SOUNDS.register("flute_tavern_3", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Tektopia.MODID, "flute_tavern_3")));

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }

    public enum Performance {
        FluteShort1((byte)1, ModSoundEvents.fluteShort1, false, 204, "villager_flute_1"),
        FluteShort2((byte)2, ModSoundEvents.fluteShort2, false, 190, "villager_flute_1"),
        FluteShort3((byte)3, ModSoundEvents.fluteShort3, false, 140, "villager_flute_1"),
        FluteShort4((byte)4, ModSoundEvents.fluteShort4, false, 92, "villager_flute_1"),
        FluteShort5((byte)5, ModSoundEvents.fluteShort5, false, 184, "villager_flute_1"),
        FluteShort6((byte)6, ModSoundEvents.fluteShort6, false, 313, "villager_flute_1"),
        FluteShort7((byte)7, ModSoundEvents.fluteShort7, false, 112, "villager_flute_1"),
        FluteTavern1((byte)8, ModSoundEvents.fluteTavern1, true, 666, "villager_flute_1"),
        FluteTavern2((byte)9, ModSoundEvents.fluteTavern2, true, 764, "villager_flute_1"),
        FluteTavern3((byte)10, ModSoundEvents.fluteTavern3, true, 880, "villager_flute_1");

        public final RegistryObject<SoundEvent> sound;
        public final int duration;
        public final byte id;
        public final String anim;
        public final boolean inTavern;

        Performance(byte id, RegistryObject<SoundEvent> sound, boolean tavern, int duration, String anim) {
            this.duration = duration;
            this.id = id;
            this.anim = anim;
            this.inTavern = tavern;
            this.sound = sound;
        }

        public static Performance valueOf(byte id) {
            for (Performance mode : values()) {
                if (mode.id == id) {
                    return mode;
                }
            }
            return null;
        }

        public static Performance getRandom(boolean tav, RandomSource rnd) {
            List<Performance> perfs = Arrays.stream(values()).filter(p -> p.inTavern == tav).collect(Collectors.toList());
            return !perfs.isEmpty() ? perfs.get(rnd.nextInt(perfs.size())) : null;
        }
    }
}
