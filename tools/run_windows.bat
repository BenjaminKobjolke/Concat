@echo off
REM Builds and starts the Concat desktop app (Windows).
REM For manual use: the run lasts until the app window is closed, so do not
REM register it as a Tickets Watcher command.

if "%TICKETS_WATCHER_COMMAND_RUN%"=="1" (
    echo ERROR: run_windows.bat opens an interactive desktop app and cannot run as a Tickets Watcher command.
    exit /b 2
)

REM Cargo workspace root is src\, not the repo root.
pushd "%~dp0..\src"
cargo run --profile quick -p concat -- %*
set RUNRESULT=%ERRORLEVEL%
popd
exit /b %RUNRESULT%
