# SnJakEye

[Русская версия](README.ru.md) · [Releases](https://github.com/SnJake/SnJakEye/releases) · [MIT license](LICENSE)

Use your Android phone as a webcam on Windows. Connect over **Wi-Fi** or a **USB data cable**, then select **SnJakEye Camera** in a desktop app that supports DirectShow.

**[Download for Windows x64 (ZIP)](https://github.com/SnJake/SnJakEye/releases/latest/download/SnJakEye-Windows-x64.zip)** · **[Download for Android (APK)](https://github.com/SnJake/SnJakEye/releases/latest/download/SnJakEye-Android.apk)**

Switch between the front and rear cameras from either device. The Windows preview shows the same framing and mirroring that other apps receive.

![SnJakEye on Windows, ready for a USB connection](docs/windows-en.png)

## Get started

You need an Android 8.0+ phone with a camera and a 64-bit Windows 10 or 11 PC. Both apps use English or Russian based on the system language.

1. Download both files above or visit the [latest release](https://github.com/SnJake/SnJakEye/releases/latest) for installation notes and checksums.
2. Install `SnJakEye-Android.apk` on your phone. Open SnJakEye and allow camera access. From Android app version 1.1.0, tap **Start camera** to request access.
3. Extract **all** of `SnJakEye-Windows-x64.zip` to a folder you plan to keep. Run `SnJakEye.exe`. The app registers the virtual camera for your Windows account. Leave the `camera` folder next to the executable.

**Switching from a debug build?** The release APK uses a different signing key. If you have the debug APK installed, uninstall it before installing the release. This resets the app’s settings. Future releases can update the signed app in place.

### Starting on your phone

In version 1.1.0 and later, open **PC version** to copy or share the Windows ZIP link. Open the link on your computer. The setup guide and the [privacy policy](docs/privacy/en.md) under **Privacy** work offline and do not require camera permission.

### Wi-Fi

1. Connect the phone and PC to the same local network. The PC may use Ethernet.
2. Select **Wi-Fi** on both devices. Enter the IPv4 address shown on the phone in the Windows app.
3. Click **Connect**. Compare the code on both screens. Approve on the phone only if the codes match.

### USB

1. Install [Android SDK Platform-Tools for Windows](https://developer.android.com/tools/releases/platform-tools). If you already have Android Studio, the client can usually find ADB. Otherwise, extract the `platform-tools` folder next to `SnJakEye.exe`.
2. Enable **USB debugging** in the phone’s [Developer options](https://developer.android.com/studio/debug/dev-options). Plug in a data cable, unlock the phone and authorize your own PC.
3. Select **USB** on both devices and click **Connect** on Windows. Compare the codes and approve on the phone.

A temporary ADB port forward carries the video over the cable. Wi-Fi and USB tethering are unnecessary. Only one USB debugging device should be attached.

## Use the webcam

- Once you see live video, open your call or capture app and select **SnJakEye Camera**. Keep the Windows client running and the phone app in the foreground.
- Tap the two arrows on Android or click **Switch camera** on Windows. **Mirror** flips the preview and the webcam output for both cameras. Windows remembers this setting across restarts.
- Turn the phone sideways to fill the 16∶9 frame. Portrait video keeps its aspect ratio with black bars. The webcam advertises **1280 × 720 at 30 fps**. Actual frame rate depends on exposure, device speed and network conditions.
- **Disconnect** ends the stream and clears the Windows output. **Stop camera** on the phone also closes the listener and releases the camera. Putting the phone app in the background ends the session.
- To uninstall, click **Remove** next to **Virtual webcam** before deleting the Windows folder. Use **Install** to register it again. Uninstall Android normally.

### Compatibility and troubleshooting

| Symptom | What to check |
| --- | --- |
| Webcam missing | Start SnJakEye before opening the video app. Check that the virtual webcam is installed, then restart the video app. The filter supports 32-bit and 64-bit DirectShow clients. Apps restricted to Media Foundation or physical cameras may omit it. |
| Black frame | Verify that the Windows preview is live. Reopen the video app after connecting. Check camera permissions and close other camera apps on the phone. |
| Text appears backwards in Telegram video messages | [Telegram Desktop 7.5.4 flips the recording](https://github.com/telegramdesktop/tdesktop/blob/v7.5.4/Telegram/SourceFiles/ui/controls/round_video_recorder.cpp#L857). Enable **Mirror** in SnJakEye to compensate. Switch it off for apps that already show text correctly. |
| Wi-Fi connection fails | Check the current phone address, guest network isolation, VPN settings and local access to TCP port `49731`. Do not forward this port on your router. |
| USB connection fails | Run `adb devices`. One physical phone should report `device`. Check the cable and the authorization prompt. The client looks in the adjacent `platform-tools` folder, Android SDK locations and `PATH`. |
| Pairing timed out | Wait for the phone to return to **Ready**, reconnect and check the new code. The prompt expires after 35 seconds. |

### How it works

Android uses CameraX to capture a preview and encode JPEG frames. Windows requests frames over TLS, applies rotation and optional mirroring, and feeds BGR video to a DirectShow source filter. The phone listens on its Wi-Fi address or on loopback for USB. Camera control travels over the same connection.

The phone uses a self-signed certificate. The displayed code depends on that certificate and a fresh random value from the PC. Check the code for every connection and use a trusted network. After approval, local applications with access to the virtual camera can receive the stream. SnJakEye has no cloud service, recording feature or microphone stream.

## Build from source

On Windows, install Git, Visual Studio 2022 with **Desktop development with C++** (MSVC v143 and Windows SDK), the **.NET 10 SDK**, JDK 17 or 21, Android SDK Platform 36 and Build Tools 35.0.0. Set `ANDROID_HOME` and `JAVA_HOME` for the command line. The Gradle wrapper is included.

```powershell
git clone https://github.com/SnJake/SnJakEye.git
cd SnJakEye
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\build.ps1
```

The script uses a local SDK at `.build\dotnet\dotnet.exe` if present, otherwise it runs `dotnet` from `PATH`. It fetches a pinned Softcam revision into `.build`, builds both filter architectures, runs the Windows tests, publishes a self-contained desktop client, builds the debug APK and runs Android lint. Close any running copy from `dist` before rebuilding.

| Task | Command or output |
| --- | --- |
| Launch Windows | `dist\SnJakEye-Windows\SnJakEye.exe` |
| Distribute Windows | `dist\SnJakEye-Windows-x64.zip` |
| Install on the connected phone | `adb install -r dist\SnJakEye-Android-debug.apk` |
| Windows only | `powershell -ExecutionPolicy Bypass -File .\scripts\build.ps1 -WindowsOnly` |
| Android only | `.\android\gradlew.bat -p android :app:assembleDebug` |
| Repeat desktop tests after building the filter | `dotnet run --project tests -c Release` |

The [desktop tests](tests/Program.cs) exercise image orientation, padding, mirroring, TLS pairing, fragmented frames, remote switching and frame size limits. To check a live camera through an independent DirectShow consumer, run the following with FFmpeg installed. It decodes 60 frames without creating a recording.

```powershell
ffmpeg -f dshow -i "video=SnJakEye Camera" -frames:v 60 -f null -
```

### Android distribution

The [Russian RuStore listing](docs/rustore/README.md) includes the store copy, screenshots, permissions and review steps. With the existing release signing credentials, run `powershell -ExecutionPolicy Bypass -File .\scripts\prepare-rustore.ps1` to build a signed APK and assemble a versioned folder and ZIP in `dist`. This runs locally and does not submit the app.

## License and credits

SnJakEye is released under the [MIT license](LICENSE). The Windows filter uses [Softcam](https://github.com/tshino/softcam) by tshino and the [Microsoft DirectShow base classes](https://github.com/microsoft/Windows-classic-samples/tree/main/Samples/Win7Samples/multimedia/directshow/baseclasses). The build gives the filter a separate name, COM identifier and shared memory. The Windows package includes their notices and the .NET runtime notices. Android uses [CameraX](https://developer.android.com/media/camera/camerax).
