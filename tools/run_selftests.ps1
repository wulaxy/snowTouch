# Windows 原生桌面自测:与 tools/run_selftests.sh 同一套编译/运行逻辑,
# 不依赖 Linux 符号链接、python3 或 ../toolchain 的 Linux 布局。
#
# 用法(在仓库根目录或任意位置):
#   powershell -ExecutionPolicy Bypass -File tools\run_selftests.ps1 `
#       -AndroidJar "D:\A\toolchain\platform-35\android-35\android.jar" `
#       -AssetsFrom "D:\A\snowTouch\assets"
#
# 说明:
#   - AndroidJar 不传时依次找 ..\toolchain\platform-35\android-35\android.jar、
#     %ANDROID_JAR%、%ANDROID_HOME%\platforms\android-35\android.jar。
#   - assets/ 被 .gitignore 忽略,新克隆没有;可传 -AssetsFrom 从已有 checkout
#     复制,或按 README 用 build.sh 生成。
#   - libs/ 只有出 APK 才需要,桌面自测不依赖 .so。
#   - OkHttp/Okio/Kotlin jar 缺失时下载到 .cache\deps(与 build.gradle 同版本)。

param(
    [string]$AndroidJar = "",
    [string]$AssetsFrom = "",
    [string]$JavaHome = ""
)

$ErrorActionPreference = "Stop"
try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch {}
$Root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
Set-Location $Root

function Fail([string]$msg) {
    Write-Host $msg -ForegroundColor Red
    exit 1
}

# --- JDK ---
if (-not $JavaHome) {
    if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME "bin\javac.exe"))) {
        $JavaHome = $env:JAVA_HOME
    } elseif (Test-Path (Join-Path $Root "..\toolchain\jdk\bin\javac.exe")) {
        $JavaHome = (Resolve-Path (Join-Path $Root "..\toolchain\jdk")).Path
    }
}
if ($JavaHome) {
    $Javac = Join-Path $JavaHome "bin\javac.exe"
    $Java = Join-Path $JavaHome "bin\java.exe"
} else {
    $jc = Get-Command javac.exe -ErrorAction SilentlyContinue
    $jv = Get-Command java.exe -ErrorAction SilentlyContinue
    if (-not $jc -or -not $jv) {
        Fail "找不到 JDK:先装 JDK 17+ 并设 JAVA_HOME,或把 javac/java 加进 PATH"
    }
    $Javac = $jc.Source
    $Java = $jv.Source
}
if (-not (Test-Path $Javac)) { Fail "找不到 javac: $Javac" }
if (-not (Test-Path $Java)) { Fail "找不到 java: $Java" }

# --- assets(词典资产,被 .gitignore 忽略) ---
if (-not (Test-Path (Join-Path $Root "assets\pinyin.txt"))) {
    if ($AssetsFrom) {
        if (-not (Test-Path $AssetsFrom)) { Fail "找不到 -AssetsFrom 目录: $AssetsFrom" }
        $srcAssets = (Resolve-Path $AssetsFrom).Path
        New-Item -ItemType Directory -Force -Path (Join-Path $Root "assets") | Out-Null
        Copy-Item (Join-Path $srcAssets "*") (Join-Path $Root "assets") -Recurse -Force
    } else {
        Fail "缺少 assets\pinyin.txt。请传 -AssetsFrom 指向已有 checkout 的 assets 目录,或按 README 用 build.sh 生成资产。"
    }
}

# --- android.jar ---
if (-not $AndroidJar) {
    if ($env:ANDROID_JAR) {
        $AndroidJar = $env:ANDROID_JAR
    } elseif (Test-Path (Join-Path $Root "..\toolchain\platform-35\android-35\android.jar")) {
        $AndroidJar = (Resolve-Path (Join-Path $Root "..\toolchain\platform-35\android-35\android.jar")).Path
    } elseif ($env:ANDROID_HOME -and (Test-Path (Join-Path $env:ANDROID_HOME "platforms\android-35\android.jar"))) {
        $AndroidJar = Join-Path $env:ANDROID_HOME "platforms\android-35\android.jar"
    } elseif ($env:ANDROID_SDK_ROOT -and (Test-Path (Join-Path $env:ANDROID_SDK_ROOT "platforms\android-35\android.jar"))) {
        $AndroidJar = Join-Path $env:ANDROID_SDK_ROOT "platforms\android-35\android.jar"
    }
}
if (-not $AndroidJar -or -not (Test-Path $AndroidJar)) {
    Fail "找不到 android.jar:传 -AndroidJar,或设 ANDROID_JAR / ANDROID_HOME(platforms\android-35\android.jar)。"
}

# --- OkHttp 依赖 jar(网络类自测用本地 mock;首次下载需要网络) ---
$Deps = Join-Path $Root ".cache\deps"
New-Item -ItemType Directory -Force -Path $Deps | Out-Null
$jarList = @(
    @("okhttp-4.12.0.jar", "https://repo1.maven.org/maven2/com/squareup/okhttp3/okhttp/4.12.0/okhttp-4.12.0.jar"),
    @("okio-jvm-3.6.0.jar", "https://repo1.maven.org/maven2/com/squareup/okio/okio-jvm/3.6.0/okio-jvm-3.6.0.jar"),
    @("kotlin-stdlib-1.8.21.jar", "https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/1.8.21/kotlin-stdlib-1.8.21.jar")
)
foreach ($j in $jarList) {
    $path = Join-Path $Deps $j[0]
    if (-not (Test-Path $path) -or (Get-Item $path).Length -eq 0) {
        Write-Host "下载 $($j[0])"
        Invoke-WebRequest -Uri $j[1] -OutFile $path -UseBasicParsing
    }
}
$Cp = "$AndroidJar;$Deps\okhttp-4.12.0.jar;$Deps\okio-jvm-3.6.0.jar;$Deps\kotlin-stdlib-1.8.21.jar"

# --- 编译全部 src + tools ---
$BuildDir = Join-Path $Root "build\selftest"
$Out = Join-Path $BuildDir "classes"
if (Test-Path $BuildDir) { Remove-Item -Recurse -Force $BuildDir }
New-Item -ItemType Directory -Force -Path $Out | Out-Null
$sources = @()
$sources += Get-ChildItem -Path (Join-Path $Root "src") -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$sources += Get-ChildItem -Path (Join-Path $Root "tools") -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$srcList = Join-Path $BuildDir "sources.txt"
[System.IO.File]::WriteAllLines($srcList, $sources, (New-Object System.Text.UTF8Encoding($false)))
Write-Host "编译 $($sources.Count) 个 Java 文件..."
& $Javac -encoding UTF-8 -cp $Cp -d $Out "@$srcList"
if ($LASTEXITCODE -ne 0) { Fail "编译失败" }

$env:JAVA_TOOL_OPTIONS = (("$($env:JAVA_TOOL_OPTIONS) -Djava.net.preferIPv4Stack=true -Dfile.encoding=UTF-8").Trim())

# --- 逐个运行 ---
$argMap = @{
    'PinyinSelfTest'      = @('assets/pinyin.txt', 'assets/chars.txt', 'assets/bigram.txt')
    'PinyinCorpusTest'    = @('assets/pinyin.txt', 'assets/bigram.txt', 'assets/trigram.txt')
    'PinyinEvalTest'      = @('assets/pinyin.txt', 'tools/eval/pinyin_eval.tsv', 'tools/eval/pinyin_eval_daily.tsv', 'tools/eval/pinyin_eval_assoc.tsv')
    'PinyinNegativeSelfTest' = @('assets/pinyin.txt')
    'DictQualitySelfTest' = @('assets/pinyin.txt')
    'V12SelfTest'         = @('assets/opencc.txt')
    'VoiceCorrectSelfTest'= @('assets/pinyin.txt')
    'VoiceShortSelfTest'  = @('assets/pinyin.txt')
    'DictCatsSelfTest'    = @('assets/pinyin.txt', 'assets/dict-cats.txt')
    'KeyNeighborSelfTest' = @('assets/pinyin.txt')
}
$pass = 0
$fail = 0
$failed = @()
$tests = Get-ChildItem -Path (Join-Path $Root "tools") -Filter "*Test.java" | Sort-Object Name
foreach ($t in $tests) {
    $name = $t.BaseName
    $targs = @()
    if ($argMap.ContainsKey($name)) { $targs = $argMap[$name] }
    Write-Host "=== $name ==="
    & $Java -cp "$Out;$Cp" $name @targs
    if ($LASTEXITCODE -eq 0) {
        $pass++
    } else {
        $fail++
        $failed += $name
        Write-Host "*** $name 失败 ***" -ForegroundColor Red
    }
}
Write-Host ""
$failedText = ""
if ($failed.Count -gt 0) { $failedText = " (失败: " + ($failed -join ' ') + ")" }
Write-Host "自测汇总:通过 $pass,失败 $fail$failedText"
if ($fail -ne 0) { exit 1 }
