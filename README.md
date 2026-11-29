# gtst_course this is my first class

## Rewrite Keyboard (Android AI writing keyboard)

An Android keyboard with built-in AI writing help, powered by the Claude API. It's an original app with features similar to AI writing keyboards like QuillBot's.

### Features
- **Emoji:** all of Unicode Emoji 18.0 (2,248 emoji in 9 categories), plus a Recent tab. Long-press an emoji to pick a skin tone. Emoji your phone can't draw are hidden automatically.
- **11 themes:** Charcoal, Light, AMOLED Black, Midnight Blue, Forest, Ocean, Sunset, Rose, Lavender, Sand, High Contrast.
- **5 layouts:** QWERTY, AZERTY, QWERTZ, Dvorak, Colemak. Optional number row, three key heights, and vibration on key press.
- **Typing:** two symbol pages, auto-capitalisation, caps lock (double-tap ⇧), and long-press for accents (é ñ ü…) and punctuation. Long-press ⌫ deletes a word; long-press space switches keyboards.
- **AI toolbar:** Paraphrase, Fix grammar, Formal, Friendly, Shorten, Expand. These rewrite the selected text, or the whole field if nothing is selected. **Undo** puts the original back.
- You pick the model in settings: `claude-opus-5-5` (default), `claude-sonnet-5-5` or `claude-haiku-5-5`.

The emoji list in `app/src/main/assets/emoji.txt` is generated from Unicode's `emoji-test.txt` by `tools/gen_emoji.py`; re-run it when a new Unicode Emoji version ships.

### Get the APK
Direct download: https://github.com/Adisman/gtst_course/releases/download/apk-latest/RewriteKeyboard.apk

Every push runs the **Build APK** GitHub Actions workflow (`.github/workflows/android.yml`) and updates that link.
Open the run in the repo's **Actions** tab and download the `rewrite-keyboard-apk` artifact.
It contains the debug and release APKs. The release APK is signed with the debug key, so it's fine for sideloading but not for the Play Store.

To build it yourself, you need the Android SDK (or Android Studio). Run:
```
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
```

### Setup on the phone
1. Install the APK and open **Rewrite Keyboard**.
2. Tap *Turn on Rewrite Keyboard* and enable it in system settings.
3. Tap *Switch to Rewrite Keyboard*.
4. Paste a Claude API key from console.anthropic.com, then tap **Save**.

### Privacy
Text only leaves the phone when you tap a toolbar button. It goes straight to the Claude API with your key. Normal typing is never sent anywhere.
The API key is kept in the app's private storage.
