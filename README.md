# PPT Remote

A cross-platform Bluetooth presentation controller consisting of a Windows Server (BLE Client) and an Android Client (BLE Server).

This system allows you to use your Android phone's physical Volume Up and Volume Down buttons to control your PowerPoint (or any other slide) presentations on Windows. 

It works globally and reliably in the background via Android `MediaSession` and Foreground Services.

## Architecture 
- **Android App (Kotlin)**: Acts as a BLE Peripheral (Server) and uses `VolumeProviderCompat` within a Foreground Service to capture volume button presses, even when the screen is locked.
- **Windows App (Python)**: Acts as a BLE Central (Client) utilizing `bleak` to scan and connect to the Android phone. When commands are received, it simulates keystrokes using `pyautogui`.

## Getting Started

### 1. Windows App (PC)
The Windows app is built using Python. 

**Running in Development:**
```powershell
cd windows-server
python -m venv venv
.\venv\Scripts\activate
pip install -r requirements.txt
python main.py
```

**Building the Executable (.exe):**
```powershell
cd windows-server
.\build.ps1
```
The standalone executable will be located in `windows-server/dist/ppt_remote/`.

### 2. Android App (Mobile)
The Android app is built using Kotlin and Jetpack Compose.

**Building APK/AAB:**
```powershell
.\build-android.ps1
```
- **Debug APK** (For local installation/testing): `android-client/app/build/outputs/apk/debug/app-debug.apk`
- **Release AAB** (For Play Console): `android-client/app/build/outputs/bundle/release/app-release.aab`

## Usage Instructions
1. Ensure Bluetooth is enabled on both your PC and your Android phone. They do not necessarily need to be strictly paired via OS settings beforehand, as BLE scanning handles discovery, but pairing is recommended for stability.
2. Launch the Android App and press **"Start Service"**. Accept any permission prompts for Bluetooth and Notifications.
3. A persistent notification will appear indicating the service is waiting for a PC connection.
4. Launch the Windows App. Click **"Start Listening"**. 
5. The Windows app will automatically scan for the phone, connect, and the status on both devices will change to "Connected".
6. Open your PowerPoint presentation. Press **Volume Up** on your phone to advance to the next slide, and **Volume Down** to go back.
7. You can customize the mapped keystrokes via the dropdowns in the Windows app UI.
