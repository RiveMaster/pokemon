$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot)
$inno = Join-Path ${env:ProgramFiles(x86)} 'Inno Setup 6\ISCC.exe'
if (!(Test-Path $inno)) { $inno = (Get-Command ISCC.exe).Source }
foreach ($dir in 'clases','entrada','imagen','dist') {
    $path = "build/$dir"
    if (Test-Path $path) { Remove-Item -Recurse -Force $path }
    New-Item -ItemType Directory -Force $path | Out-Null
}
$fuentes = Get-ChildItem src -Recurse -Filter '*.java' | ForEach-Object {
    '"' + $_.FullName.Replace('\','/') + '"'
}
[IO.File]::WriteAllLines("$PWD/build/fuentes.txt", [string[]]$fuentes, [Text.UTF8Encoding]::new($false))
javac --release 17 -encoding UTF-8 -d build/clases '@build/fuentes.txt'
if ($LASTEXITCODE) { throw 'Fallo de compilacion' }
jar --create --file build/entrada/juego.jar -C build/clases .
if ($LASTEXITCODE) { throw 'Fallo al crear el JAR' }
jpackage --type app-image --dest build/imagen --input build/entrada --name Pokemon --main-jar juego.jar --main-class Proyecto.Aventura --add-launcher Servidor=instalador/Servidor.properties --add-modules java.desktop,java.xml,java.logging,java.naming,java.net.http,jdk.crypto.ec,jdk.charsets,jdk.localedata --java-options '-Dfile.encoding=UTF-8'
if ($LASTEXITCODE) { throw 'Fallo al incluir Java' }
& $inno instalador/Windows.iss
if ($LASTEXITCODE) { throw 'Fallo al generar el instalador' }
