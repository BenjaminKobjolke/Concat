gh api --method PUT repos/BenjaminKobjolke/Concat/actions/permissions -F enabled=false
set "RESULT=%ERRORLEVEL%"
exit /b %RESULT%
