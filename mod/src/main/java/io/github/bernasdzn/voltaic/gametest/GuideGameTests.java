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
package io.github.bernasdzn.voltaic.gametest;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.guide.GuideBook;
import io.github.bernasdzn.voltaic.guide.GuideCheck;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuideGameTests {
    /** Items only an old world or a machine's insides hold. */
    private static final Set<ResourceLocation> HIDDEN = Set.of("card_frame", "electrolytic_refinery", "laminator",
        "process_tank", "screen_printer", "machine_frame").stream()
        .map(Voltaic::asResource).collect(Collectors.toUnmodifiableSet());

    private GuideGameTests() {}

    /**
     * Every page of the in-game guide holds: it parses, its links lead somewhere, its terminals
     * and leads exist, its live circuits build and run, and every item and board part has one.
     * Prints a line for each mistake. {@code -Pvoltaic.guide=power/} runs only the live circuits of
     * the pages so named and prints what they read.
     */
    @GameTest(template = "bench", timeoutTicks = 2000)
    public static void guidePagesHold(GameTestHelper h) {
        if (RadioGameTests.skip(h, "guidePagesHold")) {
            return;
        }
        Path assets = ModList.get().getModFileById(Voltaic.MOD_ID).getFile().findResource("assets", Voltaic.MOD_ID);
        try {
            GuideBook book = GuideBook.load(assets);
            String only = System.getProperty("voltaic.guide", "");
            GuideCheck.Report r = GuideCheck.check(book, HIDDEN, only);
            if (!only.isEmpty()) {
                r.readings().forEach(p -> Voltaic.LOGGER.info("guide reads: {}", p));
            }
            List<String> wrong = new ArrayList<>(r.mistakes());
            wrong.addAll(r.unwritten());
            wrong.forEach(p -> Voltaic.LOGGER.error("guide: {}", p));
            Voltaic.LOGGER.info("guide: {} pages, {} terms, {} mistakes, {} unwritten", book.pages().size(),
                book.terms().size(), r.mistakes().size(), r.unwritten().size());
            h.assertTrue(wrong.isEmpty(), wrong.size() + " mistakes in the guide; first: "
                + (wrong.isEmpty() ? "" : wrong.get(0)));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        h.succeed();
    }

    /** Every part with a type number on it has its model on a placed board: one without is a magenta cube there. */
    @GameTest(template = "bench")
    public static void chipsHaveTheirModels(GameTestHelper h) {
        for (BoardDesign.Kind kind : BoardDesign.Kind.values()) {
            String model = "/assets/voltaic/models/block/board/" + kind.name().toLowerCase(Locale.ROOT) + ".json";
            h.assertTrue(!kind.isIntegrated() || Voltaic.class.getResource(model) != null, "no " + model);
        }
        h.succeed();
    }
}
