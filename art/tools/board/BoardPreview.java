import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.bernasdzn.voltaic.client.board.look.BoardScene;
import io.github.bernasdzn.voltaic.client.board.look.BoardSurface;
import io.github.bernasdzn.voltaic.content.board.BoardLayout;
import io.github.bernasdzn.voltaic.content.board.PanelLayout;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Lays boards out as the game would (BoardScene, BoardSurface) and writes them down for preview.mjs:
 * see README.md here. Each argument is a .pcb file; boards stand side by side, everything at work
 * with --on, half burnt with --burnt, under brass casings with --covered.
 */
public class BoardPreview {
    static final Map<String, JsonObject> MODELS = new HashMap<>();

    static JsonObject model(String name) {
        return MODELS.computeIfAbsent(name, n -> {
            try {
                return JsonParser.parseString(Files.readString(Path.of("mod/src/main/resources/assets/voltaic/models/block/board/" + n + ".json"))).getAsJsonObject();
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
    }

    public static void main(String[] args) throws Exception {
        String out = args[0];
        boolean on = List.of(args).contains("--on"), burnt = List.of(args).contains("--burnt"),
            covered = List.of(args).contains("--covered");
        JsonObject scene = new JsonObject();
        JsonArray things = new JsonArray(), planes = new JsonArray();
        int n = 0;
        for (String arg : args) {
            if (!arg.endsWith(".pcb")) {
                continue;
            }
            BoardDesign d = BoardDesign.decode(Files.readString(Path.of(arg)).strip());
            float ox = 17 * n;
            Matrix4f base = new Matrix4f().translation(ox, 0, 0);
            List<BoardSurface.Shade> shades = new ArrayList<>();
            BoardScene.Stage stage = (m, at, finish, tint, alpha) -> {
                JsonObject t = new JsonObject();
                t.addProperty("model", m);
                float[] v = new Matrix4f(base).mul(at).get(new float[16]);
                JsonArray a = new JsonArray();
                for (float f : v) {
                    a.add(f);
                }
                t.add("at", a);
                if (tint != 0xFFFFFF) {
                    t.addProperty("tint", tint);
                }
                if (finish == BoardScene.Finish.LIGHT || finish == BoardScene.Finish.SHINING) {
                    t.addProperty("lit", true);
                    t.addProperty("alpha", alpha);
                }
                if (finish == BoardScene.Finish.LIGHT) {
                    t.addProperty("add", true);
                }
                if (finish == BoardScene.Finish.GLASS) {
                    t.addProperty("glass", true);
                }
                things.add(t);
                if (finish == BoardScene.Finish.SOLID) {
                    shades(m, at, shades);
                }
            };
            if (covered) {
                for (PanelLayout.Item item : PanelLayout.of(d).items()) {
                    Part p = d.parts().get(item.index());
                    BoardScene.onPanel(item, p, state(p, on), stage);
                }
                things.add(block("block/circuit_board_brass", base));
                n++;
                continue;
            }
            List<Matrix4f> places = BoardScene.places(d);
            for (int i = 0; i < places.size(); i++) {
                Part p = d.parts().get(i);
                BoardScene.body(p, burnt && p.x() % 3 == 0, places.get(i), stage);
            }
            BoardScene.fittings(d, stage);
            List<BoardSurface.Shade> still = new ArrayList<>(shades);
            for (int i = 0; i < places.size(); i++) {
                BoardScene.live(d.parts().get(i), state(d.parts().get(i), on), places.get(i), stage);
            }
            int[] face = BoardSurface.top(d, p -> burnt && p.kind() == Kind.WIRE && p.x() % 5 == 0 && p.y() % 4 == 0, burnt, still);
            BufferedImage im = new BufferedImage(BoardSurface.SIZE, BoardSurface.SIZE, BufferedImage.TYPE_INT_ARGB);
            im.setRGB(0, 0, BoardSurface.SIZE, BoardSurface.SIZE, face, 0, BoardSurface.SIZE);
            String file = new File(out).getAbsolutePath().replaceAll("\\.json$", "") + "-" + n + ".png";
            ImageIO.write(im, "png", new File(file));
            JsonObject plane = new JsonObject();
            plane.addProperty("image", file);
            double y = BoardLayout.PLATE_TOP + 0.02;
            // seen from above with the drawing's top left at x 16, z 16
            plane.add("quads", new Gson().toJsonTree(new double[][] {{ox + 16, y, 16, ox, y, 16, ox, y, 0, ox + 16, y, 0, 0, 0, 1, 0, 1, 1, 0, 1, 1}}));
            planes.add(plane);
            things.add(block("block/circuit_board", base));
            n++;
        }
        scene.add("things", things);
        scene.add("planes", planes);
        Files.writeString(Path.of(out), new Gson().toJson(scene));
    }

    static BoardScene.State state(Part p, boolean on) {
        int packed = p.kind() == Kind.SEVEN_SEGMENT ? 0b000_111_111_000_111_111_000_111 : 0x3050FF;
        return on ? new BoardScene.State(0.7, 0.9f, 0.3f, packed, false, 0) : new BoardScene.State(0.3, 0, 0, 0, false, 0);
    }

    static JsonObject block(String model, Matrix4f at) {
        JsonObject o = new JsonObject();
        o.addProperty("model", model);
        o.add("at", new Gson().toJsonTree(at.get(new float[16])));
        o.add("origin", new Gson().toJsonTree(new int[3]));
        return o;
    }

    /** What a model covers of the board under it. */
    static void shades(String name, Matrix4f at, List<BoardSurface.Shade> into) {
        for (JsonElement e : model(name).getAsJsonArray("elements")) {
            JsonArray a = e.getAsJsonObject().getAsJsonArray("from"), b = e.getAsJsonObject().getAsJsonArray("to");
            Vector3f p = at.transformPosition(new Vector3f(a.get(0).getAsFloat() - 8, a.get(1).getAsFloat(), a.get(2).getAsFloat() - 8));
            Vector3f q = at.transformPosition(new Vector3f(b.get(0).getAsFloat() - 8, b.get(1).getAsFloat(), b.get(2).getAsFloat() - 8));
            into.add(new BoardSurface.Shade(16 - Math.max(p.x, q.x), 16 - Math.max(p.z, q.z), 16 - Math.min(p.x, q.x), 16 - Math.min(p.z, q.z),
                Math.max(p.y, q.y) - BoardLayout.PLATE_TOP));
        }
    }
}
