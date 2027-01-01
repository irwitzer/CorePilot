@echo off
powershell.exe -NoProfile -File "%~dp0SpeakerBridge.ps1"
if errorlevel 1 pause
