/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0
 * (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to
 * in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND.
 */

package com.android.settings.fuelgauge;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;

import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceScreen;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.filters.SmallTest;

import com.android.settingslib.widget.ExpandablePreference;
import com.android.settingslib.widget.UsageProgressBarPreference;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.HashMap;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
@SmallTest
public class PhysicalBatteryPreferenceControllerTest {

    private static final String KEY = "physical_batteries";
    private static final String PREFIX = "vendor.pc.battery.";

    private Context mContext;
    private PreferenceScreen mScreen;
    private PhysicalBatteryPreferenceController mController;
    private PhysicalBatterySnapshot mSnapshot;
    private long mGeneration;

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();
        PreferenceManager manager = new PreferenceManager(mContext);
        mScreen = manager.createPreferenceScreen(mContext);

        mController = new PhysicalBatteryPreferenceController(
                mContext, () -> mSnapshot);
    }

    private void publish(int count) {
        publish(count, 97);
    }

    private void publish(int count, int capacity) {
        Map<String, String> properties = new HashMap<>();

        mGeneration += 2;

        properties.put(PREFIX + "generation",
                Long.toString(mGeneration));
        properties.put(PREFIX + "count",
                Integer.toString(count));

        for (int i = 0; i < count; i++) {
            String base = PREFIX + "pack." + i + ".";

            properties.put(base + "name", "BAT" + (i + 1));
            properties.put(base + "status", "Discharging");

            if (capacity >= 0) {
                properties.put(base + "capacity",
                        Integer.toString(capacity));
            }

            properties.put(base + "energy_now", "10807000");
            properties.put(base + "energy_full", "11434000");
            properties.put(base + "energy_design", "36024000");
            properties.put(base + "voltage", "11400000");
            properties.put(base + "design_voltage", "11400000");
            properties.put(base + "power", "5226000");
        }

        mSnapshot = PhysicalBatterySnapshot.read(
                key -> properties.getOrDefault(key, ""));

        assertThat(mSnapshot).isNotNull();

        mController.refresh(mScreen);
    }

    private ExpandablePreference section() {
        return mScreen.findPreference(KEY);
    }

    private ExpandablePreference battery(int index) {
        return mScreen.findPreference(KEY + "_BAT" + index);
    }

    private UsageProgressBarPreference progress(int index) {
        return mScreen.findPreference(
                KEY + "_BAT" + index + "_progress");
    }

    @Test
    public void missingHal_hasNoSection() {
        mController.refresh(mScreen);
        assertThat(section()).isNull();
    }

    @Test
    public void zeroBatteries_hasNoSection() {
        publish(0);
        assertThat(section()).isNull();
    }

    @Test
    public void singleBattery_hasNoSection() {
        publish(1);
        assertThat(section()).isNull();
    }

    @Test
    public void twoBatteries_hasSection() {
        publish(2);
        assertThat(section()).isNotNull();
        assertThat(section().isVisible()).isTrue();
        assertThat(battery(1)).isNotNull();
        assertThat(battery(2)).isNotNull();
    }

    @Test
    public void section_isCollapsedByDefault() {
        publish(2);
        assertThat(section().isExpanded()).isFalse();
        assertThat(progress(1).isVisible()).isFalse();
        assertThat(progress(2).isVisible()).isFalse();
    }

    @Test
    public void expandedSection_showsProgressBars() {
        publish(2);
        section().setExpanded(true);

        assertThat(progress(1).isVisible()).isTrue();
        assertThat(progress(2).isVisible()).isTrue();
        assertThat(battery(1).isExpanded()).isFalse();
        assertThat(battery(2).isExpanded()).isFalse();
    }

    @Test
    public void batteryDetails_expandIndependently() {
        publish(2);
        section().setExpanded(true);
        battery(1).setExpanded(true);

        assertThat(battery(1).isExpanded()).isTrue();
        assertThat(battery(2).isExpanded()).isFalse();

        assertThat(battery(1).getPreference(0).isVisible())
                .isTrue();
        assertThat(battery(2).getPreference(0).isVisible())
                .isFalse();
    }

    @Test
    public void collapseDetails_keepsProgressVisible() {
        publish(2);
        section().setExpanded(true);
        battery(1).setExpanded(true);
        battery(1).setExpanded(false);

        assertThat(progress(1).isVisible()).isTrue();
        assertThat(battery(1).getPreference(0).isVisible())
                .isFalse();
    }

    @Test
    public void refresh_preservesExpansionState() {
        publish(2);
        section().setExpanded(true);
        battery(1).setExpanded(true);

        ExpandablePreference original = battery(1);

        publish(2, 80);

        assertThat(battery(1)).isSameInstanceAs(original);
        assertThat(section().isExpanded()).isTrue();
        assertThat(battery(1).isExpanded()).isTrue();
        assertThat(battery(2).isExpanded()).isFalse();
    }

    @Test
    public void thirdBattery_isAddedDynamically() {
        publish(2);
        publish(3);

        assertThat(battery(3)).isNotNull();
        assertThat(progress(3)).isNotNull();
    }

    @Test
    public void removedBattery_isRemovedFromHierarchy() {
        publish(3);
        publish(2);

        assertThat(battery(3)).isNull();
        assertThat(progress(3)).isNull();
    }

    @Test
    public void singleRemainingBattery_hidesSection() {
        publish(2);
        publish(1);

        assertThat(section().isVisible()).isFalse();

        publish(2);

        assertThat(section().isVisible()).isTrue();
    }

    @Test
    public void transientFailure_preservesSection() {
        publish(2);

        mSnapshot = null;
        mController.refresh(mScreen);
        mController.refresh(mScreen);

        assertThat(section().isVisible()).isTrue();
    }

    @Test
    public void repeatedFailures_hideSectionAndRecover() {
        publish(2);

        mSnapshot = null;

        for (int i = 0; i < 3; i++) {
            mController.refresh(mScreen);
        }

        assertThat(section().isVisible()).isFalse();

        publish(2);

        assertThat(section().isVisible()).isTrue();
    }

    @Test
    public void missingCapacity_doesNotHideProgressRow() {
        publish(2, -1);
        section().setExpanded(true);

        assertThat(progress(1).isVisible()).isTrue();
        assertThat(progress(2).isVisible()).isTrue();
    }

    @Test
    public void reopenSection_preservesBatteryExpansion() {
        publish(2);
        section().setExpanded(true);
        battery(1).setExpanded(true);

        section().setExpanded(false);

        assertThat(progress(1).isVisible()).isFalse();
        assertThat(battery(1).isVisible()).isFalse();

        section().setExpanded(true);

        assertThat(progress(1).isVisible()).isTrue();
        assertThat(battery(1).isExpanded()).isTrue();
        assertThat(battery(2).isExpanded()).isFalse();
    }

    @Test
    public void topologyChange_preservesExistingExpansion() {
        publish(2);
        section().setExpanded(true);
        battery(1).setExpanded(true);

        ExpandablePreference original = battery(1);

        publish(3);

        assertThat(battery(1)).isSameInstanceAs(original);
        assertThat(battery(1).isExpanded()).isTrue();
        assertThat(battery(3).isExpanded()).isFalse();
    }

    @Test
    public void detach_removesSection() {
        publish(2);
        mController.detach();

        assertThat(section()).isNull();
    }
}
