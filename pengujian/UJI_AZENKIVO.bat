@echo off
rem ==============================================================
rem  Pengujian otomatis AZENKIVO
rem  Unit test, SIT, E2E (HP lewat USB), performa, JMeter, Lint
rem  Cukup klik dua kali file ini. Hasil ada di pengujian\hasil
rem ==============================================================
setlocal EnableExtensions
cd /d "%~dp0.."
set "ROOT=%CD%"
set "HASIL=%ROOT%\pengujian\hasil"
set "LOG=%HASIL%\log"
set "RINGKAS=%HASIL%\RINGKASAN.txt"
title AZENKIVO - Pengujian Otomatis

rem ---- Java bawaan Android Studio (Gradle 9 butuh Java 17+) ----
if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
if exist "%LOCALAPPDATA%\Programs\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%LOCALAPPDATA%\Programs\Android Studio\jbr"
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"

rem ---- adb dan JMeter ----
set "ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"
if not exist "%ADB%" if defined ANDROID_HOME set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"
set "JMETER=%USERPROFILE%\apache-jmeter-5.6.3\bin\jmeter.bat"

if not exist "%HASIL%" mkdir "%HASIL%"
if not exist "%LOG%" mkdir "%LOG%"

set "PILIH=%~1"
if not "%PILIH%"=="" goto mulai
cls
echo.
echo   ==========================================
echo    PENGUJIAN OTOMATIS AZENKIVO
echo   ==========================================
echo.
echo    1. Semua pengujian            (HP harus tersambung USB)
echo    2. Unit test + SIT server     (tanpa HP)
echo    3. SIT Room + E2E di HP
echo    4. Performa aplikasi di HP
echo    5. Uji beban server (JMeter)
echo    6. Analisis kode (Android Lint)
echo.
choice /c 123456 /n /m "   Pilih nomor: "
set "PILIH=%errorlevel%"

:mulai
echo.>> "%RINGKAS%"
echo ===== Pengujian %date% %time% (pilihan %PILIH%) =====>> "%RINGKAS%"
echo   Java  : %JAVA_HOME%
echo   Hasil : %HASIL%
echo.

if "%PILIH%"=="1" (
    call :unit
    call :sit
    call :lint
    call :hp
    call :performa
    call :jmeter
)
if "%PILIH%"=="2" (
    call :unit
    call :sit
)
if "%PILIH%"=="3" call :hp
if "%PILIH%"=="4" call :performa
if "%PILIH%"=="5" call :jmeter
if "%PILIH%"=="6" call :lint

echo.
echo   ==========================================
echo    SELESAI. Ringkasan:
echo   ==========================================
type "%RINGKAS%"
echo.
echo   Folder hasil dibuka. Kabari Claude kalau ada yang GAGAL.
start "" "%HASIL%"
pause
exit /b

rem ==============================================================
:unit
echo   [1] Unit test JUnit ... (pertama kali bisa 3-5 menit)
call gradlew.bat :app:testDebugUnitTest --rerun --tests "com.example.azenkivo.unit.*" --console=plain > "%LOG%\1-unit.txt" 2>&1
if errorlevel 1 (set "ST=GAGAL") else (set "ST=LULUS")
call :salin "app\build\reports\tests\testDebugUnitTest" "1-unit-test"
call :salin "app\build\test-results\testDebugUnitTest" "1-unit-test\xml"
echo       %ST%
echo Unit test JUnit            : %ST%>> "%RINGKAS%"
exit /b

:sit
echo   [2] SIT aplikasi ke server VPS ...
call gradlew.bat :app:testDebugUnitTest --rerun --tests "com.example.azenkivo.sit.*" --console=plain > "%LOG%\2-sit-server.txt" 2>&1
if errorlevel 1 (set "ST=GAGAL") else (set "ST=LULUS")
call :salin "app\build\reports\tests\testDebugUnitTest" "2-sit-server"
call :salin "app\build\test-results\testDebugUnitTest" "2-sit-server\xml"
echo       %ST%
echo SIT aplikasi - server VPS  : %ST%>> "%RINGKAS%"
exit /b

:lint
echo   [6] Analisis kode Android Lint ...
call gradlew.bat :app:lintDebug --console=plain > "%LOG%\6-lint.txt" 2>&1
if errorlevel 1 (set "ST=SELESAI, ada temuan level error") else (set "ST=SELESAI")
if exist "%HASIL%\6-lint" rmdir /s /q "%HASIL%\6-lint"
mkdir "%HASIL%\6-lint"
copy /y "app\build\reports\lint-results-debug.*" "%HASIL%\6-lint\" >nul 2>&1
if not exist "%HASIL%\6-lint\lint-results-debug.html" set "ST=GAGAL, laporan lint tidak terbuat"
echo       %ST%
echo Android Lint               : %ST%>> "%RINGKAS%"
exit /b

:hp
call :cekhp
if errorlevel 1 exit /b
echo   [3] SIT Room + E2E di HP %SERIAL% ... (sekitar 5-10 menit, jangan sentuh HP)
set "ANIM_W=1"
set "ANIM_T=1"
set "ANIM_A=1"
set "STAYON=0"
for /f "delims=" %%a in ('""%ADB%" shell settings get global window_animation_scale"') do set "ANIM_W=%%a"
for /f "delims=" %%a in ('""%ADB%" shell settings get global transition_animation_scale"') do set "ANIM_T=%%a"
for /f "delims=" %%a in ('""%ADB%" shell settings get global animator_duration_scale"') do set "ANIM_A=%%a"
for /f "delims=" %%a in ('""%ADB%" shell settings get global stay_on_while_plugged_in"') do set "STAYON=%%a"
if "%ANIM_W%"=="null" set "ANIM_W=1"
if "%ANIM_T%"=="null" set "ANIM_T=1"
if "%ANIM_A%"=="null" set "ANIM_A=1"
if "%STAYON%"=="null" set "STAYON=0"
"%ADB%" shell settings put global window_animation_scale 0 >nul 2>&1
"%ADB%" shell settings put global transition_animation_scale 0 >nul 2>&1
"%ADB%" shell settings put global animator_duration_scale 0 >nul 2>&1
"%ADB%" shell settings put global stay_on_while_plugged_in 7 >nul 2>&1
"%ADB%" shell input keyevent KEYCODE_WAKEUP
"%ADB%" shell wm dismiss-keyguard >nul 2>&1

call gradlew.bat :app:connectedDebugAndroidTest --console=plain > "%LOG%\3-sit-e2e-hp.txt" 2>&1
if errorlevel 1 (set "ST=GAGAL") else (set "ST=LULUS")
findstr /c:"Error granting runtime permission" "%LOG%\3-sit-e2e-hp.txt" >nul 2>&1 && set "ST=GAGAL, HP menolak izin uji. OPPO/realme: nyalakan Nonaktifkan pemantauan izin di Opsi pengembang"

"%ADB%" shell settings put global window_animation_scale %ANIM_W% >nul 2>&1
"%ADB%" shell settings put global transition_animation_scale %ANIM_T% >nul 2>&1
"%ADB%" shell settings put global animator_duration_scale %ANIM_A% >nul 2>&1
"%ADB%" shell settings put global stay_on_while_plugged_in %STAYON% >nul 2>&1

call :salin "app\build\reports\androidTests\connected" "3-sit-e2e-hp"
call :salin "app\build\outputs\androidTest-results\connected" "3-sit-e2e-hp\xml"
echo       %ST%
echo SIT Room + E2E di HP       : %ST%>> "%RINGKAS%"
exit /b

:performa
call :cekhp
if errorlevel 1 exit /b
echo   [4] Performa aplikasi di HP ... (sekitar 2 menit)
call gradlew.bat :app:assembleDebug --console=plain > "%LOG%\4-build-apk.txt" 2>&1
if errorlevel 1 (
    echo       GAGAL membuat APK
    echo Performa aplikasi di HP    : GAGAL membuat APK>> "%RINGKAS%"
    exit /b
)
if exist "%HASIL%\4-performa-aplikasi" rmdir /s /q "%HASIL%\4-performa-aplikasi"
"%ADB%" shell input keyevent KEYCODE_WAKEUP
powershell -NoProfile -ExecutionPolicy Bypass -File "%ROOT%\pengujian\performa-aplikasi.ps1" -Adb "%ADB%" -Apk "%ROOT%\app\build\outputs\apk\debug\app-debug.apk" -Keluaran "%HASIL%\4-performa-aplikasi"
if exist "%HASIL%\4-performa-aplikasi\ringkasan.txt" (set "ST=SELESAI") else (set "ST=GAGAL")
echo Performa aplikasi di HP    : %ST%>> "%RINGKAS%"
exit /b

:jmeter
echo   [5] Uji beban server VPS dengan JMeter ... (sekitar 6-7 menit)
if not exist "%JMETER%" (
    echo       JMeter tidak ditemukan di %JMETER%
    echo Uji beban JMeter           : GAGAL, JMeter tidak ditemukan>> "%RINGKAS%"
    exit /b
)
if exist "%HASIL%\5-jmeter" rmdir /s /q "%HASIL%\5-jmeter"
mkdir "%HASIL%\5-jmeter"
call "%JMETER%" -n -t "%ROOT%\pengujian\jmeter\azenkivo-api.jmx" -l "%HASIL%\5-jmeter\hasil.jtl" -j "%HASIL%\5-jmeter\jmeter.log" -e -o "%HASIL%\5-jmeter\laporan-html" -Jjmeter.save.saveservice.output_format=csv -Jjmeter.reportgenerator.apdex_satisfied_threshold=500 -Jjmeter.reportgenerator.apdex_tolerated_threshold=1500 > "%LOG%\5-jmeter.txt" 2>&1
if exist "%HASIL%\5-jmeter\laporan-html\index.html" (set "ST=SELESAI") else (set "ST=GAGAL")
echo       %ST%
echo Uji beban JMeter           : %ST%>> "%RINGKAS%"
exit /b

rem ==============================================================
:cekhp
if not exist "%ADB%" (
    echo   adb tidak ditemukan di %ADB%
    echo Cek HP                     : GAGAL, adb tidak ditemukan>> "%RINGKAS%"
    exit /b 1
)
"%ADB%" start-server >nul 2>&1
set "SERIAL="
for /f "skip=1 tokens=1,2" %%a in ('""%ADB%" devices"') do if "%%b"=="device" set "SERIAL=%%a"
if defined SERIAL exit /b 0
echo.
echo   HP belum terdeteksi. Cek:
echo    - kabel USB tersambung dan mode USB "Transfer file"
echo    - Opsi pengembang: USB debugging NYALA
echo    - di layar HP muncul "Izinkan USB debugging?" lalu tekan Izinkan
echo.
"%ADB%" devices
echo Cek HP                     : GAGAL, HP tidak terdeteksi>> "%RINGKAS%"
exit /b 1

:salin
if exist "%HASIL%\%~2" rmdir /s /q "%HASIL%\%~2"
if exist "%~1" robocopy "%~1" "%HASIL%\%~2" /E /NFL /NDL /NJH /NJS /NP >nul
exit /b 0
