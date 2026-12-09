# DIABLO GLORY — Android + PC local backend

This repository keeps the original Python/AIOHTTP bot backend and dashboard. The Android APK is a WebView client; it does **not** bundle Python or run the bot engine by itself.

## Android phone backend (Termux)

1. Install Termux from its official F-Droid/GitHub distribution.
2. Open Termux and run:

```sh
pkg update -y && pkg install -y git
git clone https://github.com/hasibrihan11-create/ff123.git
cd ff123
chmod +x android/termux-start.sh
./android/termux-start.sh
```

3. Keep Termux open while using the backend.
4. Open DIABLO GLORY APK, press BACKEND and enter `http://127.0.0.1:20000/`.

The backend writes persistent files to `$HOME/diablo-glory-data`.

## PC backend

Install Python 3.11+ on Windows, download/clone this repository, then double-click `start_windows.bat`. The script creates a virtual environment, installs requirements and starts the server on port 20000. Data is stored in the repository's `data` directory.

To connect the APK to the PC, put phone and PC on the same Wi-Fi, find the PC's LAN IPv4 address (for example `192.168.1.20`), allow Python through Windows Firewall on private networks, then set APK BACKEND to `http://192.168.1.20:20000/`.

## Online backend

You can also enter an HTTPS deployment URL in the APK's BACKEND setting.

## Build APK

GitHub Actions builds a debug APK whenever Android files change. Open the repository's **Actions → Build DIABLO GLORY APK**, open the latest successful run, then download artifact `DIABLO-GLORY-Android-APK`. Debug APKs are for testing; public distribution should use a privately signed release APK.

## Notes

- Phone and PC backends are separate instances; they do not automatically sync data.
- Do not expose port 20000 directly to the public internet. Use a properly secured HTTPS reverse proxy/VPN for remote access.
- Some Python packages or game-service dependencies may not support every Android/Termux version. The Android client can still connect to a PC or online backend if local Termux installation is unsupported.
