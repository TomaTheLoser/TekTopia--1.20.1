package net.tangotek.tektopia.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.Tektopia;
import net.tangotek.tektopia.client.cs.CsModel;
import net.tangotek.tektopia.entities.EntityGuard;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Renders villagers with their original CraftStudio models. Values come from the 1.12.2 Render* classes. */
public class RenderCs extends MobRenderer<EntityVillagerTek, CsModel> {
    private record Cfg(String model, boolean genders, int w, int h, float shadow) {
    }

    private static final Map<ProfessionType, Cfg> CFG = new EnumMap<>(ProfessionType.class);

    static {
        CFG.put(ProfessionType.ARCHITECT, new Cfg("architect", false, 64, 64, 0.4F));
        CFG.put(ProfessionType.TRADESMAN, new Cfg("tradesman", false, 64, 64, 0.4F));
        CFG.put(ProfessionType.BARD, new Cfg("bard", false, 128, 64, 0.4F));
        CFG.put(ProfessionType.BLACKSMITH, new Cfg("blacksmith", false, 64, 64, 0.4F));
        CFG.put(ProfessionType.BUTCHER, new Cfg("butcher", false, 64, 64, 0.4F));
        CFG.put(ProfessionType.CHEF, new Cfg("chef", true, 128, 64, 0.4F));
        CFG.put(ProfessionType.CHILD, new Cfg("child", true, 64, 64, 0.15F));
        CFG.put(ProfessionType.CLERIC, new Cfg("cleric", true, 128, 64, 0.4F));
        CFG.put(ProfessionType.DRUID, new Cfg("druid", true, 128, 64, 0.4F));
        CFG.put(ProfessionType.ENCHANTER, new Cfg("enchanter", false, 64, 64, 0.4F));
        CFG.put(ProfessionType.FARMER, new Cfg("farmer", true, 64, 64, 0.4F));
        CFG.put(ProfessionType.GUARD, new Cfg("guard", false, 128, 64, 0.4F));
        CFG.put(ProfessionType.LUMBERJACK, new Cfg("lumberjack", false, 64, 64, 0.4F));
        CFG.put(ProfessionType.MINER, new Cfg("miner", false, 64, 64, 0.4F));
        CFG.put(ProfessionType.NITWIT, new Cfg("nitwit", false, 64, 64, 0.4F));
        CFG.put(ProfessionType.NOMAD, new Cfg("nomad", false, 64, 64, 0.4F));
        CFG.put(ProfessionType.RANCHER, new Cfg("rancher", false, 128, 64, 0.4F));
        CFG.put(ProfessionType.TEACHER, new Cfg("teacher", false, 64, 64, 0.4F));
    }

    public static boolean supports(ProfessionType pt) {
        return CFG.containsKey(pt);
    }

    public static EntityRendererProvider<EntityVillagerTek> provider(ProfessionType pt) {
        return ctx -> new RenderCs(ctx, CFG.get(pt));
    }

    private final CsModel male;
    private final CsModel female;

    private RenderCs(EntityRendererProvider.Context ctx, Cfg cfg) {
        super(ctx, CsModel.load(ctx.getResourceManager(), cfg.model() + "_m", cfg.w(), cfg.h()), cfg.shadow());
        this.addLayer(new HeldItemLayer(this));
        this.addLayer(new NetheriteArmorLayer(this));
        this.male = this.model;
        this.female = cfg.genders() ? CsModel.load(ctx.getResourceManager(), cfg.model() + "_f", cfg.w(), cfg.h()) : null;
    }

    @Override
    public void render(EntityVillagerTek entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
        this.model = !entity.isMale() && this.female != null ? this.female : this.male;
        if (entity instanceof EntityGuard guard) {
            GuardArmor.update(this.model, guard);
        }
        super.render(entity, yaw, partial, pose, buffer, light);
    }

    @Override
    protected void scale(EntityVillagerTek entity, PoseStack pose, float partial) {
        if (entity.getProfessionType() == ProfessionType.CHILD) {
            pose.scale(0.5F, 0.5F, 0.5F);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(EntityVillagerTek entity) {
        ProfessionType pt = entity.getProfessionType();
        boolean male = entity.isMale();
        String name = pt.name;
        if (pt == ProfessionType.CHILD || pt == ProfessionType.NOMAD) {
            name += male ? (entity.getUUID().getMostSignificantBits() & 1L) : 0;
        }
        return new ResourceLocation(Tektopia.MODID, "textures/entity/" + name + (male ? "_m" : "_f") + ".png");
    }
}
