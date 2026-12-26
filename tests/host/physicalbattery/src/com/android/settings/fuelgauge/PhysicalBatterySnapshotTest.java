package com.android.settings.fuelgauge;

import java.util.HashMap;
import java.util.Map;

public final class PhysicalBatterySnapshotTest {

    private static final String PREFIX = "vendor.pc.battery.";
    private static int passed;

    private static void check(String name, boolean result) {
        if (!result) {
            throw new AssertionError("[FAIL] " + name);
        }
        passed++;
        System.out.println("[PASS] " + name);
    }

    private static Map<String, String> fixture() {
        Map<String, String> p = new HashMap<>();

        p.put(PREFIX + "generation", "2");
        p.put(PREFIX + "count", "2");

        p.put(PREFIX + "pack.0.name", "BAT1");
        p.put(PREFIX + "pack.0.capacity", "100");
        p.put(PREFIX + "pack.0.energy_now", "13144000");
        p.put(PREFIX + "pack.0.power", "0");

        p.put(PREFIX + "pack.1.name", "BAT2");
        p.put(PREFIX + "pack.1.capacity", "95");
        p.put(PREFIX + "pack.1.energy_now", "10807000");
        p.put(PREFIX + "pack.1.current", "-500000");
        p.put(PREFIX + "pack.1.status", "Discharging");

        return p;
    }

    private static PhysicalBatterySnapshot read(
            Map<String, String> p) {
        return PhysicalBatterySnapshot.read(
                key -> p.getOrDefault(key, ""));
    }

    public static void main(String[] args) {

        var p = fixture();
        var snapshot = read(p);

        check("Two batteries",
                snapshot != null && snapshot.packs.size() == 2);

        check("Battery names",
                snapshot.packs.get(0).name.equals("BAT1")
                && snapshot.packs.get(1).name.equals("BAT2"));

        check("Battery capacity",
                snapshot.packs.get(1).capacity == 95L);

        check("Energy reading",
                snapshot.packs.get(0).energyNow == 13144000L);

        check("Zero power preserved",
                snapshot.packs.get(0).power == 0L);

        check("Missing measurement",
                snapshot.packs.get(0).energyDesign == null);

        check("Negative current preserved",
                snapshot.packs.get(1).current == -500000L);

        check("Battery status",
                snapshot.packs.get(1).status.equals("Discharging"));

        check("Missing HAL",
                read(new HashMap<>()) == null);

        p = fixture();
        p.put(PREFIX + "generation", "3");
        check("Odd generation rejected", read(p) == null);

        p = fixture();
        p.put(PREFIX + "count", "33");
        check("Excessive battery count rejected", read(p) == null);

        p = fixture();
        p.put(PREFIX + "count", "-1");
        check("Negative battery count rejected", read(p) == null);

        p = fixture();
        p.put(PREFIX + "count", "invalid");
        check("Invalid battery count rejected", read(p) == null);

        p = fixture();
        p.remove(PREFIX + "pack.1.name");
        check("Missing battery name rejected", read(p) == null);

        p = fixture();
        p.put(PREFIX + "pack.1.name", "BAT1");
        check("Duplicate battery name rejected", read(p) == null);

        p = fixture();
        p.put(PREFIX + "generation", "0");
        check("Zero generation rejected", read(p) == null);

        p = fixture();
        p.put(PREFIX + "generation", "-2");
        check("Negative generation rejected", read(p) == null);

        p = fixture();
        p.put(PREFIX + "pack.0.energy_now", "-10");
        snapshot = read(p);
        check("Negative energy rejected",
                snapshot != null
                && snapshot.packs.get(0).energyNow == null);

        p = fixture();
        p.put(PREFIX + "pack.0.energy_now", "invalid");
        snapshot = read(p);
        check("Invalid energy rejected",
                snapshot != null
                && snapshot.packs.get(0).energyNow == null);

        p = fixture();
        p.put(PREFIX + "count", "0");
        snapshot = read(p);
        check("Empty snapshot supported",
                snapshot != null && snapshot.packs.isEmpty());

        p = fixture();
        p.put(PREFIX + "count", "1");
        snapshot = read(p);
        check("Single battery supported",
                snapshot != null && snapshot.packs.size() == 1);

        final var changing = fixture();
        final long[] generation = {0};

        snapshot = PhysicalBatterySnapshot.read(key -> {
            if (key.equals(PREFIX + "generation")) {
                generation[0] += 2;
                return Long.toString(generation[0]);
            }
            return changing.getOrDefault(key, "");
        });

        check("Changing snapshot rejected", snapshot == null);

        snapshot = read(fixture());
        boolean immutable = false;

        try {
            snapshot.packs.clear();
        } catch (UnsupportedOperationException e) {
            immutable = true;
        }

        check("Snapshot list immutable", immutable);

        final var timed = fixture();
        PhysicalBatterySnapshot.PropertyReader reader =
                key -> timed.getOrDefault(key, "");
        check("Missing timestamp rejected",
                PhysicalBatterySnapshot.readFresh(reader, 100) == null);
        timed.put(PREFIX + "timestamp", "100");
        check("Fresh snapshot accepted",
                PhysicalBatterySnapshot.readFresh(reader, 100) != null);
        check("Age boundary accepted",
                PhysicalBatterySnapshot.readFresh(reader, 280) != null);
        check("Expired snapshot rejected",
                PhysicalBatterySnapshot.readFresh(reader, 281) == null);
        check("Future timestamp rejected",
                PhysicalBatterySnapshot.readFresh(reader, 99) == null);
        timed.put(PREFIX + "timestamp", "invalid");
        check("Invalid timestamp rejected",
                PhysicalBatterySnapshot.readFresh(reader, 100) == null);

        System.out.println("===== PASSED: " + passed + "/29 =====");
    }
}
