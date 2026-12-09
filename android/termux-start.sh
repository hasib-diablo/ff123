#!/data/data/com.termux/files/usr/bin/bash
set -e
cd "$(dirname "$0")/.."
echo "[DIABLO] Installing Python requirements..."
pkg install -y python clang make rust libffi openssl
python -m pip install --upgrade pip
python -m pip install -r requirements.txt
mkdir -p "$HOME/diablo-glory-data"
export DATA_DIR="$HOME/diablo-glory-data"
export PORT=20000
echo
echo "DIABLO GLORY backend: http://127.0.0.1:20000/"
echo "Open DIABLO GLORY APK and set BACKEND to that address."
echo "Keep Termux running; Android may stop background processes."
echo
python app.py
