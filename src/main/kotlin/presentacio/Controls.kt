package presentacio

import dades.fitxers.Configuracio
import logica.Entrada
import java.awt.event.KeyEvent

/** Tradueix el nom d'una tecla de config.properties ("A", "LEFT"...) al codi AWT. */
fun codiTecla(nom: String): Int = when (nom.trim().uppercase()) {
    "LEFT" -> KeyEvent.VK_LEFT
    "RIGHT" -> KeyEvent.VK_RIGHT
    "UP" -> KeyEvent.VK_UP
    "DOWN" -> KeyEvent.VK_DOWN
    "SPACE" -> KeyEvent.VK_SPACE
    "ENTER" -> KeyEvent.VK_ENTER
    "SHIFT" -> KeyEvent.VK_SHIFT
    "CTRL", "CONTROL" -> KeyEvent.VK_CONTROL
    else -> if (nom.trim().length == 1) KeyEvent.getExtendedKeyCodeForChar(nom.trim()[0].code)
    else KeyEvent.VK_UNDEFINED
}

class Controls(c: Configuracio) {
    private val p1 = listOf(
        c.teclaEsquerra, c.teclaDreta, c.teclaSalt, c.teclaAtac, c.teclaHabilitat, c.teclaEsquivar
    ).map(::codiTecla)

    private val p2 = listOf(
        c.p2Esquerra, c.p2Dreta, c.p2Salt, c.p2Atac, c.p2Habilitat, c.p2Esquivar
    ).map(::codiTecla)

    private fun entrada(k: List<Int>, t: Set<Int>) = Entrada(
        esquerra = k[0] in t,
        dreta = k[1] in t,
        salt = k[2] in t,
        atac = k[3] in t,
        habilitat = k[4] in t,
        abaix = k[5] in t,
        esquivar = k[5] in t
    )

    fun jugador1(t: Set<Int>) = entrada(p1, t)
    fun jugador2(t: Set<Int>) = entrada(p2, t)
}
