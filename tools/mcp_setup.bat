@echo off
REM Registers Concat's MCP server with Claude Code for this user, in auto mode:
REM through the open Concat window when Settings > Automation is on (the window
REM then lends the project it has open, see docs\MCP.md), on its own otherwise.
REM Replaces an existing "concat" entry. Restart running Claude sessions after.
REM
REM Optional, in tools\config.bat:
REM   CONCAT_MCP_EXE    the concat.exe to register (default: the installed one)
REM   CONCAT_MCP_ROOTS  folders an agent may write to when no window serves
REM                     (;-separated; default: your home folder)
setlocal

if exist "%~dp0config.bat" call "%~dp0config.bat"
if not defined CONCAT_MCP_EXE set "CONCAT_MCP_EXE=%LOCALAPPDATA%\Programs\Concat\concat.exe"

if not exist "%CONCAT_MCP_EXE%" (
    echo [ERROR] Concat not found: %CONCAT_MCP_EXE%
    echo Install Concat, or set CONCAT_MCP_EXE in tools\config.bat.
    exit /b 1
)

where claude >nul 2>&1
if errorlevel 1 (
    echo [ERROR] The claude CLI is not on PATH.
    exit /b 1
)

REM Fails when there is no entry yet; that is fine.
call claude mcp remove concat -s user >nul 2>&1

if defined CONCAT_MCP_ROOTS (
    call claude mcp add concat -s user -e "CONCAT_MCP_ROOTS=%CONCAT_MCP_ROOTS%" -- "%CONCAT_MCP_EXE%" --mcp
) else (
    call claude mcp add concat -s user -- "%CONCAT_MCP_EXE%" --mcp
)
if errorlevel 1 (
    echo [ERROR] claude mcp add failed.
    exit /b 1
)

call claude mcp get concat
set "RESULT=%ERRORLEVEL%"
echo.
echo Done. Restart running Claude sessions so they pick it up.
exit /b %RESULT%
