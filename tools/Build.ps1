param(
    [string]$Gradle = $env:GRADLE_EXE,
    [string]$Java8Home = $env:JAVA8_HOME,
    [string]$Java17Home = $env:JAVA17_HOME,
    [string[]]$Tasks = @('reobfJar'),
    [switch]$Offline
)
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
if (-not $Gradle) {
    $Gradle = Join-Path (Split-Path $project -Parent) '03_工具类/构建工具链/gradle-8.14.5/bin/gradle.bat'
}
if (-not $Java8Home) { $Java8Home = 'E:/Minecraft/Java/【1.7.10-1.12.2】jdk8u492-b09' }
if (-not $Java17Home) { $Java17Home = 'E:/Minecraft/Java/【1.20.1】jdk-17.0.19+10' }
foreach ($tool in @($Gradle, (Join-Path $Java8Home 'bin/javac.exe'), (Join-Path $Java17Home 'bin/java.exe'))) {
    if (-not (Test-Path -LiteralPath $tool -PathType Leaf)) { throw "缺少工具 $tool" }
}
$originalJava = $env:JAVA_HOME
$originalJava8 = $env:JAVA8_HOME
$originalJava17 = $env:JAVA17_HOME
Push-Location -LiteralPath $project
try {
    $env:JAVA_HOME = $Java17Home
    $env:JAVA17_HOME = $Java17Home
    $env:JAVA8_HOME = $Java8Home
    $options = @('-Porg.gradle.java.installations.fromEnv=JAVA8_HOME,JAVA17_HOME', '--console=plain')
    if ($Offline) { $options += '--offline' }
    & $Gradle @options @Tasks
    if ($LASTEXITCODE -ne 0) { throw "Gradle 构建失败 ($LASTEXITCODE)" }
} finally {
    Pop-Location
    $env:JAVA_HOME = $originalJava
    $env:JAVA8_HOME = $originalJava8
    $env:JAVA17_HOME = $originalJava17
}
