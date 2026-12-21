import dades.model.*
import logica.*
import kotlin.test.*

class JocTest {

    private val mapa = Mapa(
        1, "Test", 1280, 720,
        listOf(
            Plataforma(240.0, 520.0, 800.0, travessable = false),
            Plataforma(440.0, 380.0, 400.0, travessable = true)
        ),
        listOf(Posicio(400.0, 480.0), Posicio(880.0, 480.0))
    )
    private val gaddiel = Personatge(1, "Gaddiel", 5.2, 12.2, 70.0, 10, "Llançar llapis", 25, 15)
    private val marc = Personatge(2, "Marc", 6.5, 11.4, 65.0, 10, "Llançar cafè", 20, 14)
    private val dt = 1.0 / 60

    private fun nou() = Joc(mapa, gaddiel, marc)

    @Test
    fun `el lluitador cau i aterra a la plataforma`() {
        val j = nou()
        repeat(120) { j.actualitza(dt, Entrada(), Entrada()) }
        assertTrue(j.lluitadors[0].enTerra)
        assertEquals(520.0, j.lluitadors[0].y)
    }

    @Test
    fun `un atac basic a prop suma 10 per cent de dany al rival`() {
        val j = nou()
        val (a, b) = j.lluitadors
        a.x = 500.0; a.y = 520.0; a.cara = 1
        b.x = 520.0; b.y = 520.0
        j.actualitza(dt, Entrada(atac = true), Entrada())
        assertEquals(10.0, b.dany)
        assertEquals(10, a.danyCausat)
    }

    @Test
    fun `les habilitats llancen projectils amb 25 de dany per Gaddiel i 20 per Marc`() {
        val j = nou()
        val (a, b) = j.lluitadors
        a.x = 400.0; a.y = 520.0; a.cara = 1
        b.x = 600.0; b.y = 520.0; b.cara = -1

        j.actualitza(dt, Entrada(habilitat = true), Entrada(habilitat = true))
        assertEquals(2, j.projectils.size)
        assertEquals(25, j.projectils[0].dany)
        assertEquals(20, j.projectils[1].dany)
        assertEquals(15.0, a.cooldownHabilitat)
        assertEquals(14.0, b.cooldownHabilitat)
    }

    @Test
    fun `al minut 1 apareix un portatil i en agafar-lo duplica atac basic i escut durant 10s`() {
        val j = nou()
        val (a, b) = j.lluitadors
        a.x = 300.0; a.y = 520.0; a.enTerra = true
        b.x = 950.0; b.y = 520.0; b.enTerra = true

        // Avancem fins a 60 segons
        repeat(3605) { j.actualitza(dt, Entrada(), Entrada()) }
        val obj = j.objecteActiu
        assertNotNull(obj)

        // El portàtil es manté al mapa fins que un jugador el recull
        repeat(300) { j.actualitza(dt, Entrada(), Entrada()) }
        assertNotNull(j.objecteActiu)

        // El jugador 1 recull el portàtil
        a.x = obj.x
        a.y = obj.y
        j.actualitza(dt, Entrada(), Entrada())
        assertNull(j.objecteActiu)
        assertTrue(a.tempsBoost > 9.9)

        // Escut dura 0,60s (el doble de 0,30s)
        j.actualitza(dt, Entrada(esquivar = true), Entrada())
        assertTrue(a.tempsEsquiva > 0.55)

        // Esperem que passi la recuperació de l'esquiva i ataquem amb dany doble (20%)
        repeat(65) { j.actualitza(dt, Entrada(), Entrada()) }
        assertTrue(a.tempsBoost > 8.0)
        a.x = 500.0; a.y = 520.0; a.cara = 1
        b.x = 520.0; b.y = 520.0
        j.actualitza(dt, Entrada(atac = true), Entrada())
        assertEquals(20.0, b.dany)
    }

    @Test
    fun `sortir de l'escenari resta una vida i reinicia el dany`() {
        val j = nou()
        val a = j.lluitadors[0]
        a.dany = 90.0
        a.x = -1000.0
        j.actualitza(dt, Entrada(), Entrada())
        assertEquals(2, a.vides)
        assertEquals(0.0, a.dany)
        assertEquals(400.0, a.x)
    }

    @Test
    fun `sense vides acaba la partida i guanya el rival`() {
        val j = nou()
        val (a, b) = j.lluitadors
        a.vides = 1
        a.x = -1000.0
        j.actualitza(dt, Entrada(), Entrada())
        assertTrue(j.acabada)
        assertSame(b, j.guanyador)
    }

    @Test
    fun `la durada per defecte es de 5 minuts (300 segons)`() {
        val j = nou()
        assertEquals(300.0, j.tempsRestant)
    }

    @Test
    fun `si s'acaba el temps guanya qui te mes vides i si empaten qui ha fet mes dany`() {
        val j1 = Joc(mapa, gaddiel, marc, duradaMax = 0.01)
        j1.lluitadors[0].vides = 3
        j1.lluitadors[1].vides = 2
        j1.lluitadors[1].danyCausat = 100
        j1.actualitza(0.02, Entrada(), Entrada())
        assertTrue(j1.acabada)
        assertSame(j1.lluitadors[0], j1.guanyador)

        val j2 = Joc(mapa, gaddiel, marc, duradaMax = 0.01)
        j2.lluitadors[0].vides = 2
        j2.lluitadors[1].vides = 2
        j2.lluitadors[0].danyCausat = 45
        j2.lluitadors[1].danyCausat = 70
        j2.actualitza(0.02, Entrada(), Entrada())
        assertTrue(j2.acabada)
        assertSame(j2.lluitadors[1], j2.guanyador)

        val j3 = Joc(mapa, gaddiel, marc, duradaMax = 0.01)
        j3.lluitadors[0].vides = 2
        j3.lluitadors[1].vides = 2
        j3.lluitadors[0].danyCausat = 50
        j3.lluitadors[1].danyCausat = 50
        j3.actualitza(0.02, Entrada(), Entrada())
        assertTrue(j3.acabada)
        assertNull(j3.guanyador)
    }

    @Test
    fun `la partida resultant te dues participacions i un guanyador`() {
        val j = nou()
        j.lluitadors[1].vides = 1
        j.lluitadors[1].x = 5000.0
        j.actualitza(dt, Entrada(), Entrada())
        val p = j.aPartida(7, "2026-12-13T10:00:00")
        assertEquals(2, p.participacions.size)
        assertEquals(1, p.participacions.count { it.guanyador })
    }

    @Test
    fun `es pot travessar una plataforma flotant cap avall`() {
        val j = nou()
        val a = j.lluitadors[0]
        a.x = 600.0; a.y = 380.0; a.enTerra = true; a.plataformaActual = mapa.plataformes[1]
        j.actualitza(dt, Entrada(abaix = true), Entrada())
        repeat(60) { j.actualitza(dt, Entrada(), Entrada()) }
        assertEquals(520.0, a.y)
    }

    @Test
    fun `doble salt funciona a l'aire`() {
        val j = nou()
        repeat(120) { j.actualitza(dt, Entrada(), Entrada()) }
        val a = j.lluitadors[0]
        j.actualitza(dt, Entrada(salt = true), Entrada())
        j.actualitza(dt, Entrada(salt = false), Entrada())
        assertEquals(1, a.saltsRestants)
        j.actualitza(dt, Entrada(salt = true), Entrada())
        assertEquals(0, a.saltsRestants)
        assertTrue(a.vy < 0)
    }
}
