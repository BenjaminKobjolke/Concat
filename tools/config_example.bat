@echo off
REM Machine-specific settings for the bats in tools\. Copy to config.bat (gitignored) and adjust.
REM Checkout of https://github.com/BenjaminKobjolke release-tool (run `uv sync` in it once).
set "RELEASE_TOOL_DIR=D:\GIT\BenjaminKobjolke\release-tool"
REM Optional, for tools\mcp_setup.bat: the concat.exe to register as the MCP server
REM (default: the installed one) and the folders an agent may write to when no
REM Concat window serves (;-separated; default: your home folder).
REM set "CONCAT_MCP_EXE=%LOCALAPPDATA%\Programs\Concat\concat.exe"
REM set "CONCAT_MCP_ROOTS=%USERPROFILE%;D:\Videos"
exit /b 0
