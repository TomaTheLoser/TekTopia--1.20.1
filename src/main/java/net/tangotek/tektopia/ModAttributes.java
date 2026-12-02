package net.tangotek.tektopia;

import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModAttributes {
    public static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(ForgeRegistries.ATTRIBUTES, Tektopia.MODID);

    public static final RegistryObject<Attribute> MAX_HUNGER = ATTRIBUTES.register("hunger",
            () -> new RangedAttribute("attribute.name.tektopia.hunger", 100.0, 0.0, 100.0).setSyncable(true));
    public static final RegistryObject<Attribute> MAX_HAPPY = ATTRIBUTES.register("happy",
            () -> new RangedAttribute("attribute.name.tektopia.happy", 100.0, 0.0, 100.0).setSyncable(true));
    public static final RegistryObject<Attribute> MAX_INTELLIGENCE = ATTRIBUTES.register("intelligence",
            () -> new RangedAttribute("attribute.name.tektopia.intelligence", 100.0, 0.0, 100.0).setSyncable(true));

    public static void register(IEventBus bus) {
        ATTRIBUTES.register(bus);
    }
}
