@echo off
setlocal
cd /d "%~dp0"
title DIABLO GLORY - PC Backend
if not exist data mkdir data
set "DATA_DIR=%CD%\data"
set "PORT=20000"
if not exist .venv (
  echo [DIABLO] Creating Python environment...
  py -3 -m venv .venv
  if errorlevel 1 python -m venv .venv
)
call .venv\Scripts\activate.bat
python -m pip install --upgrade pip
python -m pip install -r requirements.txt
if errorlevel 1 (
  echo [ERROR] Dependency installation failed.
  pause
  exit /b 1
)
echo.
echo DIABLO GLORY backend: http://127.0.0.1:20000/
echo On your phone use this PC's LAN IP in the APK BACKEND setting.
echo Keep this window open while using the app.
echo.
python app.py
pause
