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
package io.github.bernasdzn.voltaic.solver;

import java.util.List;

/**
 * Which elements have an answer of their own to one of {@link Element}'s simulation hooks. Every hook is empty
 * by default and most elements leave most of them so (a resistor all but one), and asking every element of an
 * amplifier's 150 at every stage of every step cost more than the answers.
 */
final class Overrides {
    static final Overrides START_ITERATION = new Overrides("startIteration", double.class);
    static final Overrides DO_STEP = new Overrides("doStep", Stamper.class, Iteration.class);
    static final Overrides CALCULATE_CURRENT = new Overrides("calculateCurrent");
    static final Overrides STEP_FINISHED = new Overrides("stepFinished", double.class);
    static final Overrides ROLLBACK = new Overrides("rollback");
    static final Overrides NEXT_BREAKPOINT = new Overrides("nextBreakpoint", double.class);
    static final Overrides MAX_STEP = new Overrides("maxStep");
    static final Overrides MAX_STEP_UNTIL = new Overrides("maxStepUntil", double.class);

    private final String hook;
    private final Class<?>[] parameters;
    private final ClassValue<Boolean> answers = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> c = type; c != Element.class; c = c.getSuperclass()) {
                try {
                    c.getDeclaredMethod(hook, parameters);
                    return true;
                } catch (NoSuchMethodException e) {
                    // then perhaps what it extends
                }
            }
            return false;
        }
    };

    private Overrides(String hook, Class<?>... parameters) {
        this.hook = hook;
        this.parameters = parameters;
        try {
            Element.class.getDeclaredMethod(hook, parameters);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    boolean by(Element e) {
        return answers.get(e.getClass());
    }

    /** Those of {@code elements} that answer, in order. */
    Element[] among(List<Element> elements) {
        return elements.stream().filter(this::by).toArray(Element[]::new);
    }
}
