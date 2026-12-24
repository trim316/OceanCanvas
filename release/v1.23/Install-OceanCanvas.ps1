# Run from the extracted release on a stopped Fabric 26.4.1 instance.
[CmdletBinding(SupportsShouldProcess)]
param(
    [Parameter(Mandatory)][string]$Instance,
    [ValidateRange(32,20000)][int]$Width = 4000,
    [ValidateSet('Parallel','Ordered')][string]$Profile = 'Parallel',
    [switch]$ClientOnly
)
$ErrorActionPreference = 'Stop'
if ($Width % 2) { throw 'Width must be even.' }
Add-Type -AssemblyName System.IO.Compression.FileSystem
$folder = Get-Item -LiteralPath $Instance
if (!$folder.PSIsContainer -or $folder.PSProvider.Name -ne 'FileSystem') { throw 'Select the instance folder.' }
$mods = Join-Path $folder.FullName 'mods'
if (!(Test-Path -LiteralPath $mods -PathType Container)) { throw 'Install Fabric and Fabric API in this instance first.' }
$name = 'oceancanvas-26.4.1-v253.125.77.0.jar'
$source = Join-Path $PSScriptRoot $name
$expected = 'ba98fd28580e592a6ddf82d728845e9418c1af1b220333922ff15ac819be53a7'
if ((Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash -ne $expected) { throw 'Release JAR checksum mismatch.' }
$api = 0
$installed = 0
foreach ($file in Get-ChildItem -LiteralPath $mods -File -Filter '*.jar' -Force) {
    $zip = [IO.Compression.ZipFile]::OpenRead($file.FullName)
    try {
        $entry = $zip.GetEntry('fabric.mod.json')
        if (!$entry) { continue }
        $reader = [IO.StreamReader]::new($entry.Open())
        try { $meta = $reader.ReadToEnd() | ConvertFrom-Json } finally { $reader.Dispose() }
    } finally { $zip.Dispose() }
    if ($meta.id -eq 'fabric-api') {
        if ($meta.version -ne '0.170.0+26.4.1') { throw "Expected the tested Fabric API 0.170.0+26.4.1. Found $($meta.version)." }
        $api++
    }
    if ($meta.id -eq 'oceancanvas' -or $meta.id -eq 'oceancanvas-core') {
        if ((Get-FileHash -LiteralPath $file.FullName).Hash -ne $expected) { throw "Conflicting OceanCanvas JAR $($file.Name). Move it outside mods before retrying." }
        $installed++
    }
}
if ($api -ne 1) { throw 'Expected one Fabric API 0.170.0+26.4.1 JAR in mods.' }
if ($installed -gt 1) { throw 'Multiple OceanCanvas JARs found.' }
$target = Join-Path $mods $name
if (!$installed -and $PSCmdlet.ShouldProcess($target,'Install verified OceanCanvas JAR')) {
    [IO.File]::Copy($source, $target, $false)
    if ((Get-FileHash -LiteralPath $target).Hash -ne $expected) { throw 'Copy verification failed.' }
    Write-Output "Installed $target"
} elseif ($installed) { Write-Output 'Matching OceanCanvas JAR already installed.' }
if (!$ClientOnly) {
    $options = "-Doceancanvas.newSize=$Width -Doceancanvas.profile=overnight -Doceancanvas.vegetation=true"
    if ($Profile -eq 'Ordered') { $options = "-Dmax.bg.threads=1 $options" }
    Write-Output 'Set the following JVM arguments in this instance. Keep the original width when reopening an existing native save.'
    Write-Output $options
}
