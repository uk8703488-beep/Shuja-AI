# FunnyToon AI — free, offline cartoon maker (Kotlin + Jetpack Compose)

## What works (100% on-device, no internet, no login, no API keys)
| Feature | How it is done |
|---|---|
| Scenes, backgrounds, characters, captions, speech bubbles | Android `Canvas` drawing (`render/SceneRenderer.kt`) |
| Character animations + scene transitions | Math-driven transforms (bounce, shake, wobble, grow; fade, slide) |
| Voices | Android Text-to-Speech, or record your own voice (`MediaRecorder`) |
| Sound effects | Generated in code (boing, pop, honk, ding) |
| Background music | Any audio file you pick from your phone |
| Preview | Same renderer as export, so preview = final video |
| Export | Real MP4 (H.264 + AAC), 720x1280 (9:16), via `MediaCodec` + `MediaMuxer` |
| Save / share | Projects as JSON in private storage; MP4s in the app's Movies folder; share via Android share sheet |

## NOT included (would need external AI services — nothing is faked)
- AI text-to-video generation
- Photo -> AI cartoon character
- Realistic AI voices
If you add these later, NEVER put the API key in the app (an APK can be unpacked). Put it on your own small server
(env variable), let the app call YOUR server, and have the server call the AI provider.

## Build the APK (beginner steps)
1. Install Android Studio (free): https://developer.android.com/studio
2. Unzip this project. In Android Studio: File > Open > choose the `FunnyToonAI` folder.
3. Wait for "Gradle sync" (first time downloads ~1 GB; needs internet). If asked to install an SDK (API 34), click Install.
4. Build: menu Build > Build Bundle(s) / APK(s) > Build APK(s).
5. Click "locate" in the popup. File: `app/build/outputs/apk/debug/app-debug.apk`.

## Install on your phone
- Easiest: enable Developer options + USB debugging on the phone, plug it in, press the green Run button.
- Or copy `app-debug.apk` to the phone, open it, allow "Install unknown apps" for your file manager when asked.

## Test each stage
1. Home: gradient screen, 3 buttons, 5 animated characters. Tap a character -> editor opens with that character.
2. Creator: change background/characters/animation; the preview updates live.
3. Scenes: + Add, Copy, Delete; the chips switch scenes. Change scene length with the slider.
4. Voice: tap "Hear scene". Turn on a Sound effect and hear it. Tap Record -> allow microphone -> speak -> stop.
5. Music: Choose file, pick an mp3/m4a, press "Play whole video".
6. Export: tap "Export MP4", wait for 100%. Then Share / Play. Find it again in Home > My Videos.
7. My Projects: leave and come back; your project is still there.
