package cn.kuzuanpa.ktfruaddon.client.render;

import net.minecraftforge.client.model.obj.Face;
import net.minecraftforge.client.model.obj.GroupObject;
import net.minecraftforge.client.model.obj.TextureCoordinate;
import net.minecraftforge.client.model.obj.Vertex;
import net.minecraftforge.client.model.obj.WavefrontObject;

import java.util.*;

import static org.lwjgl.opengl.GL11.GL_QUADS;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;

/** Immutable, generation-local geometry. The Forge object tree is needed only while indexing. */
final class ModelMesh {
    private final List<Group> all;
    private final Map<String, List<Group>> named = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    ModelMesh(String source, WavefrontObject obj) {
        List<Group> groups = new ArrayList<>();
        for (GroupObject raw : obj.groupObjects) {
            if (raw == null || raw.faces.isEmpty()) continue;
            Group group = new Group(source, raw);
            groups.add(group);
            named.computeIfAbsent(group.name, key -> new ArrayList<>()).add(group);
        }
        all = Collections.unmodifiableList(groups);
        named.replaceAll((name, list) -> Collections.unmodifiableList(list));
    }

    List<Group> groups(String name) {
        return name == null ? all : named.getOrDefault(name, Collections.emptyList());
    }

    static final class Group {
        final String name;
        final int mode;
        final ModelStats stats;
        private final float[] vertices, normals;
        private final int[] normalIndex, indices;

        private Group(String source, GroupObject raw) {
            name = raw.name;
            mode = raw.glDrawingMode;
            stats = ModelStats.ENABLED ? new ModelStats(source, name) : null;
            int size = mode == GL_TRIANGLES ? 3 : mode == GL_QUADS ? 4 : 0;
            if (size == 0) throw new IllegalArgumentException("Unsupported primitive in " + name);
            indices = new int[raw.faces.size() * size];
            Map<Key, Integer> points = new HashMap<>(), directions = new HashMap<>();
            int corner = 0;
            for (Face face : raw.faces) {
                if (face.vertices.length != size) throw new IllegalArgumentException("Mixed faces in " + name);
                Vertex n = face.faceNormal; // Intentional flat shading, even when the OBJ supplies smooth vn.
                int normal = intern(directions, new Key(-1, n.x, n.y, n.z));
                for (int i = 0; i < size; i++) {
                    Vertex v = face.vertices[i];
                    TextureCoordinate uv = face.textureCoordinates == null ? null : face.textureCoordinates[i];
                    indices[corner++] = intern(points, new Key(normal, v.x, v.y, v.z,
                            uv == null ? 0 : uv.u, uv == null ? 0 : uv.v));
                }
            }
            vertices = pack(points, 5);
            normals = pack(directions, 3);
            normalIndex = new int[points.size()];
            points.forEach((key, index) -> normalIndex[index] = key.normal);
        }

        int indexCount() {return indices.length;}
        int index(int corner) {return indices[corner];}
        int vertexCount() {return normalIndex.length;}
        float x(int i) {return vertices[i * 5];}
        float y(int i) {return vertices[i * 5 + 1];}
        float z(int i) {return vertices[i * 5 + 2];}
        float u(int i) {return vertices[i * 5 + 3];}
        float v(int i) {return vertices[i * 5 + 4];}
        int normalCount() {return normals.length / 3;}
        int normal(int i) {return normalIndex[i];}
        float nx(int n) {return normals[n * 3];}
        float ny(int n) {return normals[n * 3 + 1];}
        float nz(int n) {return normals[n * 3 + 2];}
    }

    private static int intern(Map<Key, Integer> map, Key key) {
        Integer index = map.get(key);
        if (index == null) {
            index = map.size();
            map.put(key, index);
        }
        return index;
    }

    private static float[] pack(Map<Key, Integer> map, int stride) {
        float[] data = new float[map.size() * stride];
        map.forEach((key, index) -> System.arraycopy(key.values, 0, data, index * stride, stride));
        return data;
    }

    private static final class Key {
        final int normal;
        final float[] values;

        Key(int normal, float... values) {
            this.normal = normal;
            this.values = values;
        }

        @Override public int hashCode() {return 31 * normal + Arrays.hashCode(values);}
        @Override public boolean equals(Object other) {
            return other instanceof Key && normal == ((Key) other).normal && Arrays.equals(values, ((Key) other).values);
        }
    }
}
