# CoastRunway (`coast-runway`)

![CoastRunway Banner](https://img.shields.io/badge/CoastRunway-FIRE_%26_SWR_Lab-1B6B4A?style=for-the-badge&logo=android)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Google Play](https://img.shields.io/badge/Google_Play-Ready-success?style=flat&logo=google-play)](https://play.google.com)

**CoastRunway** is an offline-first Android application designed for early retirement enthusiasts pursuing **Coast-FIRE**, **Barista-FIRE**, and **Sequence-of-Returns Risk Modeling**.

---

## Features Table

| Feature | Description | Tier |
| :--- | :--- | :--- |
| **Coast-FIRE Planning** | Compute target nest eggs, freedom dates, and required monthly contributions offline. | **Free** |
| **Sequence-of-Returns Stress Test** | Pinch-and-scrub fan chart with draggable Bear-Market Crash Year marker. | **Free** |
| **Guyton-Klinger Guardrails** | Dynamic withdrawal rules for variable retirement spending. | **Free** |
| **Glance Widget** | Home-screen widget for instant progress tracking and safe monthly draw. | **Free** |
| **CSV & Text Export** | Freely export year-by-year runway schedules. | **Free** |
| **Gemini 2.5 Flash AI Parser** | Automatically extract asset allocations and expense ratios from brokerage PDFs. | **Pro** |
| **Multi-Scenario Comparison** | Compare Coast vs Barista vs Full FIRE side-by-side. | **Pro** |
| **Encrypted Cloud Sync** | Optional multi-device backup via Google Sign-In & Cloud Firestore. | **Pro** |

---

## Privacy Guarantee
CoastRunway operates on an **offline-first local database** model. We collect zero telemetry, zero advertising IDs, and require zero sensitive permissions.

---

## Build Instructions

```bash
# Assemble Debug APK (Foss flavor)
./gradlew assembleFossDebug

# Run Unit & Robolectric Tests
./gradlew testDebugUnitTest
```

## License
Licensed under the **Apache License 2.0** — see [LICENSE](LICENSE) for details.
