$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot)
javac --release 17 -encoding UTF-8 -cp build/clases -d build/clases tests/PantallasSmokeTest.java
if ($LASTEXITCODE) { throw 'Fallo al compilar la prueba de pantallas' }
$ui = Start-Process java -ArgumentList '-ea -Djava.awt.headless=false -cp build/clases Proyecto.PantallasSmokeTest' -PassThru -NoNewWindow
if (!$ui.WaitForExit(60000)) { $ui.Kill(); throw 'La navegacion no respondio' }
if ($ui.ExitCode) { throw 'Fallo al cambiar de pantalla' }

foreach ($tipo in 'servidor','juego','ambos') {
    $dir = Join-Path $env:TEMP ("Prueba Pokemon " + [guid]::NewGuid())
    $argsSetup = "/VERYSILENT /SUPPRESSMSGBOXES /NORESTART /NOCANCEL /NOICONS /TASKS= /TYPE=$tipo /DIR=`"$dir`" /LOG=`"$dir.log`""
    $resultado = Start-Process build/dist/Instalar-Pokemon.exe -ArgumentList $argsSetup -Wait -PassThru
    if ($resultado.ExitCode) { Get-Content "$dir.log" -Tail 30; throw "No se pudo instalar $tipo" }
    try {
        foreach ($archivo in 'Servidor.exe','app/Servidor.cfg','Configuracion.ini') {
            if ((Test-Path "$dir/$archivo") -ne ($tipo -ne 'juego')) { throw "$tipo - $archivo" }
        }
        foreach ($archivo in 'Pokemon.exe','app/Pokemon.cfg','Tiles','Tiles/Pokemon/Reserva.png','Tiles/Musica/Ruta.wav','Tiles/Musica/Duelo.wav','data/studio/pokemon.json') {
            if ((Test-Path "$dir/$archivo") -ne ($tipo -ne 'servidor')) { throw "$tipo - $archivo" }
        }
        if (!(Test-Path "$dir/runtime/bin/server/jvm.dll")) { throw 'Falta el runtime' }
        if ($tipo -ne 'juego') {
            $prueba = Start-Process "$dir/Servidor.exe" -WorkingDirectory $dir -ArgumentList '--prueba' -PassThru
            if (!$prueba.WaitForExit(30000)) { $prueba.Kill(); throw 'Tiempo agotado' }
            if ($prueba.ExitCode) { throw 'Servidor.exe no pudo iniciar' }
        }
    } finally {
        Start-Process "$dir/unins000.exe" -ArgumentList '/VERYSILENT /NORESTART' -Wait
    }
}
