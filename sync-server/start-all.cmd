@echo off
cd /d "%~dp0"
start "" /b powershell -NoProfile -NonInteractive -WindowStyle Hidden -ExecutionPolicy Bypass -File run-server-hidden.ps1
exit
