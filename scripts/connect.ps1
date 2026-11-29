$ErrorActionPreference = 'Stop'
$python = Get-Command python, python3 -CommandType Application -ErrorAction SilentlyContinue |
    Select-Object -First 1
if (-not $python) { throw 'Python 3.9 or later must be on PATH.' }
& $python.Source (Join-Path $PSScriptRoot 'tezvizard.py') connect @args
exit $LASTEXITCODE
