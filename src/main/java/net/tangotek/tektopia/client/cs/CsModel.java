package net.tangotek.tektopia.client.cs;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.server.packs.resources.ResourceManager;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.Tektopia;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/**
 * Model built from an original CraftStudio file (.csjsmodel).
 * CraftStudio space: Y up, Z forward, node frame origin = parent box centre.
 * Model-part space: Y down, Z back, so positions map (x, -y, -z) and rotations (x, -y, -z).
 */
public class CsModel extends EntityModel<EntityVillagerTek> {
    /** The CraftStudio runtime played animations at 60 frames per second = 3 frames per game tick. */
    private static final float FRAMES_PER_TICK = 3.0F;

    private final ModelPart root;
    private final Map<String, ModelPart> parts = new HashMap<>();
    private final Map<String, List<String>> paths;
    private final ResourceManager resources;

    private CsModel(ResourceManager rm, ModelPart root, Map<String, List<String>> paths) {
        this.resources = rm;
        this.root = root;
        this.paths = paths;
        this.root.setPos(0.0F, 24.0F, 0.0F);
        paths.forEach((name, path) -> {
            ModelPart p = root;
            for (String s : path) {
                p = p.getChild(s);
            }
            this.parts.put(name, p);
        });
    }

    public static CsModel load(ResourceManager rm, String name, int texW, int texH) {
        ResourceLocation loc = new ResourceLocation(Tektopia.MODID, "craftstudio/models/entity/" + name + ".csjsmodel");
        try (Reader r = new InputStreamReader(rm.getResource(loc).orElseThrow().open())) {
            JsonObject json = com.google.gson.JsonParser.parseReader(r).getAsJsonObject();
            MeshDefinition mesh = new MeshDefinition();
            Map<String, List<String>> paths = new HashMap<>();
            for (JsonElement e : json.getAsJsonArray("tree")) {
                add(mesh.getRoot(), e.getAsJsonObject(), 0.0F, 0.0F, 0.0F, new ArrayList<>(), paths);
            }
            return new CsModel(rm, LayerDefinition.create(mesh, texW, texH).bakeRoot(), paths);
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot load model " + name, ex);
        }
    }

    private static float[] arr(JsonObject n, String key) {
        var a = n.getAsJsonArray(key);
        return new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()};
    }

    /** px,py,pz = parent's box-centre offset in model-part space. */
    private static void add(PartDefinition parent, JsonObject n, float px, float py, float pz, List<String> path, Map<String, List<String>> paths) {
        String name = n.get("name").getAsString();
        float[] pos = arr(n, "position");
        float[] off = arr(n, "offsetFromPivot");
        float[] size = arr(n, "size");
        float[] rot = arr(n, "rotation");
        var tex = n.getAsJsonArray("texOffset");
        CubeListBuilder cubes = CubeListBuilder.create();
        if (size[0] > 0 && size[1] > 0 && size[2] > 0) {
            // CraftStudio: `size` only lays out the texture; real geometry is the bounding box of `vertexCoords`.
            float[] dim = {size[0], size[1], size[2]};
            float[] ctr = {0.0F, 0.0F, 0.0F};
            if (n.has("vertexCoords")) {
                float[] min = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
                float[] max = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
                for (JsonElement v : n.getAsJsonArray("vertexCoords")) {
                    var a = v.getAsJsonArray();
                    for (int k = 0; k < 3; k++) {
                        float f = a.get(k).getAsFloat();
                        min[k] = Math.min(min[k], f);
                        max[k] = Math.max(max[k], f);
                    }
                }
                for (int k = 0; k < 3; k++) {
                    dim[k] = max[k] - min[k];
                    ctr[k] = (max[k] + min[k]) / 2;
                }
            }
            float cx = off[0] + ctr[0];
            float cy = -off[1] - ctr[1];
            float cz = -off[2] - ctr[2];
            cubes.texOffs(tex.get(0).getAsInt(), tex.get(1).getAsInt())
                    .addBox(cx - size[0] / 2, cy - size[1] / 2, cz - size[2] / 2, size[0], size[1], size[2],
                            new CubeDeformation((dim[0] - size[0]) / 2, (dim[1] - size[1]) / 2, (dim[2] - size[2]) / 2));
        }
        float[] pa = CsAnim.partAngles(rot);
        PartPose pose = PartPose.offsetAndRotation(px + pos[0], py - pos[1], pz - pos[2], pa[0], pa[1], pa[2]);
        PartDefinition def = parent.addOrReplaceChild(name, cubes, pose);
        List<String> myPath = new ArrayList<>(path);
        myPath.add(name);
        paths.put(name, myPath);
        for (JsonElement c : n.getAsJsonArray("children")) {
            add(def, c.getAsJsonObject(), off[0], -off[1], -off[2], myPath, paths);
        }
    }

    public ModelPart getPart(String name) {
        return this.parts.get(name);
    }

    public void forEachPart(java.util.function.BiConsumer<String, ModelPart> action) {
        this.parts.forEach(action);
    }

    @Override
    public void setupAnim(EntityVillagerTek entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.parts.values().forEach(ModelPart::resetPose);
        if (entity.isSleeping()) {
            // The body lies flat through the vanilla sleeping pose, so only the face part of the original
            // villager_sleep animation is used: eyelids closed (EyeLids moves in front of the eyes) + nose twitch.
            CsAnim sleep = CsAnim.get(this.resources, "villager_sleep");
            if (sleep != null) {
                sleep.apply(this.parts, ageInTicks * FRAMES_PER_TICK, java.util.Set.of("EyeLids", "Nose"));
            }
        } else if (entity.isSitting()) {
            // A sitting villager can play the beer cheer on top of the sit pose; otherwise the plain sit loop.
            CsAnim cheer = "villager_sit_cheer".equals(entity.getActionAnim()) ? CsAnim.get(this.resources, "villager_sit_cheer") : null;
            if (cheer != null) {
                cheer.apply(this.parts, Math.max(0.0F, ageInTicks - entity.getActionAnimStart()) * FRAMES_PER_TICK);
            } else {
                CsAnim sit = CsAnim.get(this.resources, "villager_sit");
                if (sit != null) {
                    sit.apply(this.parts, ageInTicks * FRAMES_PER_TICK);
                }
            }
        } else if (!entity.getActionAnim().isEmpty() && CsAnim.get(this.resources, entity.getActionAnim()) != null) {
            CsAnim work = CsAnim.get(this.resources, entity.getActionAnim());
            work.apply(this.parts, Math.max(0.0F, ageInTicks - entity.getActionAnimStart()) * FRAMES_PER_TICK);
        } else if (limbSwingAmount > 0.02F) {
            String name = entity.getProfessionType() == ProfessionType.CHILD ? "child_walk" : "villager_walk";
            CsAnim anim = CsAnim.get(this.resources, name);
            if (anim != null) {
                anim.apply(this.parts, ageInTicks * FRAMES_PER_TICK);
            }
        }
        ModelPart head = this.parts.get("Head");
        if (head != null && !entity.isSleeping()) {
            // Ease the look-at in/out around work animations so the head never snaps when one starts or ends.
            float w = 1.0F;
            if (!entity.getActionAnim().isEmpty() && !entity.isSitting()) {
                w = Mth.clamp(1.0F - (ageInTicks - entity.getActionAnimStart()) / 8.0F, 0.0F, 1.0F);
            } else if (!entity.isSitting()) {
                w = Mth.clamp((ageInTicks - entity.getActionAnimEnd()) / 12.0F, 0.0F, 1.0F);
            }
            head.yRot += Mth.clamp(netHeadYaw, -45.0F, 45.0F) * ((float) Math.PI / 180.0F) * w;
            head.xRot += Mth.clamp(headPitch, -30.0F, 30.0F) * ((float) Math.PI / 180.0F) * w;
        }
    }

    /** Applies the transforms of every node from the root down to `name` (for attaching held items). */
    public boolean translateToPart(String name, PoseStack pose) {
        List<String> path = this.paths.get(name);
        if (path == null) {
            return false;
        }
        this.root.translateAndRotate(pose);
        ModelPart p = this.root;
        for (String s : path) {
            p = p.getChild(s);
            p.translateAndRotate(pose);
        }
        return true;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float a) {
        this.root.render(pose, buffer, light, overlay, r, g, b, a);
    }
}
