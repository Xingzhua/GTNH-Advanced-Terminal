param([Parameter(Mandatory=$true)][string]$Pack, [string]$Jdk8Home = $env:JDK8_HOME, [switch]$ApiOnly)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$Pack = (Resolve-Path -LiteralPath $Pack).Path
$libraries = Join-Path (Split-Path (Split-Path $Pack)) 'libraries'
$files = Get-ChildItem $libraries -Recurse -Filter '*.jar'
$tools = ($files | Where-Object Name -Match '^(asm(-commons)?-9.9.1|lzma-0.0.1)\.jar$').FullName -join ';'
$forge = ($files | Where-Object Name -EQ 'forge-1.12.2-14.23.5.2860.jar').FullName
$api = 'build/compile-only.jar'
New-Item -Force -Type Directory build,dist | Out-Null
if (!(Test-Path $api) -or (Get-Item tools/CompileApi.java).LastWriteTime -gt (Get-Item $api).LastWriteTime) {
    java -cp $tools tools/CompileApi.java "$Pack\GTQT.jar" $forge $api
    if ($LASTEXITCODE) { throw 'Cannot create compile API' }
}
if ($ApiOnly) { return }
$deps = ($files | Where-Object Name -Match '^(guava-21.0|fastutil-7.1.0|log4j-api-2.8.1|netty-all-4.1.9.Final|jsr305-3.0.2|commons-lang3-3.5|gson-2.8.0|authlib-1.5.25|lwjgl-2.9.4-nightly-20150209|vecmath-1.5.2|commons-io-2.5)\.jar$').FullName
$mods = (Get-ChildItem "$Pack\mods" -Filter '*.jar' | Where-Object Name -Match '^(gregtech-Meow|ae2-uel-|modularui-|CodeChickenLib-|EnderCore-|gtqtcore-|Baubles-)').FullName
$classpath = (@($api) + $mods + $deps) -join ';'
$classes = 'build/classes-' + [Guid]::NewGuid().ToString('N')
$sources = (Get-ChildItem src -Recurse -Filter '*.java').FullName
New-Item -Type Directory $classes | Out-Null
if (!$Jdk8Home) { throw 'Set JDK8_HOME or pass -Jdk8Home with the path to a JDK 8 installation.' }
$javac = Join-Path $Jdk8Home 'bin\javac.exe'
if (!(Test-Path -LiteralPath $javac)) { throw 'JDK 8 javac.exe was not found.' }
& $javac '-J-Duser.language=en' -proc:none -encoding UTF-8 -cp $classpath -d $classes $sources
if ($LASTEXITCODE) { throw 'Compilation failed' }
Add-Type -AssemblyName System.IO.Compression,System.IO.Compression.FileSystem
if (!(Test-Path resources/LICENSE)) { throw 'The source checkout must include the resources directory and license files.' }
$texture = 'resources/assets/gtmadvancedterminal/textures/items/advanced_terminal.png'
if (!(Test-Path $texture) -or !(Test-Path resources/TianGongRuler-LICENSE.txt) -or (Test-Path "$texture.mcmeta")) {
    throw 'Expected the static Tian Gong Ruler texture and its license from the source archive.'
}
foreach ($domain in 'gregtech','gtmadvancedterminal') {
    $model = Get-Content -Raw -LiteralPath "resources/assets/$domain/models/item/metaitems/advanced_terminal.json" | ConvertFrom-Json
    if ($model.textures.layer0 -ne 'gtmadvancedterminal:items/advanced_terminal') { throw "Invalid terminal texture in $domain model" }
}
$name = 'gtmadvancedterminal-1.1.0-gtqt-test2-1.12.2'
$jar = Join-Path (Split-Path $javac) 'jar.exe'
& $jar cf "dist/$name.jar" -C $classes . -C resources .
if ($LASTEXITCODE) { throw 'Packaging failed' }
$source = [IO.File]::Create("$PSScriptRoot\dist\$name-sources.zip")
try {
    $archive = New-Object IO.Compression.ZipArchive($source, [IO.Compression.ZipArchiveMode]::Create)
    try {
        $sourceFiles = @(Get-ChildItem -LiteralPath src,tools,resources -Recurse -File) + @(Get-Item -LiteralPath README.md,build.ps1)
        foreach ($file in $sourceFiles) {
            $relative = $file.FullName.Substring($PSScriptRoot.Length + 1).Replace('\','/')
            [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, $file.FullName, $relative) | Out-Null
        }
    } finally { $archive.Dispose() }
} finally { $source.Dispose() }
Get-FileHash "dist/$name.jar" | Format-List
