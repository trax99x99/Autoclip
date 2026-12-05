# AutoClip Studio (Android)

This repository is assembled from the two supplied source documents and includes the corrections listed in Part 2's compile-check section.

## Build from a phone

1. Create a new **public or private GitHub repository** named `AutoClipStudio`.
2. Upload the contents of this folder (not the enclosing folder) using GitHub's web interface. Keep hidden `.github` folder included.
3. Open the repository's **Actions** tab and run **Build AutoClip APK** (or push to `main`).
4. Open the completed workflow run, find **Artifacts**, and download `autoclip-debug-apk`.
5. Extract the downloaded ZIP on Android and install `app-debug.apk`. Android may ask you to allow installs from your browser/file manager.

The workflow builds a **debug APK** signed with Android's debug key. It is suitable for testing and sideloading, not Play Store release distribution.

## Important capability boundaries

- Video splitting/export and signal-based clip ranking are implemented in the source.
- The smart clip detector uses audio energy and scene-change heuristics. It is not a generative AI model and cannot guarantee viral clips.
- TikTok integration opens TikTok's share/import flow. It does not publish silently or bypass TikTok's developer approval.
- TikTok URLs are validated only; the app does not download videos from TikTok.
- Speech transcription requires an optional OpenAI-compatible transcription endpoint and API key. Do not put a real key in source control.
- ML Kit translation downloads language models and requires Google Play services.

## Build status

The project has been assembled and patched, but an Android SDK/Gradle cloud build has **not** been run from this environment. Treat the first GitHub Actions run as the compile verification step. If it fails, download the build log and share it for targeted fixes.
