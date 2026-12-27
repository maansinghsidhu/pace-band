# PaceBand (`com.northfield.paceband`)

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Platform: Android 8.0+](https://img.shields.io/badge/Platform-Android%208.0%23-green.svg)]()
[![Build: Gradle](https://img.shields.io/badge/Build-Gradle%208.5%20%2F%20AGP%208.5-orange.svg)]()

**PaceBand** is an ultra-craft, offline-first endurance training and race pacing companion for runners, marathoners, and ultra-endurance athletes. Built around Jack Daniels' scientifically proven VDOT velocity equations and grade-adjusted trail pacing (GAP), PaceBand provides professional-grade race preparation with zero ads and zero mandatory login walls.

---

## 🌟 Key Features

- **VDOT Training Pace Zones**: Calculate your exact Easy, Marathon, Threshold, Interval, and Repetition training paces from any recent race distance or time trial.
- **Interactive Negative-Split Ribbon Canvas**: Sculpt your race strategy by dragging start, midpoint, and finish elevation handles with live haptic feedback and instant checkpoint recalculation.
- **Race Fuel & Gel Timeline**: Plan exact hourly carbohydrate (`g/hr`), fluid (`mL/hr`), and sodium (`mg/hr`) intake intervals synced to aid-station markers.
- **Printable 1:1 Wrist Pace-Band PDF**: Generate waterproof, cut-and-fold tyvek wrist bands complete with aid-station split check-times and gel alarms.
- **Gemini 2.5 Flash AI Course Scanner**: Import course elevation PDFs or gel wrapper nutrition labels for instant AI-structured pacing and fueling recommendations.
- **Encrypted Cloud Sync & Backup**: Securely backup and sync your race plans across devices with optional Google Sign-In and Cloud Firestore.
- **Glance Widget & Shortcuts**: Track race countdowns and today's prescribed training zones directly from your home screen.

---

## ⚙️ VDOT & Grade-Adjusted Domain Engine

PaceBand implements rigorous physiological math locally on device:
- **Jack Daniels VDOT Regression**:
  $$\text{VO2} = -4.60 + 0.182258 \cdot v + 0.000104 \cdot v^2$$
  $$\% \text{VO2max} = 0.8 + 0.1894393 \cdot e^{-0.012778 \cdot t} + 0.2989558 \cdot e^{-0.1932605 \cdot t}$$
- **Grade-Adjusted Pace (GAP)**: Computes mechanical slope energy cost polynomials for trail and ultra events.
- **Customizable Negative-Split Curve**: Smooth Cubic Bezier interpolation across start, mid, and finish splits.

---

## 🔒 Privacy Policy

PaceBand operates 100% offline-first. All personal race plans, VDOT benchmarks, and fueling schedules are stored locally in Room. Cloud sync via Google Sign-In and Firebase Identity Platform is strictly optional.

Read the full [Privacy Policy](https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#pace-band).

---

## 🛠️ Build & Test Instructions

Requirements:
- JDK 17
- Android SDK 35 (`ANDROID_HOME`)

### Build Debug APKs
```bash
# Build FOSS debug flavor (Zero analytics, zero play services)
./gradlew assembleFossDebug

# Build Play Store debug flavor
./gradlew assemblePlayDebug
```

### Build Release AAB / APK
```bash
./gradlew bundleRelease
```

---

## 📄 License

Copyright © Northfield Software LTD. Licensed under the **Apache License 2.0**. See [LICENSE](LICENSE) for details.
