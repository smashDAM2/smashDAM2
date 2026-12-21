package dades.fitxers

import java.io.RandomAccessFile
import java.nio.file.Path

data class Perfil(val id: Int, val nom: String, val punts: Int, val victories: Int, val derrotes: Int)

/**
 * Perfils en un fitxer binari amb registres de MIDA FIXA (48 bytes):
 * id(4) + nom(16 chars * 2 bytes) + punts(4) + victòries(4) + derrotes(4).
 * Això permet fer seek() directe: el registre n comença a (n-1) * 48.
 */
class PerfilsAleatori(private val ruta: Path) {

    companion object {
        const val LONG_NOM = 16
        const val MIDA_REGISTRE = 4 + LONG_NOM * 2 + 4 + 4 + 4 // 48 bytes
    }

    private fun escriureRegistre(f: RandomAccessFile, p: Perfil) {
        f.writeInt(p.id)
        p.nom.take(LONG_NOM).padEnd(LONG_NOM, ' ').forEach { f.writeChar(it.code) }
        f.writeInt(p.punts)
        f.writeInt(p.victories)
        f.writeInt(p.derrotes)
    }

    private fun llegirRegistre(f: RandomAccessFile): Perfil {
        val id = f.readInt()
        val nom = buildString { repeat(LONG_NOM) { append(f.readChar()) } }.trimEnd()
        return Perfil(id, nom, f.readInt(), f.readInt(), f.readInt())
    }

    fun escriureTots(perfils: List<Perfil>) {
        try {
            RandomAccessFile(ruta.toFile(), "rw").use { f ->
                f.setLength(0)
                perfils.forEach { escriureRegistre(f, it) }
            }
        } catch (e: java.io.IOException) {
            throw ErrorFitxer.SenseAcces(ruta, e)
        }
    }

    /** SEQÜENCIAL: recorre registre a registre fins trobar l'id. Cost O(n). */
    fun cercarSequencial(id: Int): Perfil? =
        RandomAccessFile(ruta.toFile(), "r").use { f ->
            while (f.filePointer < f.length()) {
                val p = llegirRegistre(f)
                if (p.id == id) return p
            }
            null
        }

    /** ALEATORI: salta directament al registre (els ids són 1..n). Cost O(1). */
    fun llegirAleatori(id: Int): Perfil? =
        RandomAccessFile(ruta.toFile(), "r").use { f ->
            val pos = (id - 1).toLong() * MIDA_REGISTRE
            if (id < 1 || pos >= f.length()) return null
            f.seek(pos)
            llegirRegistre(f)
        }

    /** ALEATORI: modifica només els 4 bytes de 'punts', sense reescriure res més. */
    fun sumarPunts(id: Int, punts: Int): Boolean =
        RandomAccessFile(ruta.toFile(), "rw").use { f ->
            val pos = (id - 1).toLong() * MIDA_REGISTRE
            if (id < 1 || pos >= f.length()) return false
            val posPunts = pos + 4 + LONG_NOM * 2
            f.seek(posPunts)
            val actual = f.readInt()
            f.seek(posPunts)
            f.writeInt(actual + punts)
            true
        }

    /** ALEATORI: llegeix un registre, el modifica i el reescriu al mateix lloc. */
    fun registrarResultat(id: Int, guanya: Boolean, puntsGuanyats: Int): Boolean =
        RandomAccessFile(ruta.toFile(), "rw").use { f ->
            val pos = (id - 1).toLong() * MIDA_REGISTRE
            if (id < 1 || pos >= f.length()) return false
            f.seek(pos)
            val p = llegirRegistre(f)
            val nou = if (guanya)
                p.copy(punts = p.punts + puntsGuanyats, victories = p.victories + 1)
            else
                p.copy(derrotes = p.derrotes + 1)
            f.seek(pos)
            escriureRegistre(f, nou)
            true
        }
}
