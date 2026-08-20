package cn.tryzub.mig29.client;

import cn.tryzub.mig29.Mig29Mod;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class Mig29Mesh {
    record Texture(ResourceLocation location, float width, float height) {}
    record Batch(int texture, String channel, float[] vertices) {}
    final List<Texture> textures = new ArrayList<>();
    final List<Batch> batches = new ArrayList<>();
    final Map<String, Vector3f> pivots = new HashMap<>();

    static Mig29Mesh load() {
        try {
            Mig29Mesh mesh = new Mig29Mesh();
            var id = ResourceLocation.fromNamespaceAndPath(Mig29Mod.MOD_ID, "meshes/entity/mig29_mesh.json");
            var resource = Minecraft.getInstance().getResourceManager().getResourceOrThrow(id);
            try (var reader = new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
                var root = JsonParser.parseReader(reader).getAsJsonObject();
                for (var value : root.getAsJsonArray("textures")) {
                    var t = value.getAsJsonObject();
                    mesh.textures.add(new Texture(ResourceLocation.fromNamespaceAndPath(Mig29Mod.MOD_ID,
                            "textures/entity/" + t.get("file").getAsString()), t.get("width").getAsFloat(), t.get("height").getAsFloat()));
                }
                for (var entry : root.getAsJsonObject("pivots").entrySet()) {
                    var a = entry.getValue().getAsJsonArray();
                    mesh.pivots.put(entry.getKey(), new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()));
                }
                for (var value : root.getAsJsonArray("batches")) {
                    var b = value.getAsJsonObject(); var array = b.getAsJsonArray("vertices");
                    float[] data = new float[array.size()];
                    for (int i=0;i<data.length;i++) data[i]=array.get(i).getAsFloat();
                    mesh.batches.add(new Batch(b.get("texture").getAsInt(), b.get("channel").getAsString(), data));
                }
            }
            return mesh;
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to load MiG-29 mesh", exception);
        }
    }

    private Mig29Mesh() {}
}
