@echo off
chcp 65001 > nul
title Suga Video - Gerando APK

echo.
echo ============================================
echo   SUGA VIDEO - Gerador de APK
echo ============================================
echo.

:: Verificar se Java está instalado
java -version >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERRO] Java não encontrado!
    echo.
    echo Instale o JDK 17 ou superior:
    echo https://adoptium.net/
    echo.
    pause
    exit /b 1
)

echo [OK] Java encontrado
echo.
echo Compilando o projeto...
echo.

:: Executar Gradle
call gradlew.bat assembleDebug

if %errorlevel% equ 0 (
    echo.
    echo ============================================
    echo   APK GERADO COM SUCESSO!
    echo ============================================
    echo.
    echo Arquivo: app\build\outputs\apk\debug\app-debug.apk
    echo.

    :: Copiar APK para pasta raiz com nome amigável
    copy "app\build\outputs\apk\debug\app-debug.apk" "SugaVideo.apk" >nul 2>&1
    if %errorlevel% equ 0 (
        echo APK copiado para: SugaVideo.apk
        echo.
        echo Transfira o arquivo SugaVideo.apk para seu celular e instale!
    )

    :: Abrir pasta com o APK
    explorer "app\build\outputs\apk\debug"
) else (
    echo.
    echo [ERRO] Falha na compilação.
    echo Verifique se o Android SDK está configurado.
    echo.
    echo Alternativa: Abra esta pasta no Android Studio
    echo e use Build > Build APK
    echo.
)

pause
