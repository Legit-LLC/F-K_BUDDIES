# F-K_BUDDIES

## Build the APK
Add a file named `.github/workflows/apk.yml` with:

```yaml
name: Build APK
on: [push, workflow_dispatch]
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: 17 }
      - uses: gradle/actions/setup-gradle@v4
        with: { gradle-version: '8.10.2' }
      - run: gradle assembleDebug
      - uses: actions/upload-artifact@v4
        with: { name: fkbuddies-debug-apk, path: app/build/outputs/apk/debug/app-debug.apk }
```

Then: Actions tab > latest run > download `fkbuddies-debug-apk`, unzip, install.

## v0.1
Lab (3-word drops, pass-the-phone), DNA engine, 72h incubator with daily vitals, numbered cards with offline creature art. Debug builds have a +24h button.

## Not built yet
- Pairing: Nearby Connections, QR / drop codes
- AI portraits and hatch backend
- Shop, sound, haptics, notifications
- Rarity frames, filters, sharing, backup
- 500 distinct ooze patterns (currently color only), full doodle set
