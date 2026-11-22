@echo off
title BingoMalus - Menu de Lancement
chcp 65001 > nul
cd /d "%~dp0"
set GRADLE_OPTS=-Xmx4G -Xms2G

REM Contournement automatique si le cache global .gradle est verrouille par un processus Windows zombie
powershell -NoProfile -Command "$p='%USERPROFILE%\.gradle\caches\journal-1\journal-1.lock'; if(!(Test-Path $p)){exit 0}; try{$f=[System.IO.File]::Open($p,'Open','ReadWrite','None');$f.Close();exit 0}catch{exit 1}" >nul 2>&1
if errorlevel 1 (
    set "GRADLE_USER_HOME=%~dp0.gradle-local"
    if not exist "%~dp0.gradle-local\caches" mkdir "%~dp0.gradle-local\caches"
    if not exist "%~dp0.gradle-local\wrapper" mklink /J "%~dp0.gradle-local\wrapper" "%USERPROFILE%\.gradle\wrapper" >nul
    if not exist "%~dp0.gradle-local\caches\forge_gradle" mklink /J "%~dp0.gradle-local\caches\forge_gradle" "%USERPROFILE%\.gradle\caches\forge_gradle" >nul
    if not exist "%~dp0.gradle-local\caches\modules-2" mklink /J "%~dp0.gradle-local\caches\modules-2" "%USERPROFILE%\.gradle\caches\modules-2" >nul
)

:menu
cls
echo ========================================================
echo          BINGOMALUS - MENU DE TEST MULTIJOUEUR
echo                   (RAM: 4 GB alloues)
echo ========================================================
echo.
echo   [1] Lancer le SERVEUR dedie (Port 25565 - 4GB)
echo   [2] Lancer CLIENT 1 (Pseudo: DevPlayer1 - 4GB)
echo   [3] Lancer CLIENT 2 (Pseudo: DevPlayer2 - 4GB)
echo.
echo   [4] TOUT LANCER (Serveur + 2 Clients avec delais)
echo.
echo   [5] Recompiler le mod (build)
echo   [6] Arreter tous les processus Java/Minecraft
echo.
echo   [0] Quitter
echo.
echo ========================================================
set /p choix="Entrez votre choix [0-6] : "

if "%choix%"=="1" goto launch_server
if "%choix%"=="2" goto launch_client1
if "%choix%"=="3" goto launch_client2
if "%choix%"=="4" goto launch_all
if "%choix%"=="5" goto build_mod
if "%choix%"=="6" goto kill_java
if "%choix%"=="0" goto exit_script

echo Choix invalide.
timeout /t 2 > nul
goto menu

:launch_server
echo.
echo [*] Lancement du Serveur Dedie Forge 1.16.5 (4GB)...
start "BingoMalus - SERVEUR" cmd.exe /k "cd /d "%~dp0" && set GRADLE_OPTS=-Xmx4G -Xms2G && gradlew.bat runServer"
echo Serveur lance dans une nouvelle fenetre !
timeout /t 2 > nul
goto menu

:launch_client1
echo.
echo [*] Lancement du Client 1 (DevPlayer1 - 4GB)...
start "BingoMalus - CLIENT 1 (DevPlayer1)" cmd.exe /k "cd /d "%~dp0" && set GRADLE_OPTS=-Xmx4G -Xms2G && gradlew.bat -Pmc_user=DevPlayer1 -Pmc_dir=client1 runClient"
echo Client 1 lance dans une nouvelle fenetre !
timeout /t 2 > nul
goto menu

:launch_client2
echo.
echo [*] Lancement du Client 2 (DevPlayer2 - 4GB)...
start "BingoMalus - CLIENT 2 (DevPlayer2)" cmd.exe /k "cd /d "%~dp0" && set GRADLE_OPTS=-Xmx4G -Xms2G && gradlew.bat -Pmc_user=DevPlayer2 -Pmc_dir=client2 runClient"
echo Client 2 lance dans une nouvelle fenetre !
timeout /t 2 > nul
goto menu

:launch_all
echo.
echo [*] Etape 1/3 : Lancement du SERVEUR dedie (4GB)...
start "BingoMalus - SERVEUR" cmd.exe /k "cd /d "%~dp0" && set GRADLE_OPTS=-Xmx4G -Xms2G && gradlew.bat runServer"
echo Attente du demarrage du serveur (20 secondes)...
timeout /t 20 /nobreak

echo.
echo [*] Etape 2/3 : Lancement du CLIENT 1 (DevPlayer1 - 4GB)...
start "BingoMalus - CLIENT 1 (DevPlayer1)" cmd.exe /k "cd /d "%~dp0" && set GRADLE_OPTS=-Xmx4G -Xms2G && gradlew.bat -Pmc_user=DevPlayer1 -Pmc_dir=client1 runClient"
echo Attente avant le deuxieme client (10 secondes)...
timeout /t 10 /nobreak

echo.
echo [*] Etape 3/3 : Lancement du CLIENT 2 (DevPlayer2 - 4GB)...
start "BingoMalus - CLIENT 2 (DevPlayer2)" cmd.exe /k "cd /d "%~dp0" && set GRADLE_OPTS=-Xmx4G -Xms2G && gradlew.bat -Pmc_user=DevPlayer2 -Pmc_dir=client2 runClient"

echo.
echo [OK] Tout a ete lance avec succes !
timeout /t 3 > nul
goto menu

:build_mod
echo.
echo [*] Compilation du mod (gradlew build -x test)...
call gradlew.bat build -x test
echo.
pause
goto menu

:kill_java
echo.
echo [*] Arret de toutes les instances Java en cours...
taskkill /F /IM java.exe /T 2>nul
taskkill /F /IM javaw.exe /T 2>nul
echo [OK] Processus Java arretes.
timeout /t 2 > nul
goto menu

:exit_script
exit /b 0
