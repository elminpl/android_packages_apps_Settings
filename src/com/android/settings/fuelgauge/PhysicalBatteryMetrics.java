/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.fuelgauge;

import java.util.List;
import java.util.function.Function;

final class PhysicalBatteryMetrics {

    private static final double MICRO = 1_000_000.0;

    private PhysicalBatteryMetrics() {}

    static Double fromMicro(Long value) {
        return value == null ? null : value / MICRO;
    }

    private static Double energy(
            Long energy, Long charge, Long voltage) {
        if (energy != null) {
            return fromMicro(energy);
        }

        if (charge == null || voltage == null) {
            return null;
        }

        return (charge / MICRO) * (voltage / MICRO);
    }

    static Double energyNow(PhysicalBatterySnapshot.Pack p) {
        return energy(p.energyNow, p.chargeNow,
                p.designVoltage);
    }

    static Double energyFull(PhysicalBatterySnapshot.Pack p) {
        return energy(p.energyFull, p.chargeFull,
                p.designVoltage);
    }

    static Double energyDesign(PhysicalBatterySnapshot.Pack p) {
        return energy(p.energyDesign, p.chargeDesign,
                p.designVoltage);
    }

    static Double voltage(PhysicalBatterySnapshot.Pack p) {
        return fromMicro(p.voltage);
    }

    static Double current(PhysicalBatterySnapshot.Pack p) {
        return fromMicro(p.current);
    }

    static Double power(PhysicalBatterySnapshot.Pack p) {
        if (p.power != null) {
            return fromMicro(p.power);
        }

        if (p.current == null || p.voltage == null) {
            return null;
        }

        return Math.abs(p.current / MICRO)
                * (p.voltage / MICRO);
    }

    static Double signedPower(PhysicalBatterySnapshot.Pack p) {
        Double watts = power(p);

        if (watts == null) {
            return null;
        }

        if (watts == 0.0) {
            return 0.0;
        }

        if ("Charging".equals(p.status)) {
            return watts;
        }

        if ("Discharging".equals(p.status)) {
            return -watts;
        }

        return null;
    }

    static Integer capacity(PhysicalBatterySnapshot.Pack p) {
        if (p.capacity == null) {
            return null;
        }

        return (int) Math.min(100L, p.capacity);
    }

    private static Double ratio(Double full, Double design) {
        if (full == null || design == null || design <= 0) {
            return null;
        }

        return 100.0 * full / design;
    }

    static Double health(PhysicalBatterySnapshot.Pack p) {
        Double result = ratio(energyFull(p), energyDesign(p));

        if (result != null) {
            return result;
        }

        return ratio(fromMicro(p.chargeFull),
                fromMicro(p.chargeDesign));
    }

    private static Double sum(
            List<PhysicalBatterySnapshot.Pack> packs,
            Function<PhysicalBatterySnapshot.Pack, Double> metric) {

        if (packs.isEmpty()) {
            return null;
        }

        double total = 0.0;

        for (PhysicalBatterySnapshot.Pack pack : packs) {
            Double value = metric.apply(pack);

            if (value == null) {
                return null;
            }

            total += value;
        }

        return total;
    }

    static Double totalEnergyNow(
            List<PhysicalBatterySnapshot.Pack> packs) {
        return sum(packs, PhysicalBatteryMetrics::energyNow);
    }

    static Double totalEnergyFull(
            List<PhysicalBatterySnapshot.Pack> packs) {
        return sum(packs, PhysicalBatteryMetrics::energyFull);
    }

    static Double totalEnergyDesign(
            List<PhysicalBatterySnapshot.Pack> packs) {
        return sum(packs, PhysicalBatteryMetrics::energyDesign);
    }

    static Double totalHealth(
            List<PhysicalBatterySnapshot.Pack> packs) {
        return ratio(totalEnergyFull(packs),
                totalEnergyDesign(packs));
    }

    static Double totalPower(
            List<PhysicalBatterySnapshot.Pack> packs) {
        return sum(packs, PhysicalBatteryMetrics::signedPower);
    }
}
