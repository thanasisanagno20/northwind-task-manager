# Runs every quality check of the project on a Windows machine, in the same order of ideas as CI.
# Needs Docker Desktop and Node. Java is optional: without Java 21 the backend tests run inside a container.
#
#   scripts\qa.ps1              check against the normal stack (started if needed, left running)
#   scripts\qa.ps1 -FreshStack  check against a separate, empty stack that is deleted afterwards
#   scripts\qa.ps1 -SkipBackend leave out the (slow) backend tests

param( # the switches of the script
    # Use a separate compose project with its own empty database, and remove it at the end.
    [switch]$FreshStack,
    # Leave out the backend unit and integration tests.
    [switch]$SkipBackend
)

# Stop at the first PowerShell error.
$ErrorActionPreference = 'Stop'
# The repository root is the folder above this script; all paths start there.
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root # work from the repository root
# The same scanner version and digest that CI uses.
$trivy = 'aquasec/trivy:0.77.0@sha256:6c905f47039ccead7e05e9c452b9a880e02d5a410d7eb6b70fa71fd9f7f54a36'

# Runs one named check and stops the script when a command in it fails.
function Invoke-Check([string]$Name, [scriptblock]$Commands) {
    Write-Host "`n=== $Name ===" -ForegroundColor Cyan # headline of the check
    & $Commands # run its commands
    # Programs such as npm report failure through their exit code, not as a PowerShell error.
    if ($LASTEXITCODE -ne 0) { throw "Check failed: $Name (exit code $LASTEXITCODE)" }
}

# Runs npm in a sub-folder and returns to the root afterwards, also after a failure.
function Invoke-Npm([string]$Folder, [string[]]$Arguments) {
    Push-Location (Join-Path $root $Folder) # go into the sub-folder
    try { & npm.cmd @Arguments } finally { Pop-Location } # run npm and always come back
    if ($LASTEXITCODE -ne 0) { throw "npm $Arguments failed in $Folder" } # stop when npm failed
}

# Remember the previous project name so it can be restored for the caller's shell.
$previousProject = $env:COMPOSE_PROJECT_NAME
if ($FreshStack) { # only for a separate stack
    # The ports are fixed (the Keycloak redirect addresses name them), so no other stack may hold them.
    if (Get-NetTCPConnection -LocalPort 4200 -State Listen -ErrorAction SilentlyContinue) {
        throw 'Port 4200 is in use. Stop the running stack first: docker compose stop' # explain what to do
    }
    # Every docker compose command below now works on this separate project.
    $env:COMPOSE_PROJECT_NAME = 'northwind-qa'
}

try { # whatever fails, the clean-up below still runs
    Invoke-Check 'Markdown links' { node scripts/check-links.mjs } # check: Markdown links

    Invoke-Check 'Frontend: install, lint, unit tests, build' { # check: Frontend: install, lint, unit tests, build
        Invoke-Npm 'frontend' @('ci') # npm in frontend: 'ci'
        Invoke-Npm 'frontend' @('run', 'lint') # npm in frontend: 'run', 'lint'
        Invoke-Npm 'frontend' @('test', '--', '--watch=false') # npm in frontend: 'test', '--', '--watch=false'
        Invoke-Npm 'frontend' @('run', 'build') # npm in frontend: 'run', 'build'
    }

    if (-not $SkipBackend) { # unless asked to skip
        Invoke-Check 'Backend: unit and integration tests (Java 21 container)' { # check: Backend: unit and integration tests (Java 21 container)
            # The sources are copied inside the container, so no build output lands in the repository.
            # The Docker socket lets Testcontainers start the PostgreSQL of the integration tests.
            docker run --rm -v "$root\backend:/src:ro" -v northwind-m2:/root/.m2 `
                -v /var/run/docker.sock:/var/run/docker.sock -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal `
                maven:3.9.16-eclipse-temurin-21 sh -c 'cp -r /src /work && cd /work && rm -rf target && mvn -B -q verify'
        }
    }

    Invoke-Check 'Stack: build and start' { docker compose up --build --wait } # check: Stack: build and start
    Invoke-Check 'API security suite' { node scripts/api-security-suite.mjs } # check: API security suite

    Invoke-Check 'End-to-end UI tests' { # check: End-to-end UI tests
        Invoke-Npm 'e2e' @('ci') # npm in e2e: 'ci'
        # Use Playwright's Chromium (downloaded once); set E2E_CHANNEL=msedge to use the installed Edge instead.
        if (-not $env:E2E_CHANNEL) { Invoke-Npm 'e2e' @('exec', '--', 'playwright', 'install', 'chromium') }
        Invoke-Npm 'e2e' @('test') # npm in e2e: 'test'
    }

    Invoke-Check 'Image scan' { # check: Image scan
        # A temporary folder for the exported images.
        $work = Join-Path ([IO.Path]::GetTempPath()) "northwind-scan-$PID"
        New-Item -ItemType Directory -Force $work | Out-Null # create the folder
        try { # whatever fails, the clean-up below still runs
            foreach ($service in 'backend', 'frontend') { # both images of the application
                # docker compose names a built image <project>-<service>; the normal project is named in docker-compose.yml.
                $project = if ($env:COMPOSE_PROJECT_NAME) { $env:COMPOSE_PROJECT_NAME } else { 'northwind-task-manager' }
                docker save "$project-$service" -o "$work\$service.tar" # export the image to a file
                if ($LASTEXITCODE -ne 0) { break } # stop at the first failing image
                # scan the exported image with Trivy
                docker run --rm -v "${work}:/img:ro" -v "$root\.trivyignore:/ignore/.trivyignore:ro" $trivy `
                    image --quiet --input "/img/$service.tar" --scanners vuln --severity 'HIGH,CRITICAL' `
                    --ignore-unfixed --ignorefile /ignore/.trivyignore --exit-code 1
                if ($LASTEXITCODE -ne 0) { break } # stop at the first failing image
            }
        }
        # The exported images are large: always delete them.
        finally { Remove-Item -Recurse -Force $work }
    }

    Write-Host "`nAll checks passed." -ForegroundColor Green # reached only when nothing failed
}
finally { # runs on success and on failure
    if ($FreshStack) { # only for a separate stack
        # Removes only the separate QA project (containers and its volumes), never the normal one.
        docker compose -p northwind-qa down -v
    }
    $env:COMPOSE_PROJECT_NAME = $previousProject # restore the caller's setting
}
