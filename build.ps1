<#
.SYNOPSIS
    Builds the Otherworld Bugfixes mod jar without Gradle.

.DESCRIPTION
    Compiles against an installed Forge 1.20.1 server: every jar under its libraries\ folder
    (which includes the SRG-mapped Minecraft jar) plus the mod jars listed in $ModJars from its
    mods\ folder. Needs a JDK 17 or newer; the code is compiled for Java 17 with --release 17.
    Output: build\otherworld_bugfixes-<Version>.jar

    Builds against the TEST server by default; the build only ever reads from the server folder.
    The version comes from the VERSION file next to this script.

    -SelfTest also compiles src\selftest\java and adds "-selftest" to the jar name. That jar
    has an extra op command, /otherworldfixes selftest, for checking the mod on a test server.
    Never ship the selftest jar to the live server.

.EXAMPLE
    .\build.ps1
    .\build.ps1 -SelfTest
    .\build.ps1 -ServerDir F:\some_other_server -Version 0.2.0-dev
#>
param(
    [string]$ServerDir = "F:\minecraft_otherworld_test",
    [string]$JdkBin = "C:\Program Files\Java\jdk-23\bin",
    [string]$Version = "",
    [switch]$SelfTest
)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
if (-not $Version) { $Version = (Get-Content (Join-Path $root 'VERSION') -TotalCount 1).Trim() }
if ($Version -notmatch '^\d+\.\d+\.\d+') { throw "Bad version '$Version' (expected e.g. 0.1.0)" }
$build = Join-Path $root 'build'
$classes = Join-Path $build 'classes'
if (Test-Path $classes) { Remove-Item $classes -Recurse -Force }
New-Item -ItemType Directory -Force $classes | Out-Null

# Mods this compiles against. Each fix keeps its mod-specific code in its own class, which only
# loads when that mod is installed, so only FTB Teams is required at runtime.
$ModJars = @('ftb-teams-forge-*.jar', 'ftb-library-forge-*.jar', 'architectury-*.jar',
             'irons_spellbooks-*.jar', 'familiarslib-*.jar', 'geckolib-forge-*.jar')

# Skip the obfuscated Minecraft jars (slim, unpacked, the vanilla bundle): they hold the same
# class names as the SRG jar with a, b, c member names, and javac uses whichever comes first.
$cp = @(Get-ChildItem (Join-Path $ServerDir 'libraries') -Recurse -Filter *.jar |
        Where-Object { $_.Name -notmatch '^server-1\.20\.1(\.jar|-.*-(slim|unpacked)\.jar)$' } |
        ForEach-Object FullName)
foreach ($pattern in $ModJars) {
    $jar = Get-ChildItem (Join-Path $ServerDir 'mods') -Filter $pattern | Select-Object -First 1
    if (-not $jar) { throw "No $pattern in $ServerDir\mods" }
    $cp += $jar.FullName
    Write-Output "Compiling against $($jar.Name)"
}

$srcDirs = @(Join-Path $root 'src\main\java')
if ($SelfTest) { $srcDirs += Join-Path $root 'src\selftest\java' }
$sources = $srcDirs | ForEach-Object { Get-ChildItem $_ -Recurse -Filter *.java } | ForEach-Object FullName
$argFile = Join-Path $build 'javac.args'
$lines = @('--release', '17', '-proc:none', '-Xlint:-removal', '-encoding', 'UTF-8', '-d', "`"$($classes -replace '\\','/')`"",
           '-cp', "`"$(($cp -join ';') -replace '\\','/')`"") + ($sources | ForEach-Object { "`"$($_ -replace '\\','/')`"" })
[IO.File]::WriteAllLines($argFile, $lines)
& (Join-Path $JdkBin 'javac.exe') "@$argFile"
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Copy-Item (Join-Path $root 'src\main\resources\*') $classes -Recurse -Force
$manifest = Join-Path $build 'MANIFEST.MF'
[IO.File]::WriteAllLines($manifest, @(
    'Manifest-Version: 1.0',
    'Implementation-Title: otherworld_bugfixes',
    "Implementation-Version: $Version",
    'MixinConfigs: otherworld_bugfixes.mixins.json',
    ''))
$suffix = if ($SelfTest) { '-selftest' } else { '' }
$jar = Join-Path $build "otherworld_bugfixes-$Version$suffix.jar"
if (Test-Path $jar) { Remove-Item $jar -Force }
& (Join-Path $JdkBin 'jar.exe') --create --file $jar --manifest $manifest -C $classes .
if ($LASTEXITCODE -ne 0) { throw "jar failed" }
Write-Output "Built $jar"
