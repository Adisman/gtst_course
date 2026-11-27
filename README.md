# gtst_course this is my first class

## Rewrite Keyboard (Android AI writing keyboard)

An Android keyboard with built-in AI writing help, powered by the Claude API. It's an original app with features similar to AI writing keyboards like QuillBot's.

### Features
- QWERTY keyboard with shift, caps lock (double-tap ⇧), and a numbers/symbols layer. Long-press ⌫ to delete a word.
- AI toolbar: **Paraphrase, Fix grammar, Formal, Friendly, Shorten, Expand**.
  These buttons rewrite the selected text, or the whole field if nothing is selected.
- **Undo** puts the original text back after a rewrite.
- You pick the model in settings: `claude-opus-5-5` (default), `claude-sonnet-5-5` or `claude-haiku-5-5`.

### Get the APK
Every push runs the **Build APK** GitHub Actions workflow (`.github/workflows/android.yml`).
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
