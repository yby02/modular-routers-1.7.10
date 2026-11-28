[CmdletBinding()]
param(
    [Parameter(Mandatory)] [string] $ModJar,
    [Parameter(Mandatory)] [string] $ProbeJar,
    [Parameter(Mandatory)] [string] $RunDir,
    [string] $ManaJar,
    [string] $MuyaJar,
    [string[]] $VersionMods = @(),
    [string] $Java8Home = $env:JAVA8_HOME,
    [int] $Width = 960,
    [int] $Height = 640,
    [hashtable] $JvmProperty = @{},
    [switch] $PrepareOnly
)
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
if (-not $ManaJar) { $ManaJar = Join-Path $project 'build/interop/manametalmod-8.0.9.jar' }
if (-not $MuyaJar) {
    $MuyaJar = Join-Path (Split-Path $project -Parent) 'baritone-1.7.10/forge1710/run/manametal-interop/green/mods/Muya_1.11.1.jar'
}
if (-not $Java8Home) { $Java8Home = 'E:/Minecraft/Java/【1.7.10-1.12.2】jdk8u492-b09' }
$java = (Get-Item -LiteralPath (Join-Path $Java8Home 'bin/java.exe')).FullName
$jars = @($ModJar, $ProbeJar, $ManaJar, $MuyaJar) | ForEach-Object {
    $item = Get-Item -LiteralPath $_
    if ($item.PSIsContainer -or $item.Extension -ne '.jar') { throw "缺少可用的模组 JAR $($_)" }
    $item
}

$runtimeFile = Join-Path $project 'build/client-runtime.json'
if (-not (Test-Path -LiteralPath $runtimeFile)) {
    & (Join-Path $PSScriptRoot 'Build.ps1') -Java8Home $Java8Home -Offline -Tasks @('-I','tools/client-runtime.init.gradle','exportClientRuntime')
}
$runtime = Get-Content -LiteralPath $runtimeFile -Encoding utf8 -Raw | ConvertFrom-Json
if ($runtime.mainClass -ne 'net.minecraft.launchwrapper.Launch') { throw '缺少生产环境 LaunchWrapper' }
$required = @(
    (Join-Path $runtime.assetsDir 'indexes/1.7.10.json'),
    (Join-Path $runtime.nativesDir 'lwjgl64.dll'),
    (Join-Path $runtime.nativesDir 'OpenAL64.dll')
) + @($runtime.classpath)
foreach ($file in $required) {
    if (-not (Test-Path -LiteralPath $file -PathType Leaf)) { throw "客户端依赖缺失 $file" }
}
$game = [IO.Path]::GetFullPath($RunDir, (Get-Location).Path)
$projectPrefix = [IO.Path]::GetFullPath($project).TrimEnd([IO.Path]::DirectorySeparatorChar) + [IO.Path]::DirectorySeparatorChar
if (-not $game.StartsWith($projectPrefix, [StringComparison]::OrdinalIgnoreCase)) { throw '客户端测试目录需位于移植项目内' }
if (Test-Path -LiteralPath $game) {
    if (Get-ChildItem -LiteralPath $game -Force | Select-Object -First 1) { throw "请为本次运行指定新的独立目录 $game" }
}
$mods = [IO.Directory]::CreateDirectory((Join-Path $game 'mods')).FullName
foreach ($jar in $jars) {
    Copy-Item -LiteralPath $jar.FullName -Destination (Join-Path $mods $jar.Name) -ErrorAction Stop
}
if ($VersionMods.Count) {
    $extra = [IO.Directory]::CreateDirectory((Join-Path $mods '1.7.10')).FullName
    foreach ($path in $VersionMods) {
        $file = Get-Item -LiteralPath $path
        Copy-Item -LiteralPath $file.FullName -Destination (Join-Path $extra $file.Name)
    }
}
[IO.File]::WriteAllLines((Join-Path $game 'options.txt'), @(
    'lang:zh_CN', 'fullscreen:false', 'pauseOnLostFocus:false', 'renderDistance:4',
    'soundCategory_master:0.0', 'showInventoryAchievementHint:false', 'enableVsync:false'
))
$jvm = @('-Xms512m', '-Xmx4g', '-Dfile.encoding=UTF-8', "-Djava.library.path=$($runtime.nativesDir)", "-Dorg.lwjgl.librarypath=$($runtime.nativesDir)")
foreach ($entry in $JvmProperty.GetEnumerator()) { $jvm += "-D$($entry.Key)=$($entry.Value)" }
$arguments = $jvm + @(
    '-cp', ($runtime.classpath -join [IO.Path]::PathSeparator), $runtime.mainClass,
    '--tweakClass', 'cpw.mods.fml.common.launcher.FMLTweaker', '--version', '1.7.10',
    '--gameDir', $game, '--assetsDir', $runtime.assetsDir, '--assetIndex', '1.7.10',
    '--username', 'RouterGuiTest', '--uuid', '8482eefe01fb4b2c8319898b1850f131',
    '--accessToken', '0', '--userProperties', '{}', '--userType', 'legacy',
    '--width', $Width, '--height', $Height
)
if ($PrepareOnly) {
    [PSCustomObject]@{ RunDir = $game; MainClass = $runtime.mainClass; ModFiles = $jars.Name; Libraries = $runtime.classpath.Count }
    return
}
# Start-Process takes one native command line. Quote arguments according to Windows CRT rules.
$native = foreach ($arg in $arguments) {
    $s = [string]$arg
    '"' + (($s -replace '(\\*)"', '$1$1\"') -replace '(\\+)$', '$1$1') + '"'
}
$process = Start-Process -FilePath $java -ArgumentList ($native -join ' ') -WorkingDirectory $game -WindowStyle Hidden -PassThru `
    -RedirectStandardOutput (Join-Path $game 'launcher.stdout.log') -RedirectStandardError (Join-Path $game 'launcher.stderr.log')
[PSCustomObject]@{ ProcessId = $process.Id; RunDir = $game; Started = $process.StartTime; MainClass = $runtime.mainClass }
