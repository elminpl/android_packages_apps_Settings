#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0

"""Run physical battery host tests without an AOSP build."""

import subprocess
import tempfile
from pathlib import Path


def main():
    root = Path(__file__).resolve().parent
    repo = root.parents[2]

    production = repo / "src/com/android/settings/fuelgauge"

    sources = [
        production / "PhysicalBatterySnapshot.java",
        production / "PhysicalBatteryMetrics.java",
    ]

    sources.extend(sorted((root / "src").rglob("*.java")))

    with tempfile.TemporaryDirectory(
            prefix="physical-battery-test-") as directory:

        subprocess.run([
            "javac",
            "-Xlint:all",
            "-Werror",
            "-d", directory,
            *map(str, sources),
        ], check=True)

        for test in (
            "PhysicalBatterySnapshotTest",
            "PhysicalBatteryMetricsTest",
        ):
            subprocess.run([
                "java", "-cp", directory,
                "com.android.settings.fuelgauge." + test,
            ], check=True)


if __name__ == "__main__":
    main()
