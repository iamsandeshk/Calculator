# Calculator

An offline Android calculator written in Kotlin and Jetpack Compose. It has no ads and no internet permission.

- Basic and scientific keypads. Swipe between them; the colours follow your finger from light to dark.
- An editable tape: change any earlier line and every line that uses it updates.
- 26 calculators for study, money, everyday and maths, behind the grid button at the top.
- Sums in words, such as `18% GST on 1200`, `split 2400 by 5` and `5 km in miles`.
- Searchable history with labels, undo and redo, copy and share, and a home screen widget.

Runs on Android 8.0 and newer.

## Build and install

You need JDK 17 or newer and the Android SDK. Android Studio includes both.

```sh
./gradlew assembleDebug                                        # build
adb install -r app/build/outputs/apk/debug/app-debug.apk       # install over USB
```

To install without a computer, copy `app-debug.apk` to the phone, open it, and allow installs from that app when Android asks.

### Signed release

1. Create a key once, and keep it safe. Updates must be signed with the same key.
   ```sh
   keytool -genkeypair -v -keystore release.jks -alias calculator -keyalg RSA -keysize 4096 -validity 10000
   ```
2. Create `keystore.properties` in the project folder. Git ignores this file and `*.jks`.
   ```properties
   storeFile=release.jks
   storePassword=…
   keyAlias=calculator
   keyPassword=…
   ```
3. Run `./gradlew assembleRelease` for an APK, or `./gradlew bundleRelease` for the Play Store.

## Test

```sh
./gradlew testDebugUnitTest      # engine, tape, tools and screen tests
./gradlew recordRoborazziDebug   # the same tests, and saves pictures of the screens to app/build/pictures
./gradlew lintDebug
```

## How it calculates

| Input | Result | Rule |
|---|---|---|
| `0.1+0.2` | 0.3 | Decimal arithmetic with 34 digits, shown to 14 |
| `200+10%`, `200−10%` | 220, 180 | After + or −, a percentage is taken from what comes before it |
| `200×10%`, `10%` | 20, 0.1 | Anywhere else, % divides by 100 |
| `-2^2`, `2^3^2` | −4, 512 | Powers come before the minus sign and group from the right |
| `6÷2(1+2)` | 9 | A missing × has the same rank as a written one |
| `√(16` | 4 | Closing brackets missing at the end are added |
| `L2×3` | | Uses the result of tape line 2. `ans` is the line above |

Trigonometry follows the DEG/RAD switch. `g` is 9.80665 m/s². Factorials go up to 3000. Dates are read day first.

## Code

| Folder | What it holds |
|---|---|
| `engine` | Decimal functions, parser, natural phrases, units, dates |
| `tape` | Tape lines and how they depend on each other |
| `tools` | The 26 calculators, as fields plus a function |
| `data` | Settings, history and tape, saved in one private file |
| `ui` | Compose screens, keys and icons, all drawn in code |
| `widget` | Home screen widget |

The interface font is [Figtree](https://github.com/erikdkennedy/figtree), under the SIL Open Font License in `app/src/main/assets/licences`.

## Device checklist

Automated tests can't judge these, so check them on a real phone.

- [ ] Keys feel right: vibration, optional sound, and the sinking movement
- [ ] Swiping between keypads is smooth and the colours blend
- [ ] Snow falls gently, and stops with battery saver on or with animations removed
- [ ] The keyboard button opens the phone keyboard, and closing it brings the keys back
- [ ] Dragging the cursor, selecting and pasting work in the sum
- [ ] TalkBack reads keys, tape lines and results sensibly
- [ ] Rotating the phone keeps the sum, tape and open tool
- [ ] Closing the app from recents and opening it again restores everything
- [ ] The widget can be added, resized and used, in light and dark
- [ ] Copy and share work with other apps
- [ ] Nothing is hidden by the camera cutout or the navigation bar
