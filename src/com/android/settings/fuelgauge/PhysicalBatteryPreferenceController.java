/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.fuelgauge;

import android.content.Context;

import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settingslib.widget.Expandable;
import com.android.settingslib.widget.ExpandablePreference;
import com.android.settingslib.widget.UsageProgressBarPreference;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class PhysicalBatteryPreferenceController {

    private static final String KEY = "physical_batteries";
    private static final int MAX_FAILED_READS = 3;

    private final Context mContext;
    private final Supplier<PhysicalBatterySnapshot> mSnapshotReader;
    private final PhysicalBatteryFormatter mFormatter;
    private final Map<String, PackPreferences> mPacks =
            new LinkedHashMap<>();
    private final List<Preference> mTotals = new ArrayList<>();

    private ExpandablePreference mSection;
    private PreferenceScreen mScreen;

    private int mFailedReads;
    private long mLastGeneration = -1L;

    private static final class PackPreferences {
        ExpandablePreference group;
        UsageProgressBarPreference progress;
        final List<Preference> details = new ArrayList<>();
    }

    public PhysicalBatteryPreferenceController(Context context) {
        this(context, PhysicalBatterySnapshot::read);
    }

    PhysicalBatteryPreferenceController(
            Context context,
            Supplier<PhysicalBatterySnapshot> snapshotReader) {
        mContext = context;
        mFormatter = new PhysicalBatteryFormatter(context);
        mSnapshotReader = snapshotReader;
    }

    public void refresh(PreferenceScreen screen) {
        if (screen == null) {
            return;
        }

        if (mScreen != screen) {
            detach();
            mScreen = screen;
        }

        PhysicalBatterySnapshot snapshot =
                mSnapshotReader.get();

        if (snapshot == null) {
            if (mFailedReads < MAX_FAILED_READS) {
                mFailedReads++;
            }

            if (mFailedReads >= MAX_FAILED_READS) {
                if (mSection != null) {
                    mSection.setVisible(false);
                }
                mLastGeneration = -1L;
            }
            return;
        }

        mFailedReads = 0;

        if (snapshot.packs.size() < 2) {
            if (mSection != null) {
                mSection.setVisible(false);
            }
            mLastGeneration = -1L;
            return;
        }

        if (snapshot.generation == mLastGeneration
                && mSection != null && mSection.isVisible()) {
            return;
        }

        if (mSection == null) {
            createSection();
        }

        mSection.setVisible(true);
        mSection.setSummary(
                mFormatter.sectionSummary(snapshot));

        List<String> names = new ArrayList<>();

        for (PhysicalBatterySnapshot.Pack pack : snapshot.packs) {
            names.add(pack.name);
        }

        if (!new ArrayList<>(mPacks.keySet()).equals(names)) {
            rebuildPacks(snapshot);
        }

        for (PhysicalBatterySnapshot.Pack pack : snapshot.packs) {
            updatePack(mPacks.get(pack.name), pack);
        }

        updateTotals(snapshot);
        mLastGeneration = snapshot.generation;
    }

    private void createSection() {
        mSection = new ExpandablePreference(mContext);
        mSection.setKey(KEY);
        mSection.setTitle(R.string.physical_batteries_title);
        mSection.setPersistent(false);

        Preference header = mScreen.findPreference("battery_header");

        if (header != null && header.getOrder() < Integer.MAX_VALUE) {
            mSection.setOrder(header.getOrder() + 1);
        }

        mScreen.addPreference(mSection);
        ((Expandable) mSection).setExpanded(false);
    }

    private void rebuildPacks(PhysicalBatterySnapshot snapshot) {
        Map<String, PackPreferences> previous =
                new LinkedHashMap<>(mPacks);

        mSection.removeAll();
        mPacks.clear();
        mTotals.clear();

        int order = 0;

        for (PhysicalBatterySnapshot.Pack pack : snapshot.packs) {
            PackPreferences prefs = previous.get(pack.name);

            if (prefs == null) {
                prefs = createPack(pack.name);
            }

            prefs.progress.setOrder(order++);
            mSection.addPreference(prefs.progress);
            prefs.group.setOrder(order++);
            mSection.addPreference(prefs.group);
            mPacks.put(pack.name, prefs);
        }

        int[] titles = {
                R.string.physical_battery_total_energy_now,
                R.string.physical_battery_total_energy_full,
                R.string.physical_battery_total_energy_design,
                R.string.physical_battery_total_health,
                R.string.physical_battery_total_power
        };

        for (int title : titles) {
            Preference pref = createDetail(title);
            pref.setKey(KEY + "_total_" + mTotals.size());
            pref.setOrder(order++);
            mSection.addPreference(pref);
            mTotals.add(pref);
        }
    }

    private PackPreferences createPack(String name) {
        PackPreferences prefs = new PackPreferences();

        prefs.group = new ExpandablePreference(mContext);
        prefs.group.setKey(KEY + "_" + name);
        prefs.group.setTitle(name);
        prefs.group.setPersistent(false);

        prefs.progress = new UsageProgressBarPreference(mContext);
        prefs.progress.setSelectable(false);
        prefs.progress.setPersistent(false);
        prefs.progress.setKey(KEY + "_" + name + "_progress");

        int[] titles = {
                R.string.physical_battery_energy_now,
                R.string.physical_battery_energy_full,
                R.string.physical_battery_energy_design,
                R.string.physical_battery_voltage,
                R.string.physical_battery_current,
                R.string.physical_battery_power,
                R.string.physical_battery_health
        };

        int order = 1;

        for (int title : titles) {
            Preference pref = createDetail(title);
            pref.setKey(KEY + "_" + name + "_detail_" + order);
            pref.setOrder(order++);
            prefs.group.addPreference(pref);
            prefs.details.add(pref);
        }

        ((Expandable) prefs.group).setExpanded(false);

        return prefs;
    }

    private Preference createDetail(int title) {
        Preference pref = new Preference(mContext);
        pref.setTitle(title);
        pref.setSelectable(false);
        pref.setPersistent(false);
        return pref;
    }

    private void updatePack(
            PackPreferences prefs,
            PhysicalBatterySnapshot.Pack pack) {

        Integer level = PhysicalBatteryMetrics.capacity(pack);

        String percent = mFormatter.percent(
                level == null ? null : level.doubleValue());

        prefs.group.setSummary(
                percent + " · " + mFormatter.packSummary(pack));

        prefs.progress.setUsageSummary(percent);
        prefs.progress.setTotalSummary(pack.name);
        prefs.progress.setBottomSummary(
                mFormatter.packSummary(pack));

        if (level != null) {
            prefs.progress.setPercent(level, 100L);
        } else {
            prefs.progress.setPercent(-1L, 100L);
        }

        String[] values = {
                mFormatter.energy(
                        PhysicalBatteryMetrics.energyNow(pack),
                        pack.energyNow == null),

                mFormatter.energy(
                        PhysicalBatteryMetrics.energyFull(pack),
                        pack.energyFull == null),

                mFormatter.energy(
                        PhysicalBatteryMetrics.energyDesign(pack),
                        pack.energyDesign == null),

                mFormatter.voltage(
                        PhysicalBatteryMetrics.voltage(pack)),

                mFormatter.current(
                        PhysicalBatteryMetrics.current(pack)),

                mFormatter.power(
                        PhysicalBatteryMetrics.power(pack)),

                mFormatter.percent(
                        PhysicalBatteryMetrics.health(pack))
        };

        for (int i = 0; i < values.length; i++) {
            prefs.details.get(i).setSummary(values[i]);
        }
    }

    private void updateTotals(PhysicalBatterySnapshot snapshot) {
        var packs = snapshot.packs;

        boolean estimatedNow = false;
        boolean estimatedFull = false;
        boolean estimatedDesign = false;

        for (PhysicalBatterySnapshot.Pack pack : packs) {
            estimatedNow |= pack.energyNow == null;
            estimatedFull |= pack.energyFull == null;
            estimatedDesign |= pack.energyDesign == null;
        }

        Double watts = PhysicalBatteryMetrics.totalPower(packs);

        mTotals.get(0).setSummary(mFormatter.energy(
                PhysicalBatteryMetrics.totalEnergyNow(packs),
                estimatedNow));

        mTotals.get(1).setSummary(mFormatter.energy(
                PhysicalBatteryMetrics.totalEnergyFull(packs),
                estimatedFull));

        mTotals.get(2).setSummary(mFormatter.energy(
                PhysicalBatteryMetrics.totalEnergyDesign(packs),
                estimatedDesign));

        mTotals.get(3).setSummary(mFormatter.percent(
                PhysicalBatteryMetrics.totalHealth(packs)));

        mTotals.get(4).setTitle(
                mFormatter.totalPowerTitle(watts));

        mTotals.get(4).setSummary(mFormatter.power(watts));
    }

    public void detach() {
        if (mScreen != null && mSection != null) {
            mScreen.removePreference(mSection);
        }

        mSection = null;
        mScreen = null;
        mFailedReads = 0;
        mLastGeneration = -1L;
        mPacks.clear();
        mTotals.clear();
    }
}
