@echo off
title BingoMalus - Lancement Rapide Complet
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

echo ========================================================
echo      LANCEMENT AUTOMATIQUE BINGOMALUS MULTIJOUEUR
echo                   (RAM: 4 GB par instance)
echo ========================================================
echo.
echo [1/3] Demarrage du Serveur Forge 1.16.5 (4GB)...
start "BingoMalus - SERVEUR" cmd.exe /k "cd /d "%~dp0" && set GRADLE_OPTS=-Xmx4G -Xms2G && gradlew.bat runServer"

echo Attente de 25 secondes pour laisser le serveur demarrer...
timeout /t 25 /nobreak

echo.
echo [2/3] Demarrage du Client 1 (DevPlayer1 - 4GB)...
start "BingoMalus - CLIENT 1" cmd.exe /k "cd /d "%~dp0" && set GRADLE_OPTS=-Xmx4G -Xms2G && gradlew.bat -Pmc_user=DevPlayer1 -Pmc_dir=client1 runClient"

echo Attente de 10 secondes...
timeout /t 10 /nobreak

echo.
echo [3/3] Demarrage du Client 2 (DevPlayer2 - 4GB)...
start "BingoMalus - CLIENT 2" cmd.exe /k "cd /d "%~dp0" && set GRADLE_OPTS=-Xmx4G -Xms2G && gradlew.bat -Pmc_user=DevPlayer2 -Pmc_dir=client2 runClient"

echo.
echo ========================================================
echo  [OK] Serveur et Clients lances avec 4GB de RAM !
echo  Connectez-vous en jeu sur : localhost:25565
echo ========================================================
pause
