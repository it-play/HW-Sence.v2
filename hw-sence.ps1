#requires -Version 5.1
[CmdletBinding()]
param(
    [ValidateSet('jar', 'docker', 'docker-host')]
    [string]$Mode = 'jar'
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

function Invoke-Checked {
    param([string]$Program)
    & $Program @args
    if ($LASTEXITCODE -ne 0) { throw "$Program failed with exit code $LASTEXITCODE." }
}

$port = if ($env:VAXCER_SERVER_PORT) { $env:VAXCER_SERVER_PORT } else { '18029' }
if ($port -notmatch '^[1-9][0-9]{0,4}$' -or [int]$port -gt 65535) {
    throw 'Expected a port between 1 and 65535.'
}
if ($Mode -ne 'docker') {
    $suffix = if ($env:OS -eq 'Windows_NT') { '.exe' } else { '' }
    $java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin/java$suffix" } else { 'java' }
    $version = & $java --version
    if ($LASTEXITCODE -ne 0 -or $version[0] -notmatch '^\S+ (\d+)' -or [int]$Matches[1] -lt 25) {
        throw 'Java 25 or newer is required. Check JAVA_HOME.'
    }
    if ($Mode -eq 'jar') {
        $javac = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin/javac$suffix" } else { 'javac' }
        Get-Command $javac -CommandType Application | Out-Null
    }
}
if ($Mode -ne 'jar') {
    Invoke-Checked docker info | Out-Null
}

$work = Join-Path ([IO.Path]::GetTempPath()) ("hw-sence-" + [guid]::NewGuid())
$source = Join-Path $work 'source'
$archive = Join-Path $work 'main.tar.gz'
$container = $null
$collectorProcess = $null
New-Item -ItemType Directory -Path $source | Out-Null
try {
    Write-Host 'Downloading HW-Sence from main...'
    Invoke-WebRequest -UseBasicParsing -OutFile $archive -Uri 'https://github.com/it-play/HW-Sence.v2/archive/refs/heads/main.tar.gz'
    Invoke-Checked tar -xzf $archive -C $source --strip-components=1
    if ($Mode -eq 'jar') {
        Write-Host 'Building hw-sence.jar...'
        Push-Location -LiteralPath $source
        try {
            if ($env:OS -eq 'Windows_NT') {
                Invoke-Checked .\mvnw.cmd -B -ntp -q '-Dmaven.test.skip=true' package
            } else {
                Invoke-Checked sh ./mvnw -B -ntp -q '-Dmaven.test.skip=true' package
            }
        } finally {
            Pop-Location
        }
        Move-Item -LiteralPath (Join-Path $source 'target/hw-sence.jar') -Destination ./hw-sence.jar -Force
    } else {
        Invoke-Checked docker build -t hw-sence:main $source
    }

    Write-Host "Open http://127.0.0.1:$port/hw-sence/status after startup. Press Ctrl+C to stop."
    switch ($Mode) {
        'jar' {
            Invoke-Checked $java '-Dvaxcer.server.host=127.0.0.1' "-Dvaxcer.server.port=$port" -jar ./hw-sence.jar
        }
        'docker' {
            Invoke-Checked docker run --rm --publish "127.0.0.1:${port}:18029" hw-sence:main
        }
        'docker-host' {
            # Use the exact collector built into the image. Only its snapshots are shared.
            $metrics = Join-Path $work 'metrics'
            $collector = Join-Path $work 'collector.jar'
            New-Item -ItemType Directory -Path $metrics | Out-Null
            $container = Invoke-Checked docker create --publish "127.0.0.1:${port}:18029" `
                --mount "type=bind,src=$metrics,dst=/metrics,readonly" `
                -e HW_SENCE_HOST_FILE=/metrics/status.json hw-sence:main
            Invoke-Checked docker cp "${container}:/app/hw-sence.jar" $collector
            $arguments = '-jar "{0}" --collect "{1}"' -f $collector, $metrics
            $collectorProcess = Start-Process -FilePath $java -ArgumentList $arguments -NoNewWindow -PassThru
            $deadline = [DateTime]::UtcNow.AddSeconds(30)
            while (-not (Test-Path -LiteralPath (Join-Path $metrics 'status.json'))) {
                if ($collectorProcess.HasExited) { throw 'The host collector stopped.' }
                if ([DateTime]::UtcNow -gt $deadline) { throw 'Timed out waiting for host metrics.' }
                Start-Sleep -Milliseconds 250
            }
            Invoke-Checked docker start --attach $container
        }
    }
} finally {
    if ($collectorProcess -and -not $collectorProcess.HasExited) {
        Stop-Process -InputObject $collectorProcess -ErrorAction SilentlyContinue
        $collectorProcess.WaitForExit()
    }
    if ($container) { docker rm -f $container | Out-Null }
    Remove-Item -LiteralPath $work -Recurse -Force
}
