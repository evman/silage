# Installs (or updates) Silage on Windows from the latest release:
#   irm https://raw.githubusercontent.com/evman/silage/main/install.ps1 | iex
# Downloads Silage-Setup.exe, checks it against the release's SHA256SUMS and runs it silently.
# It's the same per-user installer as the Download button: no administrator access, Start menu and
# desktop shortcuts, an entry in Installed apps, and Silage keeps itself up to date from then on.
# Running it again is safe (it reinstalls the latest version over the current one).
# For tests: SILAGE_REPO_BASE is where Silage-Setup.exe and SHA256SUMS are; SILAGE_NO_LAUNCH=1
# leaves Silage closed afterwards.
& {
    $ErrorActionPreference = 'Stop'
    $ProgressPreference = 'SilentlyContinue'   # Windows PowerShell's progress bar makes downloads crawl
    [Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12

    $base = if ($env:SILAGE_REPO_BASE) { $env:SILAGE_REPO_BASE.TrimEnd('/') } else { 'https://github.com/evman/silage/releases/latest/download' }
    $setupName = 'Silage-Setup.exe'

    if (-not [Environment]::Is64BitOperatingSystem) { throw 'Silage needs 64-bit Windows 10 or 11.' }
    if ([Environment]::OSVersion.Version.Major -lt 10) { throw 'Silage needs Windows 10 or 11.' }

    $dir = Join-Path ([IO.Path]::GetTempPath()) ("silage-install-" + [Guid]::NewGuid().ToString('N'))
    New-Item -ItemType Directory -Path $dir | Out-Null
    try {
        Write-Host 'Downloading Silage...' -ForegroundColor Cyan
        $setup = Join-Path $dir $setupName
        $sums = Join-Path $dir 'SHA256SUMS'
        Invoke-WebRequest -UseBasicParsing -Uri "$base/$setupName" -OutFile $setup
        Invoke-WebRequest -UseBasicParsing -Uri "$base/SHA256SUMS" -OutFile $sums

        $entry = Get-Content $sums | Where-Object { $_ -match "  $([regex]::Escape($setupName))$" } | Select-Object -First 1
        if (-not $entry) { throw "The release's SHA256SUMS doesn't list $setupName." }
        $expected = ($entry -split '\s+')[0].ToLowerInvariant()
        $actual = (Get-FileHash $setup -Algorithm SHA256).Hash.ToLowerInvariant()
        if ($actual -ne $expected) { throw "The download is damaged (checksum mismatch). Please try again." }

        Write-Host 'Installing Silage...' -ForegroundColor Cyan
        $arguments = @('/VERYSILENT', '/SUPPRESSMSGBOXES', '/NORESTART', "/LOG=`"$(Join-Path $dir 'setup.log')`"")
        if ($env:SILAGE_NO_LAUNCH -ne '1') { $arguments += '/RELAUNCH' }
        $p = Start-Process -FilePath $setup -ArgumentList $arguments -Wait -PassThru
        if ($p.ExitCode -ne 0) {
            Get-Content (Join-Path $dir 'setup.log') -Tail 20 -ErrorAction SilentlyContinue | Write-Host
            throw "Setup failed (exit code $($p.ExitCode))."
        }
        Write-Host 'Silage is installed. Find it in the Start menu; it keeps itself up to date.' -ForegroundColor Green
    } finally {
        Remove-Item -Recurse -Force $dir -ErrorAction SilentlyContinue
    }
}
