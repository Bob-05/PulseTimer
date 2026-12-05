# Замер запуска PulseTimer на подключённом устройстве.
#
# Что делает:
#  1. печатает системный масштаб анимаций и режим экрана — при
#     animator_duration_scale != 1 Compose ускоряет tween'ы, и «рывки» видны
#     даже на идеально быстром коде;
#  2. снимает покадровую статистику gfxinfo вокруг холодного старта;
#  3. повторяет прогон после полной AOT-компиляции — это проверка гипотезы
#     «кадры съедает JIT, а не сама анимация».
#
# Сводку по кадрам самого окна анимации печатает приложение в logcat:
#   adb logcat -s LaunchFrames LaunchTimeline
# (метки таймлайна включаются: adb shell setprop log.tag.LaunchTimeline DEBUG)
#
# Запуск:  powershell -ExecutionPolicy Bypass -File scripts\measure-launch.ps1

param(
    [string]$Package = "com.bahtiarazizov.pulsetimer",
    # Полное имя активности, а не относительное `.MainActivity`: `applicationId`
    # (`com.bahtiarazizov.pulsetimer`) не совпадает с namespace (`com.pulsetimer`),
    # поэтому краткая форма разворачивалась в несуществующий
    # `com.bahtiarazizov.pulsetimer.MainActivity` и `am start` молча падал с
    # `Error type 3`, а замер получал «No process found».
    [string]$Activity = "com.pulsetimer.MainActivity",
    [string]$OutDir = "build\launch-measure"
)

$ErrorActionPreference = "Stop"

if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
    throw "adb не найден в PATH"
}

$devices = adb devices | Select-Object -Skip 1 | Where-Object { $_ -match "\sdevice$" }
if (-not $devices) {
    throw "Устройство не подключено (adb devices пуст)"
}

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

function Write-Section([string]$Title) {
    Write-Host ""
    Write-Host "=== $Title ===" -ForegroundColor Cyan
}

Write-Section "Окружение"
Write-Host "animator_duration_scale  : $(adb shell settings get global animator_duration_scale)"
Write-Host "transition_animation_scale: $(adb shell settings get global transition_animation_scale)"
Write-Host "window_animation_scale   : $(adb shell settings get global window_animation_scale)"
adb shell dumpsys display |
    Select-String -Pattern "mActiveModeId|refreshRate|fps" |
    Select-Object -First 8 |
    ForEach-Object { Write-Host $_.Line.Trim() }

function Measure-ColdStart([string]$Label) {
    Write-Section "Холодный старт: $Label"
    adb logcat -c | Out-Null
    adb shell am force-stop $Package | Out-Null
    adb shell dumpsys gfxinfo $Package reset | Out-Null
    $start = adb shell am start -W -n "$Package/$Activity" 2>&1
    $start |
        Select-String -Pattern "Status|LaunchState|TotalTime|WaitTime|Error" |
        Select-Object -First 4 |
        ForEach-Object { Write-Host $_.Line.Trim() }
    Start-Sleep -Seconds 4
    $path = Join-Path $OutDir "gfxinfo-$Label.txt"
    adb shell dumpsys gfxinfo $Package framestats > $path
    $janky = (Select-String -Path $path -Pattern "Janky frames" | Select-Object -First 1)
    if ($janky) { Write-Host $janky.Line.Trim() } else { Write-Host "нет статистики кадров в $path" }
    Write-Host "полный вывод: $path"
    adb logcat -d -s LaunchFrames LaunchTimeline > (Join-Path $OutDir "logcat-$Label.txt")
    Write-Host "logcat:       $(Join-Path $OutDir "logcat-$Label.txt")"
}

Measure-ColdStart "normal"

Write-Section "Полная AOT-компиляция (контроль JIT)"
adb shell cmd package compile -m speed -f $Package
Measure-ColdStart "aot"

Write-Host ""
Write-Host "Сравните колонки janky/50th/90th в обоих файлах:"
Write-Host "  - если AOT заметно лучше — кадры съедает компиляция, лечится baseline profile;"
Write-Host "  - если одинаково — смотрите LaunchFrames: mainBound vs renderBound."
