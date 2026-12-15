# Pinnr

One-touch location pins for Android Auto. Make categories on your phone, then tap a category tile in the car to drop a pin at your current location. Export any category (or everything) as **CSV** or **GPX**.

## Install

1. Open **Releases** on this repo and download the latest `pinnr-N.apk` on your phone.
2. Open it and allow installing from your browser/files app when Android asks.
3. Open Pinnr once and **allow precise location**.

## Show it in Android Auto (sideloaded builds)

Android Auto hides apps that didn't come from the Play Store until you enable developer settings:

1. On your phone open **Settings → Apps → Android Auto → Additional settings in the app** (or open Android Auto from the launcher).
2. Scroll to the bottom and tap **Version** about 10 times until developer mode is enabled.
3. Open the **⋮ menu → Developer settings** and turn on **Unknown sources**.
4. Back in Android Auto settings, open **Customise launcher** and make sure **Pinnr** is ticked.
5. Connect to the car. Pinnr appears in the app launcher.

To test without a car, use the [Desktop Head Unit](https://developer.android.com/training/cars/testing/dhu).

## Using it

- **Phone:** create categories with **New category**, pick a colour, and use the car icon to choose which ones show in the car. Open a category to see pins, add notes, open a pin in your maps app, or drop a pin manually.
- **Sorted by distance:** when you open a category, Pinnr takes your location once and lists pins nearest-first with how far away each is. It doesn't re-sort as you move; reopen the list to refresh. Without location access it falls back to newest-first.
- **Navigate here:** tap the arrow on a pin (or **Navigate here** in its edit screen). Pinnr finds the street address from the pin's GPS, then lets you start turn-by-turn in **Google Maps** or **Waze**. Pick **Exact pin (GPS)** instead if the address lands you at the wrong spot (rural roads, roadside pins).
- **Tile grid:** every tag is a square tile of the same size, on Tag Now and Tag Management. The number per row follows the screen (about 3 on a phone, more on a tablet or sideways). Tag Management uses Tag Now's order, as grey tiles with the tag's coloured pin.
- **View a tag on the map:** hold a tile in Tag Now, or tap ⋮ on a tile in Tag Management, then **View pins on map**. The map opens with just that tag switched on. Pinch to zoom, drag to move, tap a pin for its name, address and note.
- **Car:** tap a tile to pin. A toast confirms it, and **Undo** appears in the top corner for the last pin.
- Each pin records location, time, GPS accuracy and a street address (looked up in the background).

## Getting pins into Google Maps

Google Maps can't import into its own saved lists, but **Google My Maps** can, and My Maps show up in the Google Maps app under **Saved → Maps**.

1. Export a category as **CSV** (category screen → ⋮ → Export as CSV) and save it to Drive or email it to yourself.
2. Go to [mymaps.google.com](https://mymaps.google.com) → **Create a new map** → **Import**.
3. Choose the CSV, pick **Latitude** and **Longitude** as the position columns and **Name** as the title.

GPX exports work with OsmAnd, Organic Maps, Garmin and most GPS apps.

## Building

Every push to `main` builds a debug APK with GitHub Actions and publishes it as a release. Locally: open in Android Studio and run, or `gradle assembleDebug`.

## Publishing later

The car side uses the Car App Library POI category and only templates, and release builds restrict which hosts may connect. Before publishing you'll need a release signing key and Play Console's Android Auto review.

## What's new in 0.9

- **Map stays in its frame:** dragging or zooming no longer draws the map over the close button and **Tags** drop-down.

## What's new in 0.8

- **Map view** with tag toggles: hold a tag on **Tag Now** and pick **View pins on map**.
- **Tag Now hold menu:** View pins on map, Edit tag, Android Auto. Deleting a whole tag is only in **Tag Management**.
- **Tiles:** square tiles in an adaptive grid on Tag Now and Tag Management, about 30% bigger. Reorder tags on Tag Now; the car grid follows that order, with a More tile.
- **Navigate here:** looks up the address, then opens Google Maps or Waze, or sends it to the car via Android Auto.
- **Google Play build** (`pinnr-N-play.aab`) on each release, targeting Android 16.
- **You are 😸** on the map.
- **Version numbers** now go up 0.1 per release (0.8, 0.9, 1.0 ...). Failed builds no longer bump them.

## What's new in 0.7

- **Pin-behind (Android Auto):** tap the `Now` button in the top bar to cycle `-10s`, `-20s`, `-30s`, then tap a tag. The pin goes where you were that many seconds ago. Resets to `Now` after each pin.
- **Swipe a pin left** in a tag's list for **Edit**, **Recycle** and **Delete**. Recycle has no check and can be undone from the recycle bin (bin icon, top right) for 14 days; after that it's deleted for good. Delete asks first, unless you ticked **Don't ask again** (turn it back on from the bin's menu).
- **Move pins between tags:** open a pin on the phone, tap `Tag:` and pick another tag, then Save.
- **KML export:** `Download KML` / `Share KML` in the export menus. Import into Google My Maps or Google Earth; each tag becomes its own folder with its colour.

## Updating from inside the app

Tap the update icon (top right of **Tag Now**). A dot on it means a newer build exists. Tap **Update**: Pinnr backs up to `Downloads/Pinnr`, downloads the new APK, and Android installs it over the current app. Tags and pins are kept.

This needs every build signed with the same key. The key lives in two repository secrets, `PINNR_KEYSTORE_B64` and `PINNR_KEY_PASSWORD`. Without them the build still works, but cannot install over the existing app.
