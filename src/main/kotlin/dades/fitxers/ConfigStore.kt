package dades.fitxers

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

/**
 * Tecles: una lletra/xifra ("A") o un nom especial: LEFT, RIGHT, UP, DOWN, SPACE, ENTER, SHIFT, CTRL.
 */
data class Configuracio(
    val volum: Int = 70,
    // Jugador 1
    val teclaEsquerra: String = "A",
    val teclaDreta: String = "D",
    val teclaSalt: String = "W",
    val teclaAtac: String = "F",
    val teclaHabilitat: String = "G",
    val teclaEsquivar: String = "S",
    // Jugador 2
    val p2Esquerra: String = "LEFT",
    val p2Dreta: String = "RIGHT",
    val p2Salt: String = "UP",
    val p2Atac: String = "K",
    val p2Habilitat: String = "L",
    val p2Esquivar: String = "DOWN"
)

class ConfigStore(private val ruta: Path) {

    fun carregar(): Configuracio {
        if (!Files.exists(ruta)) throw ErrorFitxer.NoExisteix(ruta)
        val p = Properties()
        try {
            Files.newBufferedReader(ruta).use { p.load(it) }
        } catch (e: IOException) {
            throw ErrorFitxer.SenseAcces(ruta, e)
        }
        val d = Configuracio()
        val volum = p.getProperty("volum")?.trim()?.toIntOrNull()
            ?: throw ErrorFitxer.DadesInvalides(ruta, "el volum ha de ser un número")
        if (volum !in 0..100)
            throw ErrorFitxer.DadesInvalides(ruta, "el volum ha d'estar entre 0 i 100")
        return Configuracio(
            volum = volum,
            teclaEsquerra = p.getProperty("tecla.esquerra", d.teclaEsquerra),
            teclaDreta = p.getProperty("tecla.dreta", d.teclaDreta),
            teclaSalt = p.getProperty("tecla.salt", d.teclaSalt),
            teclaAtac = p.getProperty("tecla.atac", d.teclaAtac),
            teclaHabilitat = p.getProperty("tecla.habilitat", d.teclaHabilitat),
            teclaEsquivar = p.getProperty("tecla.esquivar", d.teclaEsquivar),
            p2Esquerra = p.getProperty("p2.tecla.esquerra", d.p2Esquerra),
            p2Dreta = p.getProperty("p2.tecla.dreta", d.p2Dreta),
            p2Salt = p.getProperty("p2.tecla.salt", d.p2Salt),
            p2Atac = p.getProperty("p2.tecla.atac", d.p2Atac),
            p2Habilitat = p.getProperty("p2.tecla.habilitat", d.p2Habilitat),
            p2Esquivar = p.getProperty("p2.tecla.esquivar", d.p2Esquivar)
        )
    }

    fun desar(c: Configuracio) {
        val p = Properties().apply {
            setProperty("volum", c.volum.toString())
            setProperty("tecla.esquerra", c.teclaEsquerra)
            setProperty("tecla.dreta", c.teclaDreta)
            setProperty("tecla.salt", c.teclaSalt)
            setProperty("tecla.atac", c.teclaAtac)
            setProperty("tecla.habilitat", c.teclaHabilitat)
            setProperty("tecla.esquivar", c.teclaEsquivar)
            setProperty("p2.tecla.esquerra", c.p2Esquerra)
            setProperty("p2.tecla.dreta", c.p2Dreta)
            setProperty("p2.tecla.salt", c.p2Salt)
            setProperty("p2.tecla.atac", c.p2Atac)
            setProperty("p2.tecla.habilitat", c.p2Habilitat)
            setProperty("p2.tecla.esquivar", c.p2Esquivar)
        }
        try {
            Files.createDirectories(ruta.toAbsolutePath().parent)
            Files.newBufferedWriter(ruta).use { p.store(it, "Super Smash DAM - configuracio") }
        } catch (e: IOException) {
            throw ErrorFitxer.SenseAcces(ruta, e)
        }
    }
}
