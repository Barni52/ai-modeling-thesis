@echo off
cd /d "%~dp0"

if not exist "src\main\resources\api-keys.txt" (
  copy "src\main\resources\api-keys.txt.example" "src\main\resources\api-keys.txt" >nul
  echo.
  echo  ============================================================
  echo   Created  src\main\resources\api-keys.txt
  echo   ^>^> Open that file, paste your API key, and save it.
  echo   ^>^> Then run this script again.
  echo  ============================================================
  echo.
  pause
  exit /b 0
)

echo Starting ai.modeling on http://localhost:9090
echo (first run downloads Maven + dependencies - this can take a few minutes)
call mvnw.cmd spring-boot:run
pause
