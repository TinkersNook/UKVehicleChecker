<#
.SYNOPSIS
  Builds the UK Vehicle Checker APK and installs it on the connected phone.

.DESCRIPTION
  Put this file in the project folder, next to gradlew.bat. It builds with Gradle, installs over the existing app
  with adb (data is kept when the signing key matches), opens the app, writes everything to build-and-install.log
  (overwritten each run) and waits for Enter at the end so the window stays open.

.PARAMETER Variant
  release (default, noticeably faster app) or debug.

.PARAMETER Serial
  The phone's serial from "adb devices". Only needed when more than one device is connected.

.PARAMETER NoLaunch
  Do not open the app after installing.

.PARAMETER JavaHome
  A JDK folder to run Gradle with. By default the script uses Android Studio's own Java (its "jbr" folder), because a
  newer Java on the PC can crash the Android build tools.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File .\build-and-install.ps1
  powershell -ExecutionPolicy Bypass -File .\build-and-install.ps1 -Variant debug -NoLaunch
#>
param(
    [ValidateSet('release', 'debug')][string]$Variant = 'release',
    [string]$Serial = '',
    [switch]$NoLaunch,
    [string]$JavaHome = ''
)

$ProjectDir  = $PSScriptRoot
$PackageName = 'tinkersnook.ukvehiclechecker'
$Log         = Join-Path $ProjectDir 'build-and-install.log'
Set-Content -Path $Log -Value ''
$Started     = Get-Date
$Succeeded   = $false
$script:LastOutput = @()

function Write-Log([string]$Message, [string]$Colour = 'Gray') {
    $line = '{0}  {1}' -f (Get-Date -Format 'HH:mm:ss'), $Message
    Write-Host $line -ForegroundColor $Colour
    Add-Content -Path $Log -Value $line
}

# Runs a program, shows and logs every line, and returns its exit code. Output is kept in $script:LastOutput.
function Invoke-Logged([string]$Exe, [string[]]$Arguments) {
    $script:LastOutput = @()
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        & $Exe @Arguments 2>&1 | ForEach-Object {
            # Blank lines from a program's error stream arrive as error records; use their message text.
            $text = if ($_ -is [System.Management.Automation.ErrorRecord]) { $_.Exception.Message } else { "$_" }
            Write-Host $text
            Add-Content -Path $Log -Value $text
            $script:LastOutput += $text
        }
        return $LASTEXITCODE
    }
    finally {
        $ErrorActionPreference = $previous
    }
}

function Find-Adb {
    $roots = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, (Join-Path $env:LOCALAPPDATA 'Android\Sdk'))
    $props = Join-Path $ProjectDir 'local.properties'
    if (Test-Path $props) {
        $line = Get-Content $props | Where-Object { $_ -match '^sdk\.dir=' } | Select-Object -First 1
        if ($line) { $roots += (($line -replace '^sdk\.dir=', '') -replace '\\:', ':' -replace '\\\\', '\') }
    }
    foreach ($root in $roots) {
        if ($root) {
            $candidate = Join-Path $root 'platform-tools\adb.exe'
            if (Test-Path $candidate) { return $candidate }
        }
    }
    $onPath = Get-Command adb -ErrorAction SilentlyContinue
    if ($onPath) { return $onPath.Source }
    return $null
}

function Get-JavaMajor([string]$Dir) {
    $release = Join-Path $Dir 'release'
    if (Test-Path $release) {
        $line = Get-Content $release | Where-Object { $_ -match '^JAVA_VERSION=' } | Select-Object -First 1
        if ($line -match 'JAVA_VERSION="?(\d+)(\.(\d+))?') {
            if ($Matches[1] -eq '1') { return [int]$Matches[3] }
            return [int]$Matches[1]
        }
    }
    return 0
}

function Get-JavaCandidates {
    $list = @()
    $studio = Get-Process -Name studio64 -ErrorAction SilentlyContinue | Where-Object { $_.Path } | Select-Object -First 1
    if ($studio) { $list += Join-Path (Split-Path (Split-Path $studio.Path)) 'jbr' }
    foreach ($key in 'HKLM:\SOFTWARE\Android Studio', 'HKCU:\SOFTWARE\Android Studio') {
        $installed = (Get-ItemProperty $key -ErrorAction SilentlyContinue).Path
        if ($installed) { $list += Join-Path $installed 'jbr' }
    }
    $list += Get-ChildItem 'C:\Program Files\Android' -Directory -Filter 'Android Studio*' -ErrorAction SilentlyContinue | ForEach-Object { Join-Path $_.FullName 'jbr' }
    $list += Join-Path $env:LOCALAPPDATA 'Programs\Android Studio\jbr'
    $toolbox = Join-Path $env:LOCALAPPDATA 'JetBrains\Toolbox\apps\android-studio'
    if (Test-Path $toolbox) {
        $list += Get-ChildItem $toolbox -Recurse -Depth 4 -Filter java.exe -ErrorAction SilentlyContinue | ForEach-Object { $_.Directory.Parent.FullName }
    }
    $downloaded = Join-Path $env:USERPROFILE '.jdks'
    if (Test-Path $downloaded) { $list += Get-ChildItem $downloaded -Directory | ForEach-Object { $_.FullName } }
    foreach ($vendor in 'Java', 'Eclipse Adoptium', 'Microsoft', 'Zulu', 'Amazon Corretto', 'BellSoft', 'Semeru') {
        $root = Join-Path $env:ProgramFiles $vendor
        if (Test-Path $root) { $list += Get-ChildItem $root -Directory | ForEach-Object { $_.FullName } }
    }
    if ($env:JAVA_HOME) { $list += $env:JAVA_HOME }
    return @($list | Where-Object { $_ -and (Test-Path (Join-Path $_ 'bin\java.exe')) } | Select-Object -Unique)
}

# The Android Gradle Plugin in this project supports Java 17 to 21. Picks the first such JDK (Android Studio's own
# first) and tells Gradle to use it. Sets $script:GradleJava, or leaves it empty when only another Java was found.
function Set-JavaHome {
    $script:GradleJava = ''
    if ($JavaHome) {
        if (-not (Test-Path (Join-Path $JavaHome 'bin\java.exe'))) { throw "-JavaHome '$JavaHome' has no bin\java.exe." }
        $script:GradleJava = $JavaHome
    }
    else {
        $candidates = Get-JavaCandidates
        foreach ($candidate in $candidates) { Write-Log ('Found Java {0}: {1}' -f (Get-JavaMajor $candidate), $candidate) }
        $script:GradleJava = [string]($candidates | Where-Object { $m = Get-JavaMajor $_; $m -ge 17 -and $m -le 21 } | Select-Object -First 1)
    }
    if ($script:GradleJava) {
        $env:JAVA_HOME = $script:GradleJava
        Write-Log "Gradle will run on this Java: $($script:GradleJava)"
        $null = Invoke-Logged (Join-Path $script:GradleJava 'bin\java.exe') @('-version')
    }
    else {
        Write-Log 'No Java 17 to 21 found (Android Studio''s own Java is one). Using JAVA_HOME or PATH, which may be too new for this project. Pass -JavaHome "<folder>" to choose one.' 'Yellow'
    }
}

try {
    Write-Log "UK Vehicle Checker: build and install ($Variant). Log: $Log" 'Cyan'

    # ---- 1. build ----
    $gradlew = Join-Path $ProjectDir 'gradlew.bat'
    if (-not (Test-Path $gradlew)) { throw "gradlew.bat not found in $ProjectDir. Put this script in the project folder." }
    Set-JavaHome
    $task = 'assemble' + (Get-Culture).TextInfo.ToTitleCase($Variant)
    Write-Log "Building with Gradle ($task). The first build can take several minutes." 'Cyan'
    Push-Location $ProjectDir
    $gradleArgs = @($task, '--console=plain')
    if ($script:GradleJava) { $gradleArgs += "-Dorg.gradle.java.home=$($script:GradleJava)" }
    try { $code = Invoke-Logged $gradlew $gradleArgs } finally { Pop-Location }
    if ($code -ne 0) {
        $text = $script:LastOutput -join "`n"
        if ($text -match 'lintVital') {
            throw "Gradle failed with exit code $code in the Android lint check. See the Java lines near the top of the log and send them with the error."
        }
        throw "Gradle failed with exit code $code. In the log, the first line starting 'e:' or 'error:' or 'FAILURE' is usually the cause."
    }

    $apkDir = Join-Path $ProjectDir "app\build\outputs\apk\$Variant"
    $apk = Get-ChildItem -Path $apkDir -Filter '*.apk' -ErrorAction SilentlyContinue | Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if (-not $apk) { throw "Build finished but no APK was found in $apkDir." }
    if ($apk.Name -like '*unsigned*') { throw "The APK is unsigned ($($apk.Name)) and cannot be installed. Check the release signing setting in app\build.gradle.kts." }
    Write-Log ('Built {0} ({1:N1} MB).' -f $apk.FullName, ($apk.Length / 1MB)) 'Green'

    # ---- 2. find the phone ----
    $adb = Find-Adb
    if (-not $adb) { throw 'adb.exe not found. Install Platform-Tools in Android Studio (SDK Manager) or set ANDROID_HOME.' }
    Write-Log "Using adb: $adb"

    # ---- report which key signed the APK ----
    $sdkRoot = Split-Path (Split-Path $adb)
    $apksigner = Get-ChildItem (Join-Path $sdkRoot 'build-tools') -Directory -ErrorAction SilentlyContinue |
        Sort-Object Name -Descending | ForEach-Object { Join-Path $_.FullName 'apksigner.bat' } | Where-Object { Test-Path $_ } | Select-Object -First 1
    if ($apksigner) {
        $null = Invoke-Logged $apksigner @('verify', '--print-certs', $apk.FullName)
        $owner = $script:LastOutput | Where-Object { $_ -match 'certificate DN:' } | Select-Object -First 1
        if ($owner -match 'Android Debug') { Write-Log 'This APK is signed with the DEBUG key: keystore.properties was not found or not used.' 'Yellow' }
        elseif ($owner) { Write-Log ('Signed by: ' + ($owner -replace '^.*certificate DN:\s*', '')) 'Green' }
        else { Write-Log 'apksigner gave no signer details. See the lines above.' 'Yellow' }
    }
    else { Write-Log 'apksigner not found under the SDK build-tools folder, so the signing key was not checked.' 'Yellow' }
    $null = Invoke-Logged $adb @('start-server')
    $null = Invoke-Logged $adb @('devices')
    $devices = @($script:LastOutput | Where-Object { $_ -match '^\S+\s+(device|unauthorized|offline)\s*$' } | ForEach-Object { $parts = $_ -split '\s+'; [pscustomobject]@{ Serial = $parts[0]; State = $parts[1] } })
    if ($Serial) { $devices = @($devices | Where-Object { $_.Serial -eq $Serial }) }
    if ($devices.Count -eq 0) { throw 'No phone found. Connect it by USB, switch on USB debugging, unlock the phone and accept the "Allow USB debugging" prompt.' }
    $ready = @($devices | Where-Object { $_.State -eq 'device' })
    if ($ready.Count -eq 0) { throw "The phone is listed as '$($devices[0].State)'. Unlock it and accept the USB debugging prompt on its screen, then run this again." }
    if ($ready.Count -gt 1) { throw ('More than one device is connected: {0}. Run again with -Serial <serial>.' -f (($ready | ForEach-Object { $_.Serial }) -join ', ')) }
    $target = $ready[0].Serial
    Write-Log "Installing on $target." 'Cyan'

    # ---- 3. install ----
    $code = Invoke-Logged $adb @('-s', $target, 'install', '-r', $apk.FullName)
    $output = $script:LastOutput -join "`n"
    if ($code -ne 0 -or $output -notmatch 'Success') {
        if ($output -match 'INSTALL_FAILED_UPDATE_INCOMPATIBLE|signatures do not match') {
            throw 'Install failed: the app on the phone was signed with a different key. Uninstalling it would fix this but deletes its saved data, so this script does not do that for you.'
        }
        if ($output -match 'INSTALL_FAILED_VERSION_DOWNGRADE') { throw 'Install failed: the phone has a newer version code than this build.' }
        if ($output -match 'INSTALL_FAILED_INSUFFICIENT_STORAGE') { throw 'Install failed: the phone is out of storage.' }
        throw "Install failed (exit code $code). See the lines above."
    }
    Write-Log 'Installed.' 'Green'

    # ---- 4. open the app ----
    if (-not $NoLaunch) {
        $null = Invoke-Logged $adb @('-s', $target, 'shell', 'monkey', '-p', $PackageName, '-c', 'android.intent.category.LAUNCHER', '1')
    }
    $Succeeded = $true
    Write-Log ('Done in {0:N0} seconds.' -f ((Get-Date) - $Started).TotalSeconds) 'Green'
}
catch {
    Write-Log "FAILED: $($_.Exception.Message)" 'Red'
    Add-Content -Path $Log -Value ($_ | Out-String)
    Write-Log "Full log: build-and-install.log in $ProjectDir" 'Yellow'
}

finally {
    # Gracefully shut down Gradle daemons used by this project.
    $gradlew = Join-Path $ProjectDir 'gradlew.bat'

    if (Test-Path $gradlew) {
        Write-Log 'Shutting down Gradle daemons...' 'Cyan'

        try {
            $stopArgs = @('--stop', '--console=plain')

            # Use the same Java installation as the build.
            if ($script:GradleJava) {
                $stopArgs += "-Dorg.gradle.java.home=$($script:GradleJava)"
            }

            $stopCode = Invoke-Logged $gradlew $stopArgs

            if ($stopCode -eq 0) {
                Write-Log 'Gradle shutdown completed.' 'Green'
            }
            else {
                Write-Log "Gradle shutdown returned exit code $stopCode." 'Yellow'
            }
        }
        catch {
            Write-Log "Gradle shutdown warning: $($_.Exception.Message)" 'Yellow'
        }
    }

    # Wait for Enter only when running in its own window.
    $ownWindow = [Environment]::GetCommandLineArgs() |
        Where-Object { $_ -match '^-(?i:command|file)$' }

    if ($ownWindow) {
        Write-Host ''
        Read-Host 'Press Enter to close this window' | Out-Null
    }
}
