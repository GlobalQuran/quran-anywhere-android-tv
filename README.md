# Global Quran for Android TV

**Listen to the whole Quran on your TV, one verse at a time.** Pick a surah, press play with your remote, and the verse appears large in the Mushaf lettering with the translation beside it, on a calm background that moves with the recitation.

<p align="center"><b>Coming soon to Google Play</b> · free, no ads · Android TV, Google TV and Fire TV</p>

<p align="center"><img src="docs/screenshots/2-listen-day.jpg" alt="Listening to Ayat al-Kursi: the Arabic in the Mushaf font with tajweed colours and the English translation below" width="880"></p>

<table>
<tr>
<td width="50%" align="center"><img src="docs/screenshots/1-home-day.jpg" alt="Home screen with Start and a shelf of surahs"><br><sub><b>Home</b> · resume with one press</sub></td>
<td width="50%" align="center"><img src="docs/screenshots/3-surahs-day.jpg" alt="All 114 surahs with filters"><br><sub><b>Surahs</b> · all 114, filter by Makkan, Madinan or juz</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/screenshots/5-listen-night.jpg" alt="Listening at night on the Ripples background"><br><sub><b>Night look</b> · rings of light follow the voice</sub></td>
<td align="center"><img src="docs/screenshots/4-settings-day.jpg" alt="Settings: Arabic text, translation, reciter, voice, look, account"><br><sub><b>Settings</b> · make it yours</sub></td>
</tr>
</table>

## What you get

- 🎧 Many reciters, or switch the Arabic off and hear a translation voice only
- 📖 The Madani Mushaf lettering with tajweed colours
- 🌍 A translation in your language, with transliteration if you like
- 🌗 Night, Day or Auto look, three backgrounds, and a framed book page view
- 📺 Made for the remote: Back hides the player, then takes you home
- 🔄 Optional sign-in with a code (no typing on the TV) to bring your settings from your other devices
- 🆓 Free, no ads. Needs an internet connection.

## Get started

Once it's on Google Play: open the **Play Store** on your TV, search **Global Quran TV**, install it, and press **Start**.

---

## For developers

Kotlin and Jetpack Compose, one module (`app`), package `com.globalquran.tv`, Android 7.0+ (minSdk 24). Needs JDK 21.

```bash
./gradlew assembleDebug                                   # app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk  # onto a TV, or an emulator
```

The first build takes a few minutes because it compiles a small native library for each CPU type.

**Launch options** (debug builds only), passed as intent extras:

```bash
adb shell am start -n com.globalquran.tv/.MainActivity --ez reset true \
  --es screen listen --ei s 2 --ei a 255 --ei started 1 --es theme night
```

Others: `--es screen surahs|settings`, `--es listenKind book`, `--es lsbg 2|3|4`, `--es font amiri`, `--ei autoplay 1`.

- The Mushaf fonts come from the CDN as `.woff2`, which Android can't load. The app decodes them with Google's woff2 + brotli decoder (MIT, vendored in `app/src/main/cpp/third_party`).
- The screen is laid out at 1920 × 1080 (960 × 540 dp).
- Release builds are signed with a key kept outside this repo. Without it, the release build is simply unsigned.
- Text, translations and audio come from the [Global Quran API](https://docs.globalquran.com). The API key in the code only identifies the app; it isn't a secret.
- Store text and graphics are in `docs/store/`.

## Part of Quran Anywhere

The Global Quran reader on every screen: [web](https://github.com/GlobalQuran/quran-anywhere) · [phones, tablets and computers](https://github.com/GlobalQuran/quran-anywhere-app) · [Apple TV](https://github.com/GlobalQuran/quran-anywhere-apple-tv) · **Android TV** · [LG TV](https://github.com/GlobalQuran/quran-anywhere-lg-tv) · [Apple Watch and Wear OS](https://github.com/GlobalQuran/quran-anywhere-watch) · [Apple Vision Pro](https://github.com/GlobalQuran/quran-anywhere-vision-pro) · [Meta Quest](https://github.com/GlobalQuran/quran-anywhere-quest-vr) · [WordPress](https://github.com/GlobalQuran/quran-anywhere-wordpress)

## License

The code is licensed under [Apache 2.0](LICENSE). The names "Global Quran" and "Quran Anywhere" and their logos are not part of that license, so if you build on this code, please give your app its own name.

The Quran text, translations, recitations and Mushaf fonts (from [Quran.com](https://quran.com)) come from their own sources and keep their own terms. The woff2 and brotli decoders in `app/src/main/cpp/third_party` are Google's, under the MIT license.
