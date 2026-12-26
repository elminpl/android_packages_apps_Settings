/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.fuelgauge;

import android.content.Context;

import com.android.settings.R;

import java.text.NumberFormat;
import java.util.Locale;

final class PhysicalBatteryFormatter {

    private final Context mContext;
    private final NumberFormat mNumber;
    private final NumberFormat mPercent;

    PhysicalBatteryFormatter(Context context) {
        mContext = context;

        Locale locale = context.getResources()
                .getConfiguration().getLocales().get(0);

        mNumber = NumberFormat.getNumberInstance(locale);
        mNumber.setMinimumFractionDigits(0);
        mNumber.setMaximumFractionDigits(2);

        mPercent = NumberFormat.getPercentInstance(locale);
        mPercent.setMaximumFractionDigits(0);
    }

    String unavailable() {
        return mContext.getString(
                R.string.physical_battery_unavailable);
    }

    private String format(Double value, int resource) {
        if (value == null || !Double.isFinite(value)) {
            return unavailable();
        }

        return mContext.getString(
                resource, mNumber.format(value));
    }

    String energy(Double value, boolean estimated) {
        return format(value, estimated
                ? R.string.physical_battery_format_estimated_wh
                : R.string.physical_battery_format_wh);
    }

    String power(Double value) {
        return format(value == null ? null : Math.abs(value),
                R.string.physical_battery_format_w);
    }

    String voltage(Double value) {
        return format(value,
                R.string.physical_battery_format_v);
    }

    String current(Double value) {
        return format(value,
                R.string.physical_battery_format_a);
    }

    String percent(Double value) {
        if (value == null || !Double.isFinite(value)) {
            return unavailable();
        }

        return mPercent.format(value / 100.0);
    }

    String status(String value) {
        int resource;

        switch (value == null ? "" : value) {
            case "Charging":
                resource = R.string.physical_battery_status_charging;
                break;

            case "Discharging":
                resource = R.string.physical_battery_status_discharging;
                break;

            case "Full":
                resource = R.string.physical_battery_status_full;
                break;

            case "Not charging":
                resource = R.string.physical_battery_status_not_charging;
                break;

            default:
                resource = R.string.physical_battery_status_unknown;
                break;
        }

        return mContext.getString(resource);
    }

    String packSummary(PhysicalBatterySnapshot.Pack pack) {
        Double watts = PhysicalBatteryMetrics.power(pack);

        if (watts == null) {
            return status(pack.status);
        }

        return mContext.getString(
                R.string.physical_battery_summary_status_power,
                status(pack.status), power(watts));
    }

    String sectionSummary(PhysicalBatterySnapshot snapshot) {
        Double health =
                PhysicalBatteryMetrics.totalHealth(snapshot.packs);

        if (health == null) {
            return mContext.getString(
                    R.string.physical_batteries_summary,
                    snapshot.packs.size());
        }

        return mContext.getString(
                R.string.physical_batteries_summary_health,
                snapshot.packs.size(), percent(health));
    }

    int totalPowerTitle(Double watts) {
        if (watts != null && watts > 0) {
            return R.string.physical_battery_total_charging_power;
        }

        if (watts != null && watts < 0) {
            return R.string.physical_battery_total_discharging_power;
        }

        return R.string.physical_battery_total_power;
    }
}
