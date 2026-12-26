package com.android.settings.fuelgauge;

import java.util.HashMap;
import java.util.Map;
import java.util.List;

public final class PhysicalBatteryMetricsTest {

    private static final String PREFIX = "vendor.pc.battery.";
    private static int passed;

    private static void check(String name, boolean result) {
        if (!result) {
            throw new AssertionError("[FAIL] " + name);
        }
        passed++;
        System.out.println("[PASS] " + name);
    }

    private static void near(
            String name, Double actual, double expected) {
        check(name, actual != null
                && Math.abs(actual - expected) < 0.000001);
    }

    private static Map<String, String> fixture() {
        Map<String, String> p = new HashMap<>();
        p.put(PREFIX + "generation", "2");
        p.put(PREFIX + "count", "2");

        put(p, 0, "name", "BAT1");
        put(p, 0, "capacity", "100");
        put(p, 0, "energy_now", "13144000");
        put(p, 0, "energy_full", "13144000");
        put(p, 0, "energy_design", "36024000");
        put(p, 0, "voltage", "11400000");
        put(p, 0, "power", "5705000");
        put(p, 0, "status", "Discharging");

        put(p, 1, "name", "BAT2");
        put(p, 1, "capacity", "95");
        put(p, 1, "energy_now", "10807000");
        put(p, 1, "energy_full", "11434000");
        put(p, 1, "energy_design", "36024000");
        put(p, 1, "voltage", "11400000");
        put(p, 1, "power", "5226000");
        put(p, 1, "status", "Discharging");

        return p;
    }

    private static void put(Map<String, String> p,
            int index, String key, String value) {
        p.put(PREFIX + "pack." + index + "." + key, value);
    }

    private static List<PhysicalBatterySnapshot.Pack> read(
            Map<String, String> p) {
        var snapshot = PhysicalBatterySnapshot.read(
                key -> p.getOrDefault(key, ""));
        if (snapshot == null) {
            throw new AssertionError("Invalid fixture");
        }
        return snapshot.packs;
    }

    public static void main(String[] args) {
        var p = fixture();
        var packs = read(p);
        var b1 = packs.get(0);
        var b2 = packs.get(1);

        near("BAT1 remaining energy",
                PhysicalBatteryMetrics.energyNow(b1), 13.144);

        near("BAT2 remaining energy",
                PhysicalBatteryMetrics.energyNow(b2), 10.807);

        near("Total remaining energy",
                PhysicalBatteryMetrics.totalEnergyNow(packs), 23.951);

        near("Total maximum energy",
                PhysicalBatteryMetrics.totalEnergyFull(packs), 24.578);

        near("Total design energy",
                PhysicalBatteryMetrics.totalEnergyDesign(packs), 72.048);

        near("BAT1 health",
                PhysicalBatteryMetrics.health(b1),
                100.0 * 13.144 / 36.024);

        near("BAT2 health",
                PhysicalBatteryMetrics.health(b2),
                100.0 * 11.434 / 36.024);

        near("Combined battery health",
                PhysicalBatteryMetrics.totalHealth(packs),
                100.0 * 24.578 / 72.048);

        near("Voltage conversion",
                PhysicalBatteryMetrics.voltage(b1), 11.4);

        near("BAT1 power",
                PhysicalBatteryMetrics.power(b1), 5.705);

        near("Total discharge power",
                PhysicalBatteryMetrics.totalPower(packs), -10.931);

        check("Capacity preserved",
                PhysicalBatteryMetrics.capacity(b2) == 95);

        put(p, 0, "status", "Charging");
        packs = read(p);

        near("Mixed charging and discharging",
                PhysicalBatteryMetrics.totalPower(packs), 0.479);

        put(p, 0, "status", "Unknown");
        packs = read(p);

        check("Unknown power direction",
                PhysicalBatteryMetrics.totalPower(packs) == null);

        put(p, 0, "power", "0");
        packs = read(p);

        near("Zero power with unknown status",
                PhysicalBatteryMetrics.signedPower(packs.get(0)), 0);

        p = fixture();
        put(p, 0, "energy_now", "");
        put(p, 0, "charge_now", "1500000");
        put(p, 0, "design_voltage", "12000000");

        near("Charge to energy conversion",
                PhysicalBatteryMetrics.energyNow(read(p).get(0)), 18.0);

        put(p, 0, "power", "");
        put(p, 0, "current", "-500000");

        near("Power from voltage and current",
                PhysicalBatteryMetrics.power(read(p).get(0)), 5.7);

        near("Signed current conversion",
                PhysicalBatteryMetrics.current(read(p).get(0)), -0.5);

        put(p, 0, "energy_full", "");
        put(p, 0, "energy_design", "");
        put(p, 0, "charge_full", "2000000");
        put(p, 0, "charge_design", "4000000");

        near("Charge based health",
                PhysicalBatteryMetrics.health(read(p).get(0)), 50);

        put(p, 0, "design_voltage", "");

        near("Health without nominal voltage",
                PhysicalBatteryMetrics.health(read(p).get(0)), 50);

        check("Missing energy not treated as zero",
                PhysicalBatteryMetrics.totalEnergyNow(read(p)) == null);

        check("Empty list has no total",
                PhysicalBatteryMetrics.totalHealth(List.of()) == null);

        p = fixture();
        put(p, 0, "capacity", "150");

        check("Capacity clamped to 100",
                PhysicalBatteryMetrics.capacity(read(p).get(0)) == 100);

        put(p, 0, "energy_full", "10000000");
        put(p, 0, "energy_design", "20000000");
        put(p, 1, "energy_full", "10000000");
        put(p, 1, "energy_design", "40000000");

        near("Weighted health for unequal batteries",
                PhysicalBatteryMetrics.totalHealth(read(p)),
                100.0 * 20.0 / 60.0);

        System.out.println("===== PASSED: " + passed + "/24 =====");
    }
}
