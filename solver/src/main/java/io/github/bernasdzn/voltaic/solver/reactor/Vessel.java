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
package io.github.bernasdzn.voltaic.solver.reactor;

import java.util.Arrays;

/**
 * A reactor of the pressurised-water sort: a steel vessel, 3 m across and 5 m high, with the {@link Core} standing in water that
 * slows its neutrons and carries its heat away, and a cushion of steam over the water that keeps it from boiling.
 *
 * <p>The water is followed in ten layers. A pump outside takes hot water from above the core and brings it back cooler to under
 * it ({@link #draw}, {@link #pour}); inside, warm water also rises by itself. The steam's pressure is that of the hottest water. When it
 * gets too high a valve lets steam out, and with it water that is gone for good. A core that no water covers any more keeps on
 * heating itself: its steel tubes burn in the steam, which leaves hydrogen, then they melt, and in the end the core goes through
 * the bottom.
 *
 * <p>All in real units. {@link #SCALE} is what they are to those of the game.
 */
public final class Vessel {
    /** Real watts to one watt of the game. */
    public static final double SCALE = 1000;
    /** Kilograms of cold water in a bucket: it is a block of water. */
    public static final double BUCKET = 1000;

    private static final double RADIUS = 1.35, FLOOR = Math.PI * RADIUS * RADIUS;
    /** Heights: under the core, of the core, over it; metres. */
    private static final double BELOW = 0.35, CORE = Fuel.LENGTH / 100, ABOVE = 1.35;
    private static final double SOLID = (1 - Lattice.WATER) * Fuel.SIDE * Fuel.SIDE * 1e-4;
    private static final int LAYERS = Core.CUTS + 2, TOP = LAYERS - 1;
    private static final double CUT = CORE / Core.CUTS;
    /** The pipes' nozzle sits this far over the core. */
    private static final double NOZZLE = 0.3;

    /** Where the valve begins to let steam out and where it is wide open, pascals, and how much, by the area of its throat, m&sup2;. */
    public static final double OPENS = 73e5, WIDE = 80e5;
    private static final double THROAT = 0.012;
    /** What the steel stands. */
    public static final double BURSTS = 190e5;

    // a piece of an assembly: 640 rods, an eighth of their length
    private static final double METRES = Fuel.RODS * CUT, SURFACE = METRES * Math.PI * 2 * Fuel.TUBE_OUT * 0.01;
    private static final double PELLET_HEAT = METRES * Math.PI * Fuel.PELLET * Fuel.PELLET * 1e-4 * Fuel.DENSITY * 1000 * 310;
    private static final double STEEL = METRES * Math.PI * (Fuel.TUBE_OUT * Fuel.TUBE_OUT - Fuel.TUBE_IN * Fuel.TUBE_IN) * 1e-4 * 7900;
    private static final double TUBE_HEAT = STEEL * 560;
    /** From the middle of a pellet out to the tube, W/K. */
    private static final double INNER = METRES / 0.0178;
    /** Where steel melts, and uranium dioxide with steel in it, &deg;C. */
    public static final double STEEL_MELTS = 1427, FUEL_MELTS = 2500;
    private static final double FUEL_BOILS = 4500;
    /** Less water than this in a layer is no more than wet steel, kg. */
    private static final double DREGS = 40;
    private static final double STEAM_HEAT = 2600;
    private static final double RADIATES = 5.67e-8 * 0.7;

    private final Core core = new Core();
    // water by layers
    private final double[] mass = new double[LAYERS], heat = new double[LAYERS], celsius = new double[LAYERS], bubbles = new double[LAYERS];
    private final double[] room = new double[LAYERS];
    // the core's pieces
    private final double[][] pellet = new double[Core.PLACES][Core.CUTS], tube = new double[Core.PLACES][Core.CUTS], touch = new double[Core.PLACES][Core.CUTS];
    private final double[][] rust = new double[Core.PLACES][Core.CUTS];
    /** W/m&sup2; into the water, as it has been of late. */
    private final double[][] flows = new double[Core.PLACES][Core.CUTS];
    private final boolean[][] film = new boolean[Core.PLACES][Core.CUTS];
    private double air = 20;
    /** Moles of gas that isn't steam over the water. */
    private double airy, hydrogen;
    private double valve;
    private boolean held;
    private double pressure = Steam.ATMOSPHERE;
    private boolean breached;
    private double onFloor, burst;
    // of the last step
    private double lostSteam, lostWater, lostHydrogen;
    private double steaming;

    public Vessel() {
        Arrays.fill(celsius, 20);
        for (int p = 0; p < Core.PLACES; p++) {
            Arrays.fill(pellet[p], 20);
            Arrays.fill(tube[p], 20);
            Arrays.fill(touch[p], 1000);
        }
        rooms();
        breathe();
    }

    public Core core() {
        return core;
    }

    private void rooms() {
        double solid = core.loaded() * SOLID;
        room[0] = FLOOR * BELOW;
        for (int k = 1; k < TOP; k++) {
            room[k] = (FLOOR - solid) * CUT;
        }
        room[TOP] = FLOOR * ABOVE;
    }

    private double allRoom() {
        double sum = 0;
        for (double r : room) {
            sum += r;
        }
        return sum;
    }

    // ---- by the pipes -------------------------------------------------------------------------

    /** Water comes in under the core. */
    public void pour(double kilograms, double degrees) {
        mass[0] += kilograms;
        heat[0] += kilograms * Steam.heat(degrees);
        celsius[0] = Steam.celsius(heat[0] / mass[0]);
    }

    /** How much more cold water it takes, kg. */
    public double takes() {
        double free = allRoom() - volume();
        return Math.max(0, free * 0.97 * Steam.water(20));
    }

    /** What could be drawn from the nozzle over the core now, kg. */
    public double gives() {
        int k = nozzleLayer();
        if (k < 0) {
            return 0;
        }
        double over = level() - (k == TOP ? CORE + NOZZLE : CORE);
        return Math.max(0, over * FLOOR * density(TOP));
    }

    private int nozzleLayer() {
        return level() > CORE + NOZZLE ? TOP : -1;
    }

    /** Draws hot water off above the core; says how much came. Its temperature is {@link #hot}. */
    public double draw(double kilograms) {
        double m = Math.min(kilograms, gives());
        if (m > 0) {
            heat[TOP] -= m * heat[TOP] / mass[TOP];
            mass[TOP] -= m;
        }
        return m;
    }

    /** As if it had been running steadily for days at this power: full of water that leaves it this hot, pumped this fast. The rods are set to what that takes. */
    public void settle(double watts, double hottest, double kgPerSecond) {
        double rise = watts / kgPerSecond / Steam.capacity(hottest);
        rooms();
        for (int k = 0; k < LAYERS; k++) {
            celsius[k] = hottest - rise * (TOP - k) / TOP;
            bubbles[k] = 0;
            mass[k] = room[k] * (k == TOP ? 0.75 : 1) * Steam.water(celsius[k]);
            heat[k] = mass[k] * Steam.heat(celsius[k]);
        }
        pumped = kgPerSecond;
        breathe();
        for (int round = 0; round < 4; round++) {
            for (int p = 0; p < Core.PLACES; p++) {
                for (int h = 0; h < Core.CUTS; h++) {
                    tube[p][h] = celsius[h + 1];
                    pellet[p][h] = celsius[h + 1] + (round == 0 ? 0 : core.share(p, h) * watts / INNER);
                }
            }
            tell();
            if (round == 0) {
                core.settle();
            } else {
                core.settle(watts);
            }
        }
    }

    // ---- by hand --------------------------------------------------------------------------------

    public void setAir(double degrees) {
        air = degrees;
    }

    /** Holds the valve open, to let the pressure go. */
    public void setValve(boolean open) {
        held = open;
    }

    /** Whether one can open it: no steam under the lid, no chain reaction. */
    public boolean canOpen() {
        return hot() < 95 && core.watts() < 1e5 && !breached;
    }

    /** Puts an assembly in or takes it out (null). */
    public void setFuel(int place, Fuel fuel) {
        core.setFuel(place, fuel);
        double t = level() > 0 ? celsius[1] : air;
        Arrays.fill(pellet[place], t);
        Arrays.fill(tube[place], t);
        Arrays.fill(touch[place], 1000);
        Arrays.fill(rust[place], 0);
        Arrays.fill(film[place], false);
        rooms();
        rise();
    }

    // ---- the water --------------------------------------------------------------------------------

    /** kg/m&sup3; of a layer, bubbles and all. */
    private double density(int k) {
        return Steam.water(celsius[k]) * (1 - bubbles[k]);
    }

    /** m&sup3; that the water fills. */
    private double volume() {
        double sum = 0;
        for (int k = 0; k < LAYERS; k++) {
            sum += mass[k] / density(k);
        }
        return sum;
    }

    /** How high the water stands over the foot of the fuel, metres; negative under it. */
    public double level() {
        double v = volume(), h = -BELOW;
        for (int k = 0; k < LAYERS; k++) {
            double high = k == 0 ? BELOW : k == TOP ? ABOVE : CUT;
            if (v <= room[k]) {
                return h + high * v / room[k];
            }
            v -= room[k];
            h += high;
        }
        return h;
    }

    /** Water flows up or down until each layer is full that has water over it. */
    private void rise() {
        for (int k = 0; k < TOP; k++) {
            double want = room[k] * density(k);
            if (mass[k] > want) {
                move(k, k + 1, mass[k] - want);
            } else {
                for (int j = k + 1; j < LAYERS && mass[k] < want - 1e-9; j++) {
                    move(j, k, Math.min(mass[j], want - mass[k]));
                }
            }
        }
        for (int k = 0; k < LAYERS; k++) {
            if (mass[k] < 1e-6) {
                mass[k] = heat[k] = 0;
                // nothing there: as warm as the steam over what is left
                celsius[k] = k == 0 ? air : celsius[k - 1];
            } else {
                celsius[k] = Steam.celsius(heat[k] / mass[k]);
            }
        }
    }

    private void move(int from, int to, double kg) {
        if (kg <= 0 || mass[from] <= 0) {
            return;
        }
        double h = kg * heat[from] / mass[from];
        mass[from] -= kg;
        heat[from] -= h;
        mass[to] += kg;
        heat[to] += h;
        celsius[to] = Steam.celsius(heat[to] / mass[to]);
    }

    /** The layer with the water's surface in it. */
    private int surface() {
        for (int k = TOP; k > 0; k--) {
            if (mass[k] > 0.03 * room[k] * 700) {
                return k;
            }
        }
        return 0;
    }

    private void breathe() {
        double over = Math.max(0.2, allRoom() - volume());
        double t = hot();
        if (t < 95 && hydrogen < 1) {
            // cold, it stands open to the air
            airy = Steam.ATMOSPHERE * over / (8.314 * (t + 273.15));
            pressure = Steam.ATMOSPHERE;
            return;
        }
        pressure = Steam.pressure(t) + (airy + hydrogen / 0.002016) * 8.314 * (t + 273.15) / over;
    }

    // ---- a step -------------------------------------------------------------------------------------

    /** Another {@code dt} seconds. */
    public void step(double dt) {
        lostSteam = lostWater = lostHydrogen = 0;
        rooms();
        rise();
        breathe();
        double degrees = core.loaded() == 0 ? 0 : 1 / (core.loaded() * Core.CUTS * PELLET_HEAT);
        tell();
        core.step(dt, degrees);
        stir(dt);
        if (!breached) {
            cool(dt);
        }
        boil(dt);
        breathe();
        vent(dt);
        rise();
        breathe();
        if (pressure > BURSTS || burst > 0.02) {
            breached = true;
        }
        if (breached) {
            // whatever is in it runs out
            double gone = 1 - Math.exp(-dt / 6);
            for (int k = 0; k < LAYERS; k++) {
                lostWater += mass[k] * gone;
                mass[k] *= 1 - gone;
                heat[k] *= 1 - gone;
            }
            pressure = Steam.ATMOSPHERE;
        }
    }

    private void tell() {
        double level = level();
        for (int k = 0; k < LAYERS; k++) {
            double full = share(k, level);
            core.setWater(k, celsius[k], 1e-3 * (full * density(k) + (1 - full) * Steam.vapour(celsius[k])));
        }
        for (int p = 0; p < Core.PLACES; p++) {
            for (int h = 0; h < Core.CUTS; h++) {
                core.setPellets(p, h, pellet[p][h]);
            }
        }
    }

    /** How much of a layer is under water, 0 to 1. */
    private double share(int k, double level) {
        double foot = k == 0 ? -BELOW : k == TOP ? CORE : (k - 1) * CUT, high = k == 0 ? BELOW : k == TOP ? ABOVE : CUT;
        return Math.max(0, Math.min(1, (level - foot) / high));
    }

    /** Warm water rises in the core and comes down along the wall. */
    private void stir(double dt) {
        if (level() < CORE + 0.05) {
            // the layers still mix a little, warm ones from below
            for (int k = 0; k < TOP; k++) {
                if (mass[k + 1] > 0 && celsius[k] > celsius[k + 1]) {
                    swap(k, k + 1, Math.min(mass[k], mass[k + 1]) * Math.min(0.5, dt * 0.5));
                }
            }
            return;
        }
        double warmer = Math.max(0, (celsius[TOP - 1] + celsius[TOP / 2]) / 2 - celsius[0]);
        double flow = Math.min(0.4 * mass[TOP], 350 * Math.sqrt(warmer) * dt);
        for (int k = 0; k < TOP; k++) {
            flow = Math.min(flow, 0.4 * mass[k]);
        }
        double down = flow * heat[TOP] / mass[TOP];
        double[] up = new double[TOP];
        for (int k = 0; k < TOP; k++) {
            up[k] = flow * heat[k] / mass[k];
        }
        heat[TOP] -= down;
        heat[0] += down;
        for (int k = 0; k < TOP; k++) {
            heat[k] -= up[k];
            heat[k + 1] += up[k];
        }
        for (int k = 0; k < LAYERS; k++) {
            celsius[k] = Steam.celsius(heat[k] / mass[k]);
        }
        moving = flow / dt;
    }

    private double moving;

    private void swap(int a, int b, double kg) {
        double h = kg * (heat[a] / mass[a] - heat[b] / mass[b]);
        heat[a] -= h;
        heat[b] += h;
        celsius[a] = Steam.celsius(heat[a] / mass[a]);
        celsius[b] = Steam.celsius(heat[b] / mass[b]);
    }

    /** Told by whoever pumps: kg/s that go through the core. */
    public void setFlow(double kgPerSecond) {
        pumped = kgPerSecond;
    }

    private double pumped;

    /** Heat from the pellets to the tubes to the water, or to what steam there is. */
    private void cool(double dt) {
        double level = level(), boils = Steam.boilingPoint(pressure);
        double rhoW = Steam.water(boils), rhoV = Steam.vapour(boils), latent = Steam.latent(boils);
        // what a surface can hand over before a skin of steam comes between (Zuber)
        double tension = 0.2358 * Math.pow(Math.max(0.01, 1 - (boils + 273.15) / 647.1), 1.256) * (1 - 0.625 * (1 - (boils + 273.15) / 647.1));
        double most = 0.7 * 0.131 * latent * Math.sqrt(rhoV) * Math.pow(tension * 9.81 * (rhoW - rhoV), 0.25);
        double speed = (pumped + moving) / (45 * Lattice.WATER * Fuel.SIDE * Fuel.SIDE * 1e-4);
        double steam = steaming, drops = 0;
        // the steam that rises past bare tubes gets hotter on its way
        double sweep = Math.max(0.02 + pressure / 1e5 * 0.004, steaming) * STEAM_HEAT, gas = boils;
        int whole = 0;
        double molten = 0;
        for (int h = 0; h < Core.CUTS; h++) {
            int k = h + 1;
            double wet = share(k, level), t = celsius[k];
            double turbulent = 0.023 * Math.pow(Math.max(3000, speed * 0.0118 / 9.2e-5), 0.8) * 0.95 * 0.56 / 0.0118;
            // cold water around it takes more: it swallows the bubbles where they grow (Ivey and Morris)
            double cold = 1 + Math.min(4, 0.1 * Math.pow(rhoW / rhoV, 0.75) * Steam.capacity(t) * Math.max(0, boils - t) / latent);
            double limit = most * cold * Math.max(0.05, 1 - bubbles[k]) * (0.6 + 0.4 * Math.min(1, speed / 800));
            double gave = 0, tookSteam = 0, wind = Math.min(150, 12 + 14 * steaming);
            if (wet >= 1) {
                gas = t;
            } else {
                double meets = 0, offers = 0;
                for (int p = 0; p < Core.PLACES; p++) {
                    if (core.fuel(p) != null) {
                        meets += (1 - wet) * wind * SURFACE;
                        offers += (1 - wet) * wind * SURFACE * tube[p][h];
                    }
                }
                gas = (sweep * gas + offers) / (sweep + meets);
            }
            for (int p = 0; p < Core.PLACES; p++) {
                Fuel f = core.fuel(p);
                if (f == null) {
                    continue;
                }
                double q = core.heat(p, h), tb = tube[p][h];
                // --- under water
                double bath = 0;
                if (wet > 0) {
                    double over = tb - boils;
                    double flux = turbulent * Math.max(0, tb - t);
                    if (over > 0) {
                        double x = over / 22.65 * Math.exp(pressure / 1e5 / 87); // Thom
                        flux = Math.max(flux, 1e6 * x * x);
                    }
                    if (film[p][h] ? over < 200 + 5 * (boils - t) : flows[p][h] > limit) {
                        film[p][h] = !film[p][h];
                    }
                    if (film[p][h]) {
                        flux = (260 + 4 * Math.max(0, boils - t)) * Math.max(0, over) + RADIATES * (Math.pow(tb + 273, 4) - Math.pow(t + 273, 4));
                    }
                    flux = Math.min(flux, limit * 1.2);
                    bath = tb - t > 0.05 ? flux / (tb - t) : turbulent;
                }
                // --- in steam, and what it radiates past its neighbours to the wall
                double bare = 0;
                if (wet < 1) {
                    double outer = Math.hypot(Core.column(p) - 3, Core.row(p) - 3) > 2.7 ? 0.027 : 0.0012;
                    // as if the steam were as cold as the water: less of it by as much as it is hotter
                    double windy = wind * Math.max(0, Math.min(1, (tb - gas) / Math.max(1, tb - t)));
                    bare = (1 - 0.93 * f.broken) * (windy + outer * RADIATES * (Math.pow(tb + 273, 4) - Math.pow(t + 273, 4)) / Math.max(1, tb - t));
                }
                double g = (wet * bath + (1 - wet) * bare) * SURFACE;
                touch[p][h] += 0.5 * (g - touch[p][h]);
                g = touch[p][h];
                // --- steel in steam: it burns, and the hydrogen of the water is left
                double burn = 0;
                double tk = tb + 273.15;
                if (tb > 800 && steam > 0.01 && rust[p][h] < 1) {
                    double pace = 2.42e9 * Math.exp(-42_400 / tk), done = rust[p][h] * STEEL / SURFACE;
                    double grown = Math.sqrt(done * done + pace * dt) - done;
                    double kg = Math.min(Math.min(grown * SURFACE, STEEL * (1 - rust[p][h])), steam * dt * 2);
                    rust[p][h] += kg / STEEL;
                    double h2 = 0.0442 * kg;
                    hydrogen += h2;
                    burn = kg * 5.86e5 / dt;
                }
                // --- pellets and tube together, a step ahead (the bath stays as it is)
                double a = PELLET_HEAT * slower(pellet[p][h], FUEL_MELTS) / dt, b = TUBE_HEAT * slower(tb, STEEL_MELTS) / dt;
                double r1 = a * pellet[p][h] + q, r2 = b * tb + g * t + burn;
                double det = (a + INNER) * (b + INNER + g) - INNER * INNER;
                pellet[p][h] = (r1 * (b + INNER + g) + INNER * r2) / det;
                tube[p][h] = ((a + INNER) * r2 + INNER * r1) / det;
                if (pellet[p][h] > FUEL_BOILS) {
                    // too much at once: it turns to vapour, throws itself into the water, and that goes up in steam
                    pellet[p][h] = FUEL_BOILS;
                    tube[p][h] = Math.min(tube[p][h], FUEL_BOILS);
                    burst += 1.0 / (Core.PLACES * Core.CUTS);
                }
                double gives = g * (tube[p][h] - t);
                double toWater = wet * bath * SURFACE / Math.max(1e-9, (wet * bath + (1 - wet) * bare) * SURFACE);
                gave += gives * toWater;
                flows[p][h] += Math.min(1, dt / 0.3) * (wet * gives / SURFACE - flows[p][h]);
                tookSteam += gives * (1 - toWater);
                if (tube[p][h] > STEEL_MELTS) {
                    f.broken = Math.max(f.broken, Math.min(1, f.broken + dt / 60));
                }
                whole++;
                molten += pellet[p][h] > FUEL_MELTS + 100 ? 1 : 0;
            }
            if (mass[k] > DREGS) {
                heat[k] += gave * dt;
            }
            drops += tookSteam;
        }
        // a little of that comes back to the water's surface, by what drips from the lid
        int s = surface();
        if (mass[s] > DREGS) {
            heat[s] += 0.15 * drops * dt;
        }
        // a fifth of the core molten goes through the bottom in two minutes
        if (whole > 0 && molten / whole > 0.06) {
            onFloor += dt * molten / whole / 0.2 / 120;
            if (onFloor > 1) {
                breached = true;
            }
        }
        // the vessel itself, wrapped as it is, loses a little
        if (mass[s] > DREGS) {
            heat[s] -= Math.min(1500 * (celsius[s] - air) * dt, 0.01 * heat[s]);
        }
    }

    /** What melts takes up heat without getting hotter; here as a thicker heat round the melting point. */
    private static double slower(double t, double melts) {
        return t > melts && t < melts + 100 ? 4 : 1;
    }

    /** Layers that are too hot make steam, which rises through those above and warms them or gets out on top. */
    private void boil(double dt) {
        double boils = Steam.boilingPoint(pressure), up = 0;
        int s = surface();
        double latent = Steam.latent(boils), limit = Steam.heat(boils);
        double deep = Math.max(0, level());
        double area = FLOOR - core.loaded() * SOLID, rhoV = Math.max(0.3, Steam.vapour(boils));
        for (int k = 0; k < LAYERS; k++) {
            if (mass[k] <= 0) {
                bubbles[k] = 0;
                continue;
            }
            double own = Steam.heat(Math.min(Steam.HOTTEST, Steam.boilingPoint(pressure + 700 * 9.81 * Math.max(0, deep - (k - 1) * CUT))));
            double over = heat[k] - mass[k] * own;
            if (over > 0 && k != s) {
                double m = Math.min(over / latent, 0.5 * mass[k]);
                mass[k] -= m;
                heat[k] -= m * (limit + latent);
                up += m;
            } else if (over < 0 && up > 0) {
                // it meets colder water and is gone
                double m = Math.min(up, -over / latent);
                up -= m;
                mass[k] += m;
                heat[k] += m * (limit + latent);
            }
            double wind = up / dt / rhoV / area;
            double is = wind / (1.13 * (wind + Math.max(0.01, moving / 700 / area)) + 0.35);
            bubbles[k] += (Math.min(0.85, is) - bubbles[k]) * Math.min(1, dt / 0.4);
        }
        if (up > 0) {
            // it joins the steam over the water; by keeping that at the water's own pressure it warms the top layer
            mass[s] += up;
            heat[s] += up * (limit + latent);
        }
        steaming = up / dt;
    }

    private void vent(double dt) {
        if (breached) {
            return;
        }
        double t = hot();
        valve = Math.max(0, Math.min(1, (pressure - OPENS) / (WIDE - OPENS)));
        double over = volume() - 0.985 * allRoom();
        if (over > 0) {
            // no room left for steam: water goes out by the same way
            double kg = Math.min(over * density(TOP), 400 * dt);
            lostWater += kg;
            heat[TOP] -= kg * heat[TOP] / mass[TOP];
            mass[TOP] -= kg;
        }
        double open = held ? 1 : valve;
        if (open > 0 && pressure > 1.02 * Steam.ATMOSPHERE) {
            int s = surface();
            double steam = Steam.pressure(t), part = steam / pressure;
            double kg = open * THROAT * 1.45e-3 * pressure * dt * Math.min(1, (pressure / Steam.ATMOSPHERE - 1) * 2);
            double all = Math.max(0.2, allRoom() - volume()) * (Steam.vapour(t) + hydrogen / Math.max(0.2, allRoom() - volume()));
            double m = Math.min(kg * part, 0.02 * mass[s]);
            // more boils off the top at once
            mass[s] -= m;
            heat[s] -= m * (Steam.heat(t) + Steam.latent(t));
            lostSteam += m;
            double share = Math.min(1, kg / Math.max(1e-6, all));
            lostHydrogen += hydrogen * share;
            hydrogen -= hydrogen * share;
            airy -= airy * share;
            steaming = Math.max(steaming, m / dt);
        }
        if (mass[TOP] > 0) {
            celsius[TOP] = Steam.celsius(heat[TOP] / mass[TOP]);
        }
        int s = surface();
        if (mass[s] > 0) {
            celsius[s] = Steam.celsius(heat[s] / mass[s]);
        }
    }

    // ---- readings --------------------------------------------------------------------------------------

    /** The water over the core, or whatever is highest, &deg;C. */
    public double hot() {
        return celsius[surface()];
    }

    /** The water that comes in under it. */
    public double cold() {
        return celsius[0];
    }

    /** Mean of the water, &deg;C. */
    public double mean() {
        double h = 0, m = 0;
        for (int k = 0; k < LAYERS; k++) {
            h += heat[k];
            m += mass[k];
        }
        return m <= 0 ? air : Steam.celsius(h / m);
    }

    /** Pascals, over nothing. */
    public double pressure() {
        return pressure;
    }

    /** Kilograms of water in it. */
    public double water() {
        double m = 0;
        for (double x : mass) {
            m += x;
        }
        return m;
    }

    /** How full it is, 0 to 1. */
    public double full() {
        return Math.min(1, volume() / allRoom());
    }

    /** Where the top of the fuel is, on the same scale. */
    public double fullAtCore() {
        return 1 - room[TOP] / allRoom();
    }

    /** Heat the core gives now, watts. */
    public double watts() {
        return core.watts() * (1 - Afterglow.MOST) + core.afterglow();
    }

    /** The hottest tube, &deg;C. */
    public double hottestTube() {
        return most(tube);
    }

    public double hottestPellet() {
        return most(pellet);
    }

    private double most(double[][] t) {
        double m = 0;
        for (int p = 0; p < Core.PLACES; p++) {
            if (core.fuel(p) != null) {
                for (double x : t[p]) {
                    m = Math.max(m, x);
                }
            }
        }
        return m;
    }

    public double tube(int place) {
        double m = 0;
        for (double x : tube[place]) {
            m = Math.max(m, x);
        }
        return m;
    }

    /** Of the fuel's tubes, those that are broken. */
    public double damage() {
        double sum = 0;
        for (int p = 0; p < Core.PLACES; p++) {
            sum += core.fuel(p) == null ? 0 : core.fuel(p).broken;
        }
        return core.loaded() == 0 ? 0 : sum / core.loaded();
    }

    /** Whether its bottom has given way. */
    public boolean isBreached() {
        return breached;
    }

    /** Whether a runaway chain reaction tore it open, and not its own weight of molten fuel. */
    public boolean isBurst() {
        return breached && onFloor < 1;
    }

    public boolean valveOpen() {
        return lostSteam > 0;
    }

    /** Kilograms that went out in the last step: steam, water, hydrogen. */
    public double lostSteam() {
        return lostSteam;
    }

    public double lostWater() {
        return lostWater;
    }

    public double lostHydrogen() {
        return lostHydrogen;
    }

    /** Kilograms of hydrogen under the lid. */
    public double hydrogen() {
        return hydrogen;
    }

    /** Bubbles in the water at a layer, 0 to 1. */
    double bubbles(int layer) {
        return bubbles[layer];
    }

    // ---- saved -----------------------------------------------------------------------------------------

    private static final int EXTRA = 6;

    public double[] save() {
        double[] c = core.save();
        double[] d = new double[c.length + 3 * LAYERS + 4 * Core.PLACES * Core.CUTS + EXTRA];
        int i = 0;
        for (double x : c) {
            d[i++] = x;
        }
        for (int k = 0; k < LAYERS; k++) {
            d[i++] = mass[k];
            d[i++] = heat[k];
            d[i++] = bubbles[k];
        }
        for (int p = 0; p < Core.PLACES; p++) {
            for (int h = 0; h < Core.CUTS; h++) {
                d[i++] = pellet[p][h];
                d[i++] = tube[p][h];
                d[i++] = rust[p][h];
                d[i++] = film[p][h] ? 1 : 0;
            }
        }
        for (double x : new double[] {airy, hydrogen, valve, breached ? 1 : 0, onFloor, pressure}) {
            d[i++] = x;
        }
        return d;
    }

    /** What {@link #save} gave; the fuel has to be put in first. */
    public void load(double[] d) {
        int n = core.save().length;
        if (d.length != n + 3 * LAYERS + 4 * Core.PLACES * Core.CUTS + EXTRA) {
            return;
        }
        core.load(Arrays.copyOf(d, n));
        int i = n;
        for (int k = 0; k < LAYERS; k++) {
            mass[k] = d[i++];
            heat[k] = d[i++];
            bubbles[k] = d[i++];
            celsius[k] = mass[k] > 0 ? Steam.celsius(heat[k] / mass[k]) : air;
        }
        for (int p = 0; p < Core.PLACES; p++) {
            for (int h = 0; h < Core.CUTS; h++) {
                pellet[p][h] = d[i++];
                tube[p][h] = d[i++];
                rust[p][h] = d[i++];
                film[p][h] = d[i++] > 0;
            }
        }
        airy = d[i++];
        hydrogen = d[i++];
        valve = d[i++];
        breached = d[i++] > 0;
        onFloor = d[i++];
        pressure = d[i];
        rooms();
    }
}
