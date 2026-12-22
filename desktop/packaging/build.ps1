# Builds SocialPath Desktop for Windows, with its own Java runtime inside:
#   msi        an installer (needs WiX Toolset 3 on PATH or in Program Files)
#   app-image  a folder with SocialPath.exe that runs without installing
# The result is in desktop/target/installer. Needs JDK 21.
param(
    [ValidateSet('msi', 'app-image')]
    [string] $Type = 'msi',
    # The address of the SocialPath server the program will work with.
    [string] $Server
)
$ErrorActionPreference = 'Stop'

Push-Location (Split-Path $PSScriptRoot)
try {
    $build = if ($Server) { @("-Dsocialpath.server=$Server") } else { @() }
    & ../mvnw.cmd --batch-mode -f pom.xml clean package @build
    if ($LASTEXITCODE -ne 0) { throw 'The build failed' }

    $version = ([xml](Get-Content pom.xml)).project.version
    $options = @('--type', $Type, '--app-version', $version, '--main-jar', "socialpath-desktop-$version.jar",
        '--icon', 'packaging/icon.ico')
    if ($Type -eq 'msi') {
        # The upgrade id never changes: by it a newer version replaces the installed one.
        $options += @('--win-per-user-install', '--win-menu', '--win-shortcut-prompt', '--win-dir-chooser',
            '--win-upgrade-uuid', '6f0c7f0e-2c54-4d53-9a0b-7f3f4c1f5e21')
    }
    $jpackage = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/jpackage.exe' } else { 'jpackage' }
    & $jpackage '@packaging/options.txt' @options
    if ($LASTEXITCODE -ne 0) { throw 'The installer was not built' }
} finally {
    Pop-Location
}
