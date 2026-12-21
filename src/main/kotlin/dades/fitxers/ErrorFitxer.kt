package dades.fitxers

import java.nio.file.Path

sealed class ErrorFitxer(missatge: String, causa: Throwable? = null) : Exception(missatge, causa) {
    class NoExisteix(val ruta: Path) :
        ErrorFitxer("No existeix el fitxer: $ruta")

    class FormatIncorrecte(val ruta: Path, causa: Throwable) :
        ErrorFitxer("Format incorrecte a $ruta: ${causa.message}", causa)

    class SenseAcces(val ruta: Path, causa: Throwable) :
        ErrorFitxer("No es pot llegir/escriure $ruta: ${causa.message}", causa)

    class DadesInvalides(val ruta: Path, detall: String) :
        ErrorFitxer("Dades invàlides a $ruta: $detall")
}
