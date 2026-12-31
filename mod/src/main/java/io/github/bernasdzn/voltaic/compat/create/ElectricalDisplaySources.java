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
package io.github.bernasdzn.voltaic.compat.create;

import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.source.NumericSingleLineDisplaySource;
import com.simibubi.create.content.redstone.displayLink.source.PercentOrProgressBarDisplaySource;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import com.simibubi.create.foundation.gui.ModularGuiLineBuilder;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.bernasdzn.voltaic.content.battery.BatteryBlockEntity;
import io.github.bernasdzn.voltaic.content.meter.WattHourMeterBlockEntity;
import io.github.bernasdzn.voltaic.content.nuclear.ReactorGaugeBlockEntity;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.Locale;
import java.util.function.ToDoubleFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** Display Link sources: what Voltaic blocks can show on Create's displays, nixie tubes and signs. */
public final class ElectricalDisplaySources {
    private ElectricalDisplaySources() {}

    /** One measured quantity of a {@link Readout}: volts, amps, watts or hertz. */
    public static class Reading extends NumericSingleLineDisplaySource {
        private final ToDoubleFunction<Readout> value;
        private final String unit;

        public Reading(ToDoubleFunction<Readout> value, String unit) {
            this.value = value;
            this.unit = unit;
        }

        @Override
        protected MutableComponent provideLine(DisplayLinkContext context, DisplayTargetStats stats) {
            if (!(context.getSourceBlockEntity() instanceof Readout readout)) {
                return ZERO.copy();
            }
            double v = value.applyAsDouble(readout);
            if (Double.isNaN(v)) {
                return Component.literal("-");
            }
            if (unit.equals("Hz")) {
                return Component.literal(String.format(Locale.ROOT, "%.2f Hz", v));
            }
            return Component.literal(Units.si(v, unit));
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext context) {
            return true;
        }

        /** Whoever watches a circuit wants to know sooner than every five seconds. */
        @Override
        public int getPassiveRefreshTicks() {
            return 10;
        }
    }

    /** A watt-hour meter's register, as its dials show it. */
    public static class Energy extends NumericSingleLineDisplaySource {
        @Override
        protected MutableComponent provideLine(DisplayLinkContext context, DisplayTargetStats stats) {
            if (!(context.getSourceBlockEntity() instanceof WattHourMeterBlockEntity meter)) {
                return ZERO.copy();
            }
            return Component.literal(WattHourMeterBlockEntity.formatRegister(meter.registerKwh()));
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext context) {
            return true;
        }
    }

    /** What a reactor gauge is set to, as its goggles say it. */
    public static class Gauge extends NumericSingleLineDisplaySource {
        @Override
        protected MutableComponent provideLine(DisplayLinkContext context, DisplayTargetStats stats) {
            return context.getSourceBlockEntity() instanceof ReactorGaugeBlockEntity gauge && gauge.connected() ? Component.empty().append(gauge.reading().text(gauge.value()))
                : Component.literal("-");
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext context) {
            return true;
        }

        @Override
        public int getPassiveRefreshTicks() {
            return 10;
        }
    }

    /** A battery bank's state of charge, as a percentage or a progress bar. */
    public static class BatteryCharge extends PercentOrProgressBarDisplaySource {
        @Override
        protected Float getProgress(DisplayLinkContext context) {
            return context.getSourceBlockEntity() instanceof BatteryBlockEntity battery ? battery.bankCharge() : null;
        }

        @Override
        protected boolean progressBarActive(DisplayLinkContext context) {
            return context.sourceConfig().getInt("Mode") != 0;
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext context) {
            return true;
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void initConfigurationWidgets(DisplayLinkContext context, ModularGuiLineBuilder builder, boolean isFirstLine) {
            super.initConfigurationWidgets(context, builder, isFirstLine);
            if (isFirstLine) {
                return;
            }
            builder.addSelectionScrollInput(0, 120,
                (si, l) -> si.forOptions(CreateLang.translatedOptions("display_source.fill_level", "percent", "progress_bar"))
                    .titled(CreateLang.translateDirect("display_source.fill_level.display")),
                "Mode");
        }
    }
}
