# Uji performa aplikasi AZENKIVO di HP lewat adb:
#  - waktu buka aplikasi dari mati (cold start) 5 kali
#  - waktu tampil Beranda setelah splash
#  - pemakaian memori (PSS) di Beranda
#  - kelancaran gambar (frame) saat menggulir Beranda
param(
    [Parameter(Mandatory = $true)][string]$Adb,
    [Parameter(Mandatory = $true)][string]$Apk,
    [Parameter(Mandatory = $true)][string]$Keluaran
)

$ErrorActionPreference = "Continue"
$pkg = "com.example.azenkivo"
New-Item -ItemType Directory -Force -Path $Keluaran | Out-Null
$ringkasan = Join-Path $Keluaran "ringkasan.txt"
$baris = New-Object System.Collections.Generic.List[string]

function Catat([string]$teks) {
    Write-Host "   $teks"
    $script:baris.Add($teks)
}

function AdbShell([string]$perintah) {
    & $Adb shell $perintah 2>&1 | Out-String
}

$model = (AdbShell "getprop ro.product.model").Trim()
$merek = (AdbShell "getprop ro.product.manufacturer").Trim()
$versi = (AdbShell "getprop ro.build.version.release").Trim()
$sdk = (AdbShell "getprop ro.build.version.sdk").Trim()
Catat "Perangkat      : $merek $model (Android $versi, API $sdk)"
Catat "Waktu uji      : $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')"

# 1. Pasang APK debug terbaru
Write-Host "   Memasang APK..."
& $Adb install -r -t $Apk 2>&1 | Out-File (Join-Path $Keluaran "install.txt")

# 2. Sesi Tamu supaya langsung masuk Beranda (tanpa tutorial & login)
$prefXml = @"
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="tutorial_seen" value="true" />
    <boolean name="isLogin" value="true" />
    <string name="username">Tamu</string>
</map>
"@
$prefLokal = Join-Path $Keluaran "user_pref.xml"
[System.IO.File]::WriteAllText($prefLokal, $prefXml)
AdbShell "am force-stop $pkg" | Out-Null
& $Adb push $prefLokal /data/local/tmp/user_pref.xml 2>&1 | Out-Null
AdbShell "chmod 644 /data/local/tmp/user_pref.xml" | Out-Null
AdbShell "run-as $pkg mkdir -p shared_prefs" | Out-Null
AdbShell "cat /data/local/tmp/user_pref.xml | run-as $pkg sh -c 'cat > shared_prefs/user_pref.xml'" | Out-Null
$cekPref = AdbShell "run-as $pkg cat shared_prefs/user_pref.xml"
if ($cekPref -notmatch "isLogin") { Catat "Catatan        : sesi Tamu gagal disiapkan, pengukuran memakai alur awal aplikasi" }

# 3. Cold start 5 kali
$waktuSplash = @()
$waktuBeranda = @()
for ($i = 1; $i -le 5; $i++) {
    AdbShell "am force-stop $pkg" | Out-Null
    Start-Sleep -Seconds 2
    & $Adb logcat -c 2>&1 | Out-Null
    $hasil = AdbShell "am start -W -n $pkg/.SplashActivity"
    if ($hasil -match "TotalTime:\s+(\d+)") { $waktuSplash += [int]$Matches[1] }
    Start-Sleep -Seconds 5
    $log = & $Adb logcat -d 2>&1 | Out-String
    if ($log -match "Displayed $pkg/\.MainActivity(?: for user \d+)?: \+(?:(\d+)s)?(\d+)ms") {
        $detik = 0
        if ($Matches[1]) { $detik = [int]$Matches[1] }
        $waktuBeranda += ($detik * 1000 + [int]$Matches[2])
    }
    Write-Host "   Cold start ke-$i selesai"
}
if ($waktuSplash.Count -gt 0) {
    $rata = [math]::Round(($waktuSplash | Measure-Object -Average).Average)
    Catat ("Cold start     : rata-rata {0} ms (min {1}, maks {2}) dari {3} kali -> {4}" -f $rata,
        ($waktuSplash | Measure-Object -Minimum).Minimum, ($waktuSplash | Measure-Object -Maximum).Maximum,
        $waktuSplash.Count, ($waktuSplash -join ", "))
} else { Catat "Cold start     : tidak terbaca" }
if ($waktuBeranda.Count -gt 0) {
    $rataB = [math]::Round(($waktuBeranda | Measure-Object -Average).Average)
    Catat ("Tampil Beranda : rata-rata {0} ms setelah splash 2 detik -> {1}" -f $rataB, ($waktuBeranda -join ", "))
} else { Catat "Tampil Beranda : tidak terbaca dari logcat" }

# 4. Memori di Beranda
Start-Sleep -Seconds 3
$mem = AdbShell "dumpsys meminfo $pkg"
$mem | Out-File (Join-Path $Keluaran "meminfo.txt")
if ($mem -match "TOTAL PSS:\s+(\d+)") { $pss = [int]$Matches[1] }
elseif ($mem -match "TOTAL\s+(\d+)") { $pss = [int]$Matches[1] }
if ($pss) { Catat ("Memori (PSS)   : {0:N1} MB" -f ($pss / 1024)) } else { Catat "Memori (PSS)   : tidak terbaca" }

# 5. Kelancaran frame saat menggulir Beranda
$ukuran = AdbShell "wm size"
$lebar = 1080; $tinggi = 2400
$cocok = [regex]::Matches($ukuran, "(\d+)x(\d+)")
if ($cocok.Count -gt 0) {
    $akhir = $cocok[$cocok.Count - 1]
    $lebar = [int]$akhir.Groups[1].Value; $tinggi = [int]$akhir.Groups[2].Value
}
$x = [int]($lebar / 2); $bawah = [int]($tinggi * 0.75); $atas = [int]($tinggi * 0.35)
AdbShell "dumpsys gfxinfo $pkg reset" | Out-Null
for ($i = 1; $i -le 5; $i++) {
    AdbShell "input swipe $x $bawah $x $atas 300" | Out-Null
    Start-Sleep -Milliseconds 700
    AdbShell "input swipe $x $atas $x $bawah 300" | Out-Null
    Start-Sleep -Milliseconds 700
}
$gfx = AdbShell "dumpsys gfxinfo $pkg"
$gfx | Out-File (Join-Path $Keluaran "gfxinfo.txt")
if ($gfx -match "Total frames rendered:\s+(\d+)") { $total = $Matches[1] }
if ($gfx -match "Janky frames:\s+(\d+)\s+\(([\d.,]+)%\)") { $jank = $Matches[1]; $persen = $Matches[2] }
if ($gfx -match "50th percentile:\s+(\d+)ms") { $p50 = $Matches[1] }
if ($gfx -match "90th percentile:\s+(\d+)ms") { $p90 = $Matches[1] }
if ($gfx -match "95th percentile:\s+(\d+)ms") { $p95 = $Matches[1] }
if ($gfx -match "99th percentile:\s+(\d+)ms") { $p99 = $Matches[1] }
Catat "Frame digulir  : $total frame, tersendat $jank ($persen%)"
Catat "Waktu frame    : p50 $p50 ms, p90 $p90 ms, p95 $p95 ms, p99 $p99 ms"

$baris | Out-File -Encoding utf8 $ringkasan
Write-Host ""
Write-Host "   Ringkasan tersimpan di $ringkasan"
