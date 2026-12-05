@echo off
rem Spusti prototyp Studijni asistent: backend (8080) + frontend (5173) a otevre prohlizec.
rem Zavreni obou oken = vypnuti aplikace.

cd /d "%~dp0"

if not exist "backend\.env" (
  echo CHYBA: chybi soubor backend\.env s AI_API_KEY, GOOGLE_CLIENT_ID a GOOGLE_CLIENT_SECRET.
  echo Vytvorte ho podle backend\.env.example - klice dostanete od clena tymu.
  echo Bez klice na AI lze nastavit AI_PROVIDER=mock.
  pause
  exit /b 1
)

if not exist "frontend\node_modules" (
  echo Prvni spusteni - instaluji balicky frontendu...
  pushd frontend
  call npm install
  popd
)

rem Vyvoj: frontend bezi z Vite (npm run dev), proto backend bez buildu frontendu v Mavenu.
start "Studijni asistent - backend (8080)" cmd /k "cd /d "%~dp0backend" && mvnw.cmd spring-boot:run -Dskip.installnodenpm -Dskip.npm"
start "Studijni asistent - frontend (5173)" cmd /k "cd /d "%~dp0frontend" && npm run dev"

echo Cekam, az backend nastartuje (prvni spusteni muze trvat i minutu)...
:wait
timeout /t 3 /nobreak >nul
powershell -NoProfile -Command "try { Invoke-WebRequest -UseBasicParsing http://localhost:5173/api/me -TimeoutSec 2 | Out-Null; exit 0 } catch { exit 1 }"
if errorlevel 1 goto wait

start "" http://localhost:5173
echo Aplikace bezi na http://localhost:5173 - toto okno muzete zavrit.
timeout /t 5 >nul
