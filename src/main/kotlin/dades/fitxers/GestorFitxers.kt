package dades.fitxers

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.getLastModifiedTime
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.nameWithoutExtension

class GestorFitxers(val arrel: Path) {

    val config: Path = arrel.resolve("config")
    val contingut: Path = arrel.resolve("contingut")
    val partides: Path = arrel.resolve("partides")
    val perfils: Path = arrel.resolve("perfils")
    val backup: Path = arrel.resolve("backup")
    val corruptes: Path = arrel.resolve("corruptes")

    /** CREAR: totes les carpetes necessàries (no falla si ja existeixen). */
    fun inicialitzar() {
        try {
            listOf(arrel, config, contingut, partides, perfils, backup, corruptes)
                .forEach { Files.createDirectories(it) }
        } catch (e: IOException) {
            throw ErrorFitxer.SenseAcces(arrel, e)
        }
    }

    /** COPIAR: còpia amb marca de temps a backup/. */
    fun ferBackup(fitxer: Path): Path? {
        if (!fitxer.exists()) return null
        val marca = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"))
        val desti = backup.resolve("${fitxer.nameWithoutExtension}-$marca.${fitxer.extension}")
        try {
            Files.copy(fitxer, desti, StandardCopyOption.REPLACE_EXISTING)
        } catch (e: IOException) {
            throw ErrorFitxer.SenseAcces(fitxer, e)
        }
        netejarBackups(fitxer.nameWithoutExtension, maxim = 5)
        return desti
    }

    /** MOURE: un fitxer il·legible es mou a corruptes/. */
    fun apartarCorrupte(fitxer: Path): Path {
        val desti = corruptes.resolve("${fitxer.fileName}.${System.currentTimeMillis()}")
        try {
            return Files.move(fitxer, desti)
        } catch (e: IOException) {
            throw ErrorFitxer.SenseAcces(fitxer, e)
        }
    }

    /** ELIMINAR: es conserven només les 'maxim' còpies més recents. */
    private fun netejarBackups(prefix: String, maxim: Int) {
        backup.listDirectoryEntries("$prefix-*")
            .sortedByDescending { it.getLastModifiedTime() }
            .drop(maxim)
            .forEach { Files.deleteIfExists(it) }
    }

    /** Restaura l'última còpia de backup/ cap a 'desti'. */
    fun restaurarUltimBackup(prefix: String, desti: Path): Boolean {
        val ultim = backup.listDirectoryEntries("$prefix-*")
            .maxByOrNull { it.getLastModifiedTime() } ?: return false
        Files.copy(ultim, desti, StandardCopyOption.REPLACE_EXISTING)
        return true
    }
}
