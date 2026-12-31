/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.bernasdzn.voltaic.client.board;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.client.guide.GuideClient;
import io.github.bernasdzn.voltaic.guide.MachineFile;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

/**
 * Board layouts saved on this computer, as Create keeps schematics: one text file per
 * layout ({@code .pcb}, the design's own text form) in {@code pcb_layouts} in the game
 * folder. Files can be copied between worlds, servers and players. The mod's own tested
 * layouts (docs/layouts, packed into the jar) are listed after them.
 */
public final class LayoutLibrary {
    public static final String EXTENSION = ".pcb";
    /** No layout is anywhere near this; it keeps a stray big file from being read whole. */
    private static final long MAX_BYTES = 256 * 1024;

    private LayoutLibrary() {}

    /** Where the ready-made layouts are among the mod's assets, one folder per group. */
    private static final String READY_MADE = "layouts";
    /** The group of the boards inside the shipped machines. */
    static final String MACHINES = "machines";
    @Nullable
    private static List<Entry> machineBoards;

    /**
     * One layout: its design, or null if the file can't be read. {@code group} is the kind of a
     * ready-made layout (radio, logic, ...) and null for the player's own files. {@code machine} is
     * the shipped machine it is a board of, if it is one.
     */
    public record Entry(String name, @Nullable String group, @Nullable String machine, long modified,
        @Nullable BoardDesign design) {}

    public static Path folder() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("pcb_layouts");
    }

    /** The file name a layout called {@code name} is saved under. */
    public static String fileName(String name) {
        StringBuilder sb = new StringBuilder();
        for (char c : name.trim().toCharArray()) {
            if (Character.isLetterOrDigit(c) || c == ' ' || c == '-' || c == '_' || c == '.') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        String base = sb.toString().replaceAll("^[. ]+|[. ]+$", "");
        if (base.isEmpty()) {
            base = "board";
        }
        return base + EXTENSION;
    }

    /** Saves a design under its name. Returns true if it replaced a file of that name. */
    public static boolean save(BoardDesign design) throws IOException {
        Path dir = folder();
        Files.createDirectories(dir);
        Path file = dir.resolve(fileName(design.name()));
        boolean existed = Files.exists(file);
        Files.writeString(file, design.encode(), StandardCharsets.UTF_8);
        return existed;
    }

    /** Every layout in the folder, newest first. */
    public static List<Entry> list() {
        List<Entry> out = new ArrayList<>();
        Path dir = folder();
        if (!Files.isDirectory(dir)) {
            return out;
        }
        try (Stream<Path> files = Files.list(dir)) {
            files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(EXTENSION))
                .filter(Files::isRegularFile)
                .forEach(p -> out.add(read(p)));
        } catch (IOException e) {
            return out;
        }
        out.sort(Comparator.comparingLong(Entry::modified).reversed());
        return out;
    }

    private static Entry read(Path p) {
        String file = p.getFileName().toString();
        String name = file.substring(0, file.length() - EXTENSION.length());
        long modified = 0;
        BoardDesign design = null;
        try {
            modified = Files.getLastModifiedTime(p).toMillis();
            if (Files.size(p) <= MAX_BYTES) {
                design = BoardDesign.decode(Files.readString(p, StandardCharsets.UTF_8).trim());
            }
        } catch (IOException | RuntimeException e) {
            design = null;
        }
        return new Entry(name, null, null, modified, design);
    }

    /** The group of the chips that come with the mod. */
    static final String CHIPS = "dies";
    @Nullable
    private static List<BoardDesign> readyChips;

    /** Every chip there is a sheet of: the player's own, newest first, and the mod's. */
    static List<BoardDesign> chips() {
        if (readyChips == null) {
            readyChips = read(READY_MADE + "/" + CHIPS).stream().map(Entry::design).toList();
        }
        List<BoardDesign> out = new ArrayList<>();
        list().stream().map(Entry::design).filter(d -> d != null && d.isDie()).forEach(out::add);
        out.addAll(readyChips);
        return out;
    }

    /** The mod's own layouts, by group and name. */
    public static List<Entry> readyMade() {
        List<Entry> out = read(READY_MADE);
        // of the machines' files, only what stands in none of them, such as a card to begin one's own from
        List<Entry> inMachines = machineBoards();
        out.removeIf(e -> e.machine() != null && inMachines.stream().anyMatch(m -> m.design().sameLayout(e.design())));
        out.addAll(inMachines);
        out.sort(Comparator.comparing(Entry::group).thenComparing(e -> e.machine() == null ? "" : e.machine()).thenComparing(Entry::name));
        return out;
    }

    /** What layouts the mod has in a folder of its own and those in it. */
    private static List<Entry> read(String folder) {
        List<Entry> out = new ArrayList<>();
        Minecraft.getInstance().getResourceManager()
            .listResources(folder, id -> id.getNamespace().equals(Voltaic.MOD_ID) && id.getPath().endsWith(EXTENSION))
            .forEach((id, resource) -> {
                String[] at = id.getPath().split("/");
                String kind = at[at.length - 2], file = at[at.length - 1];
                try (InputStream in = resource.open()) {
                    BoardDesign design = BoardDesign.decode(new String(in.readAllBytes(), StandardCharsets.UTF_8).trim());
                    out.add(new Entry(design.name(), kind, kind.equals(MACHINES) ? file.substring(0, file.indexOf('_')) : null, 0, design));
                } catch (IOException | RuntimeException e) {
                    Voltaic.LOGGER.warn("Can't read the ready-made layout {}", id, e);
                }
            });
        out.sort(Comparator.comparing(Entry::group).thenComparing(e -> e.machine() == null ? "" : e.machine()).thenComparing(Entry::name));
        return out;
    }

    /** The different boards of every machine that comes as a schematic, read once. */
    private static List<Entry> machineBoards() {
        if (machineBoards == null) {
            List<Entry> out = new ArrayList<>();
            try {
                for (String machine : MachineFile.names()) {
                    if (GuideClient.book().page("ready/" + machine) == null) {
                        continue; // one half of another, which has them all
                    }
                    List<BoardDesign> seen = new ArrayList<>();
                    for (MachineFile.Placed p : MachineFile.read(machine).blocks) {
                        BoardDesign d = MachineFile.board(p);
                        if (d != null && seen.stream().noneMatch(d::sameLayout)) {
                            seen.add(d);
                            out.add(new Entry(d.name(), MACHINES, machine, 0, d));
                        }
                    }
                }
            } catch (IOException | RuntimeException e) {
                Voltaic.LOGGER.warn("Can't read the machines' boards", e);
            }
            machineBoards = List.copyOf(out);
        }
        return machineBoards;
    }
}
