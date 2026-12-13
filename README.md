# Plant Tracker 🌱

A small Android app for counting how many *different* plants you eat each week (Sunday–Saturday).

## Install on your phone
1. Copy `PlantTracker.apk` to your Android phone (email it to yourself, or use Google Drive or a USB cable).
2. Tap the file. Android will ask you to allow installing from that app ("Install unknown apps"). Say yes.
3. Tap **Install**. You may see a Play Protect notice because the app isn't from the Play Store. Choose **Install anyway**.

## How to use it
- **Progress bar (top):** different plants this week compared with your goal. Tap the number to change your goal (default 30).
- **‹ ›:** look back at earlier weeks. Tap the week title to jump back to this week.
- **S M T W T F S:** choose a day. The small number under each day shows how many plants you ticked that day.
- **Search:** filters by plant name or category (try "nuts" or "berry").
- **Tap a plant** to tick it for the selected day. It saves straight away.
- **+ button,** or "Add … as a new plant" while searching: saves your own plant and ticks it.
- **Press and hold** a custom plant to remove it.
- The list is sorted by **recently used** first, then A–Z. It re-sorts when you search, change week, or reopen the app, so rows don't jump while you tap.

### Trends tab 📈
Tap **Trends** at the bottom to see your progress over time:
- **Tiles:** this week so far, your weekly average (finished weeks only), your best week, and how many weeks you reached your goal.
- **Bar chart:** one bar per week, with a dashed line at your goal. Tap or slide across the bars to see any week's total.
- **Range:** switch between the last 12 weeks, 6 months or 1 year.
- **Week by week:** every week's total listed underneath, with a ✓ for weeks that reached your goal.

## Rebuilding
- **Android Studio:** open this folder and press Run. It uses `settings.gradle`, `build.gradle` and `app/build.gradle`.
- **Linux command line (no Android Studio):** run `./build.sh` (needs `android-sdk-build-tools`, `android-sdk-platform-23` and `dalvik-exchange` from apt).
  The signing key lives in `keystore/`, which is deliberately **not** in this repository (see `.gitignore`).
  Keep your own copy somewhere safe: future versions must be signed with the same key to install over
  the old one without losing your data. If the folder is missing, `build.sh` makes a new key,
  and that build would need a fresh install.
