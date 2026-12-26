/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.fuelgauge;

import android.os.SystemProperties;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class PhysicalBatterySnapshot {

    private static final String PREFIX = "vendor.pc.battery.";
    private static final int MAX_PACKS = 32;
    private static final int MAX_ATTEMPTS = 3;
    private static final long MAX_AGE_SECONDS = 180;

    interface PropertyReader {
        String get(String key);
    }

    static final class Pack {
        final String name;
        final String status;

        final Long capacity;
        final Long energyNow;
        final Long energyFull;
        final Long energyDesign;

        final Long chargeNow;
        final Long chargeFull;
        final Long chargeDesign;

        final Long voltage;
        final Long designVoltage;
        final Long power;
        final Long current;

        Pack(PropertyReader reader, int index) {
            String base = PREFIX + "pack." + index + ".";

            name = reader.get(base + "name");
            status = reader.get(base + "status");

            capacity = nonNegative(reader.get(base + "capacity"));
            energyNow = nonNegative(reader.get(base + "energy_now"));
            energyFull = positive(reader.get(base + "energy_full"));
            energyDesign = positive(reader.get(base + "energy_design"));

            chargeNow = nonNegative(reader.get(base + "charge_now"));
            chargeFull = positive(reader.get(base + "charge_full"));
            chargeDesign = positive(reader.get(base + "charge_design"));

            voltage = positive(reader.get(base + "voltage"));
            designVoltage = positive(reader.get(base + "design_voltage"));
            power = nonNegative(reader.get(base + "power"));
            current = parseLong(reader.get(base + "current"));
        }
    }

    final long generation;
    final Long timestamp;
    final List<Pack> packs;

    private PhysicalBatterySnapshot(long generation, Long timestamp, List<Pack> packs) {
        this.generation = generation;
        this.timestamp = timestamp;
        this.packs = Collections.unmodifiableList(
                new ArrayList<>(packs));
    }

    static PhysicalBatterySnapshot read() {
        return readFresh(key -> SystemProperties.get(key, ""),
                SystemClock.elapsedRealtime() / 1000L);
    }

    static PhysicalBatterySnapshot readFresh(PropertyReader reader, long nowSeconds) {
        PhysicalBatterySnapshot snapshot = read(reader);
        if (snapshot == null || snapshot.timestamp == null
                || snapshot.timestamp > nowSeconds
                || nowSeconds - snapshot.timestamp > MAX_AGE_SECONDS) {
            return null;
        }
        return snapshot;
    }

    static PhysicalBatterySnapshot read(PropertyReader reader) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            Long before = positive(reader.get(PREFIX + "generation"));

            if (before == null || (before & 1L) != 0) {
                continue;
            }

            Long count = nonNegative(reader.get(PREFIX + "count"));

            if (count == null || count > MAX_PACKS) {
                continue;
            }

            List<Pack> packs = new ArrayList<>();
            Set<String> names = new HashSet<>();
            boolean valid = true;

            for (int i = 0; i < count.intValue(); i++) {
                Pack pack = new Pack(reader, i);

                if (pack.name == null || pack.name.isEmpty()
                        || !names.add(pack.name)) {
                    valid = false;
                    break;
                }

                packs.add(pack);
            }

            Long timestamp = nonNegative(reader.get(PREFIX + "timestamp"));
            Long after = positive(reader.get(PREFIX + "generation"));

            if (valid && before.equals(after)) {
                return new PhysicalBatterySnapshot(before, timestamp, packs);
            }
        }

        return null;
    }

    private static Long parseLong(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }

        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Long nonNegative(String value) {
        Long number = parseLong(value);
        return number != null && number >= 0 ? number : null;
    }

    private static Long positive(String value) {
        Long number = parseLong(value);
        return number != null && number > 0 ? number : null;
    }
}
