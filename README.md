# Kaljakello (Beer Clock)

This repo contains the implementation of a multiplatform (Android + iOS)
mobile app for tracking blood alcohol concentration based on recorded
alcohol consumption. It can be used to give you an estimate for how long
it takes for your body to clear out the remaining alcohol. Please note
that the app can only calculate an estimation based on the generally
available alcohol calculation formulas. For more accurate results you
must use a proper blood alcohol measuring tool.

This project is based on the Jetpack Compose Multiplatform project, and
it has been created from their
[project template](https://github.com/JetBrains/compose-multiplatform-template).

<p align="center" width="100%">
<img src="beertime.jpeg" alt="Beer time" width="500" /><br />
<i>Illustration courtesy of DALL-E 3 via Bing<br />
Prompt: dark and moody image of a beer glass as a clock with the time slowly ticking away</i>
</p>

Read the [project diary](./diary/README.md) for some description in
how the project was setup.

## App screenshots

<p align="center" width="100%">
<img src="screenshot-main.png" alt="App main screen" width="240" style="padding-right: 8px;"/>
<img src="screenshot-history.png" alt="Drink history" width="240" style="padding-right: 8px;" />
<img src="screenshot-statistics.png" alt="Statistics" width="240" /><br />
</p>

## Supported platforms and minimum required OS level

- Android 9.0 Pie (API level 28)
- iOS 18 (Xcode deployment target 18.2; the SQLDelight dialect is pinned
  to SQLite 3.38+ to match this floor)

## Libraries

BeerClock is based on the latest Compose Multiplatform release (as of development).
When updating versions, see the version compatibility
[notes](https://www.jetbrains.com/help/kotlin-multiplatform-dev/compose-compatibility-and-versioning.html#limitations-of-compose-multiplatform-releases).

BeerClock uses [SQLite](https://www.sqlite.org/index.html) as the database
to store the drink data. For Android, the SQLite backend is replaced with
[requery](https://github.com/requery/requery) to get a newer version.

The SQLite version installed:

- Android: 3.49.0 (from requery)
- iOS: supplied by platform (iOS 18 ships SQLite 3.43+)
- Minimum SQLite version: `3.38` — the SQLDelight dialect is pinned to
  `sqlite-3-38` in `gradle/libs.versions.toml`

## Troubleshooting

See the [troubleshooting](./diary/Troubleshooting.md) documentation for
common errors and some workarounds when developing with Compose
Multiplatform.

## Development

To verify that SQL migration files create the same schema as the .sq files, you can run:

```bash
./gradlew verifySqlDelightMigration
```

To run all tests, you can run:

```bash
./gradlew check
```

To run instrumented tests on a running Android emulator, fire up the emulator and run:

```bash
./gradlew :androidApp:connectedAndroidTest
```
