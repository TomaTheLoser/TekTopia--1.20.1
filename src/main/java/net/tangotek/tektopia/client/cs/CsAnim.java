package net.tangotek.tektopia.client.cs;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.tangotek.tektopia.Tektopia;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** CraftStudio animation (.csjsmodelanim): per-node keyframes in ticks, relative to the model's base pose. */
public class CsAnim {
    private static final Map<String, CsAnim> CACHE = new HashMap<>();

    private record Node(TreeMap<Float, float[]> pos, TreeMap<Float, float[]> rot) {
    }

    public final float duration;
    public final boolean hold;
    private final Map<String, Node> nodes = new HashMap<>();

    private CsAnim(JsonObject json) {
        this.duration = json.get("duration").getAsFloat();
        this.hold = json.has("holdLastKeyframe") && json.get("holdLastKeyframe").getAsBoolean();
        for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("nodeAnimations").entrySet()) {
            JsonObject n = e.getValue().getAsJsonObject();
            this.nodes.put(e.getKey(), new Node(keys(n, "position"), keys(n, "rotation")));
        }
    }

    private static TreeMap<Float, float[]> keys(JsonObject n, String field) {
        TreeMap<Float, float[]> map = new TreeMap<>();
        if (n.has(field)) {
            for (Map.Entry<String, JsonElement> k : n.getAsJsonObject(field).entrySet()) {
                var a = k.getValue().getAsJsonArray();
                map.put(Float.parseFloat(k.getKey()), new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()});
            }
        }
        return map;
    }

    /** Loads (and caches) an animation by name, or null when it does not exist. */
    public static CsAnim get(ResourceManager rm, String name) {
        if (CACHE.containsKey(name)) {
            return CACHE.get(name);
        }
        CsAnim anim = null;
        ResourceLocation loc = new ResourceLocation(Tektopia.MODID, "craftstudio/animations/entity/" + name + ".csjsmodelanim");
        try (Reader r = new InputStreamReader(rm.getResource(loc).orElseThrow().open())) {
            anim = new CsAnim(com.google.gson.JsonParser.parseReader(r).getAsJsonObject());
        } catch (Exception ex) {
            Tektopia.LOGGER.error("Cannot load animation {}", name, ex);
        }
        CACHE.put(name, anim);
        return anim;
    }

    public static void clearCache() {
        CACHE.clear();
    }

    /** Adds this animation at the given tick (looped, or held on the last key) onto the already reset parts. */
    public void apply(Map<String, ModelPart> parts, float tick) {
        this.apply(parts, tick, null);
    }

    /** Same, but only for the named nodes (null = all). */
    public void apply(Map<String, ModelPart> parts, float tick, java.util.Set<String> only) {
        float t = this.hold ? Math.min(tick, this.duration) : tick % this.duration;
        for (Map.Entry<String, Node> e : this.nodes.entrySet()) {
            ModelPart part = parts.get(e.getKey());
            if (part == null || (only != null && !only.contains(e.getKey()))) {
                continue;
            }
            float[] p = samplePos(e.getValue().pos, t);
            if (p != null) {
                part.x += p[0];
                part.y -= p[1];
                part.z -= p[2];
            }
            Quaternionf d = sampleRot(e.getValue().rot, t);
            if (d != null) {
                Quaternionf q = new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot).mul(d);
                Vector3f eul = q.getEulerAnglesZYX(new Vector3f());
                part.xRot = eul.x;
                part.yRot = eul.y;
                part.zRot = eul.z;
            }
        }
    }

    private static float[] samplePos(TreeMap<Float, float[]> keys, float t) {
        if (keys.isEmpty()) {
            return null;
        }
        var lo = keys.floorEntry(t);
        var hi = keys.ceilingEntry(t);
        if (lo == null) {
            return hi.getValue();
        }
        if (hi == null || hi.getKey().equals(lo.getKey())) {
            return lo.getValue();
        }
        float f = (t - lo.getKey()) / (hi.getKey() - lo.getKey());
        float[] a = lo.getValue();
        float[] b = hi.getValue();
        return new float[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f};
    }

    /**
     * CraftStudio rotation (degrees, Y up, Z forward) as a quaternion in model-part space (Y down, Z back).
     * CraftStudio applies Euler angles Z, then X, then Y (matrix Ry * Rx * Rz) - NOT the Z-Y-X order of a
     * Minecraft ModelPart. The data confirms it: the sit animation's right shin key (89, 180, 180) only
     * bends the same way as the left shin (87, 0, 0) in this order.
     */
    private static Quaternionf quat(float[] deg) {
        Quaternionf q = new Quaternionf().rotationYXZ((float) Math.toRadians(deg[1]), (float) Math.toRadians(deg[0]), (float) Math.toRadians(deg[2]));
        return new Quaternionf(q.x, -q.y, -q.z, q.w);
    }

    /** Model-space ModelPart angles (x, y, z radians; applied Z-Y-X) for a CraftStudio base rotation in degrees. */
    public static float[] partAngles(float[] deg) {
        Vector3f e = quat(deg).getEulerAnglesZYX(new Vector3f());
        return new float[]{e.x, e.y, e.z};
    }

    private static Quaternionf sampleRot(TreeMap<Float, float[]> keys, float t) {
        if (keys.isEmpty()) {
            return null;
        }
        var lo = keys.floorEntry(t);
        var hi = keys.ceilingEntry(t);
        if (lo == null) {
            return quat(hi.getValue());
        }
        if (hi == null || hi.getKey().equals(lo.getKey())) {
            return quat(lo.getValue());
        }
        float f = (t - lo.getKey()) / (hi.getKey() - lo.getKey());
        return quat(lo.getValue()).slerp(quat(hi.getValue()), f);
    }
}
