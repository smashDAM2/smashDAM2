package logica

import dades.model.*
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Estat dels controls d'un jugador en un fotograma. */
data class Entrada(
    val esquerra: Boolean = false,
    val dreta: Boolean = false,
    val salt: Boolean = false,
    val atac: Boolean = false,
    val habilitat: Boolean = false,
    val abaix: Boolean = false,
    val esquivar: Boolean = false
)

class Lluitador(val idJugador: Int, val personatge: Personatge, private val inici: Posicio) {
    // (x, y) = centre dels peus
    var x = inici.x
    var y = inici.y
    var vx = 0.0
    var vy = 0.0
    var enTerra = false
    var cara = 1                 // 1 = mira a la dreta, -1 = a l'esquerra
    var dany = 0.0               // percentatge de dany
    var vides = 3
    var danyCausat = 0

    // Temporitzadors d'acció i estat
    var cooldownAtac = 0.0
    var cooldownHabilitat = 0.0
    var tempsAtacant = 0.0       // animació i hitbox de cop bàsic
    var tempsBoost = 0.0         // temps restant de l'efecte del portàtil (10s)
    var atordit = 0.0            // hitstun després de rebre un cop
    var invulnerable = 0.0
    var tempsEsquiva = 0.0       // esquiva / escut actiu
    var cooldownEsquiva = 0.0
    var tempsTravessar = 0.0     // travessar plataformes flotants cap avall
    var tempsPlataformaRespawn = 0.0
    var tempsCopRebut = 0.0

    // Mobilitat avançada (doble salt + detecció de flancs de tecla)
    var saltsRestants = 2
    var saltAnterior = false
    var abaixAnterior = false
    var esquivarAnterior = false
    var atacAnterior = false
    var habilitatAnterior = false
    var plataformaActual: Plataforma? = null

    // Animació visual
    var animCaminar = 0.0
    var tempsSteam = 0.0

    fun reapareix() {
        x = inici.x
        y = min(inici.y, 240.0)
        vx = 0.0
        vy = 0.0
        dany = 0.0
        atordit = 0.0
        tempsBoost = 0.0
        tempsEsquiva = 0.0
        tempsTravessar = 0.0
        enTerra = false
        plataformaActual = null
        saltsRestants = 2
        invulnerable = 2.0
        tempsPlataformaRespawn = 2.0
    }

    companion object {
        const val AMPLADA = 40.0
        const val ALCADA = 60.0
    }
}

class Projectil(
    var x: Double,
    var y: Double,
    val vx: Double,
    var vy: Double = 0.0,
    val propietari: Lluitador,
    val dany: Int,
    val tipus: String = "llapis",
    var angle: Double = 0.0,
    var vida: Double = 2.5
)

/** Objecte aleatori (portàtil) que apareix cada minut sobre una plataforma. */
class ObjectePortatil(
    val x: Double,
    val y: Double,
    var tempsVida: Double = 0.0
)

class Particula(
    var x: Double,
    var y: Double,
    var vx: Double,
    var vy: Double,
    var vida: Double,
    val vidaMax: Double,
    val radi: Float,
    val colorHex: Long
)

class EfecteKO(
    val x: Double,
    val y: Double,
    val angle: Double,
    val colorHex: Long,
    var vida: Double = 0.60,
    val vidaMax: Double = 0.60
)

class IndicadorDany(
    var x: Double,
    var y: Double,
    val text: String,
    val colorHex: Long,
    var vida: Double = 0.80,
    val vidaMax: Double = 0.80
)

class Joc(
    val mapa: Mapa,
    p1: Personatge,
    p2: Personatge,
    private val duradaMax: Double = 300.0
) {
    companion object {
        const val GRAVETAT = 1800.0
        const val ESCALA_VELOCITAT = 62.0   // velocitat 5.0 -> 310 px/s
        const val ESCALA_SALT = 65.0        // forca_salt 12 -> 780 px/s
        const val MARGE_SORTIDA = 150.0
        const val ALCANCE_ATAC = 62.0
        const val INTERVAL_OBJECTE = 60.0      // surt al minut 1 (60s) i després cada 60s
        const val DURADA_BOOST_OBJECTE = 10.0  // l'efecte del portàtil dura 10 segons
        const val ESCUT_NORMAL = 0.30
        const val ESCUT_BOOST = 0.60
    }

    val lluitadors: List<Lluitador> = run {
        val ini = mapa.posicionsInicials
        val a = ini.getOrNull(0) ?: Posicio(mapa.amplada * 0.3, 0.0)
        val b = ini.getOrNull(1) ?: Posicio(mapa.amplada * 0.7, 0.0)
        listOf(Lluitador(1, p1, a), Lluitador(2, p2, b).also { it.cara = -1 })
    }

    val projectils = mutableListOf<Projectil>()
    val particules = mutableListOf<Particula>()
    val efectesKO = mutableListOf<EfecteKO>()
    val indicadors = mutableListOf<IndicadorDany>()

    var objecteActiu: ObjectePortatil? = null
        private set
    private var properSpawnObjecte = INTERVAL_OBJECTE

    var temps = 0.0
        private set
    var acabada = false
        private set
    var guanyador: Lluitador? = null
        private set
    var tempsTremolor = 0.0
        private set

    val tempsRestant: Double get() = max(0.0, duradaMax - temps)

    fun actualitza(dt: Double, e1: Entrada, e2: Entrada) {
        if (acabada) return
        temps += dt
        tempsTremolor = max(0.0, tempsTremolor - dt)
        objecteActiu?.let { it.tempsVida += dt }
        actualitzaEfectes(dt)

        if (temps >= properSpawnObjecte) {
            properSpawnObjecte += INTERVAL_OBJECTE
            spawnaObjectePortatil()
        }

        val entrades = listOf(e1, e2)
        for (i in 0..1) mou(lluitadors[i], entrades[i], dt)
        comprovaRecollidaObjecte()
        for (i in 0..1) accions(lluitadors[i], lluitadors[1 - i], entrades[i])
        moureProjectils(dt)
        comprovaSortides()
        if (!acabada && temps >= duradaMax) acabaPerTemps()
    }

    fun spawnaObjectePortatil(plataformaForcada: Plataforma? = null) {
        val plats = mapa.plataformes
        if (plats.isEmpty()) return
        val plat = plataformaForcada ?: plats[Random.nextInt(plats.size)]
        val marge = min(36.0, plat.amplada * 0.25)
        val minX = plat.x + marge
        val maxX = plat.x + plat.amplada - marge
        val sx = if (maxX > minX) Random.nextDouble(minX, maxX) else plat.x + plat.amplada / 2.0
        objecteActiu = ObjectePortatil(x = sx, y = plat.y)
        spawnaParticules(sx, plat.y - 16.0, 16, 0xFF38BDF8L, 170.0, 0.40, 4.5f)
        indicadors += IndicadorDany(sx, plat.y - 42.0, "PORTÀTIL!", 0xFF38BDF8L, 0.90, 0.90)
    }

    private fun comprovaRecollidaObjecte() {
        val obj = objecteActiu ?: return
        for (l in lluitadors) {
            val dinsX = abs(l.x - obj.x) <= (Lluitador.AMPLADA / 2.0 + 20.0)
            val dinsY = l.y >= obj.y - 44.0 && (l.y - Lluitador.ALCADA) <= obj.y + 8.0
            if (dinsX && dinsY) {
                objecteActiu = null
                l.tempsBoost = DURADA_BOOST_OBJECTE
                val esGaddiel = l.personatge.id == 1 || l.personatge.nom.equals("Gaddiel", ignoreCase = true)
                val colorAura = if (esGaddiel) 0xFF3B82F6L else 0xFFEF4444L
                spawnaParticules(obj.x, obj.y - 18.0, 22, colorAura, 230.0, 0.45, 5.2f)
                spawnaParticules(obj.x, obj.y - 18.0, 12, 0xFFFACC15L, 190.0, 0.38, 4.0f)
                indicadors += IndicadorDany(l.x, l.y - Lluitador.ALCADA - 18.0, "PORTÀTIL x2!", colorAura, 1.0, 1.0)
                break
            }
        }
    }

    private fun actualitzaEfectes(dt: Double) {
        val itP = particules.iterator()
        while (itP.hasNext()) {
            val p = itP.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy += 260.0 * dt
            p.vida -= dt
            if (p.vida <= 0.0) itP.remove()
        }

        val itK = efectesKO.iterator()
        while (itK.hasNext()) {
            val k = itK.next()
            k.vida -= dt
            if (k.vida <= 0.0) itK.remove()
        }

        val itI = indicadors.iterator()
        while (itI.hasNext()) {
            val ind = itI.next()
            ind.y -= 48.0 * dt
            ind.vida -= dt
            if (ind.vida <= 0.0) itI.remove()
        }
    }

    private fun mou(l: Lluitador, e: Entrada, dt: Double) {
        l.cooldownAtac = max(0.0, l.cooldownAtac - dt)
        l.cooldownHabilitat = max(0.0, l.cooldownHabilitat - dt)
        l.tempsAtacant = max(0.0, l.tempsAtacant - dt)
        l.tempsBoost = max(0.0, l.tempsBoost - dt)
        l.atordit = max(0.0, l.atordit - dt)
        l.invulnerable = max(0.0, l.invulnerable - dt)
        l.tempsEsquiva = max(0.0, l.tempsEsquiva - dt)
        l.cooldownEsquiva = max(0.0, l.cooldownEsquiva - dt)
        l.tempsTravessar = max(0.0, l.tempsTravessar - dt)
        l.tempsPlataformaRespawn = max(0.0, l.tempsPlataformaRespawn - dt)
        l.tempsCopRebut = max(0.0, l.tempsCopRebut - dt)

        // Espurnes d'aura mentre el portàtil està actiu
        if (l.tempsBoost > 0.0 && Random.nextDouble() < 0.45) {
            val esGaddiel = l.personatge.id == 1 || l.personatge.nom.equals("Gaddiel", ignoreCase = true)
            val colorAura = if (esGaddiel) 0xFF38BDF8L else 0xFFEF4444L
            spawnaParticules(
                l.x + Random.nextDouble(-18.0, 18.0),
                l.y - Random.nextDouble(6.0, 56.0),
                1,
                colorAura,
                55.0,
                0.32,
                3.4f
            )
        }

        val saltPremut = e.salt && !l.saltAnterior
        val abaixPremut = e.abaix && !l.abaixAnterior
        val esquivarPremut = e.esquivar && !l.esquivarAnterior
        l.saltAnterior = e.salt
        l.abaixAnterior = e.abaix
        l.esquivarAnterior = e.esquivar

        // Si el jugador es mou o ataca, abandona la plataforma temporal de reaparició
        if (l.tempsPlataformaRespawn > 0 && (e.esquerra || e.dreta || e.salt || e.atac || e.habilitat || e.abaix)) {
            l.tempsPlataformaRespawn = 0.0
        }

        if (l.atordit > 0) {
            l.vx -= l.vx * minOf(1.0, 2.5 * dt) // fregament mentre vola
        } else if (l.tempsEsquiva > 0) {
            l.vx -= l.vx * minOf(1.0, 4.5 * dt)
        } else {
            // Travessar plataforma flotant cap avall
            val potTravessar = l.enTerra && (l.plataformaActual?.travessable == true)
            if (potTravessar && abaixPremut) {
                l.tempsTravessar = 0.24
                l.enTerra = false
                l.plataformaActual = null
                l.y += 4.0
                spawnaParticules(l.x, l.y, 5, 0xFF90CAF9L, 90.0, 0.25, 3.5f)
            } else if (esquivarPremut && l.cooldownEsquiva <= 0.0) {
                // Esquiva / escut (0,30s normal, 0,60s amb l'efecte del portàtil)
                val duradaEscut = if (l.tempsBoost > 0.0) ESCUT_BOOST else ESCUT_NORMAL
                l.tempsEsquiva = duradaEscut
                l.cooldownEsquiva = max(1.05, duradaEscut + 0.45)
                l.invulnerable = max(l.invulnerable, duradaEscut)
                val dirEsquiva = when {
                    e.esquerra && !e.dreta -> -1
                    e.dreta && !e.esquerra -> 1
                    else -> 0
                }
                l.vx = dirEsquiva * 460.0
                if (!l.enTerra && dirEsquiva != 0) l.vy = -120.0
                spawnaParticules(l.x, l.y - 30.0, 10, 0xFF80DEEAL, 150.0, 0.32, 4.5f)
                val textEscut = if (l.tempsBoost > 0.0) "ESCUT x2!" else "ESQUIVA!"
                indicadors += IndicadorDany(l.x, l.y - 68.0, textEscut, 0xFF80DEEAL, 0.55, 0.55)
            } else {
                val vel = l.personatge.velocitat * ESCALA_VELOCITAT
                l.vx = when {
                    e.esquerra && !e.dreta -> -vel
                    e.dreta && !e.esquerra -> vel
                    else -> 0.0
                }
                if (l.vx < 0) l.cara = -1 else if (l.vx > 0) l.cara = 1

                if (l.enTerra && abs(l.vx) > 5.0) {
                    l.animCaminar += dt * (abs(l.vx) / 28.0)
                } else {
                    l.animCaminar = 0.0
                }

                // Salt i doble salt
                if (saltPremut) {
                    if (l.enTerra) {
                        l.vy = -l.personatge.forcaSalt * ESCALA_SALT
                        l.enTerra = false
                        l.plataformaActual = null
                        l.saltsRestants = 1
                        spawnaParticules(l.x, l.y, 6, 0xFFE2E8F0L, 110.0, 0.28, 3.8f)
                    } else if (l.saltsRestants > 0) {
                        l.vy = -l.personatge.forcaSalt * ESCALA_SALT * 0.92
                        l.saltsRestants--
                        // Anell d'aire del doble salt
                        spawnaAnellSalt(l.x, l.y)
                    }
                }
            }
        }

        // Si està sobre la plataforma temporal de reaparició, no cau fins que es mogui o s'esgoti
        if (l.tempsPlataformaRespawn > 0.0) {
            l.vy = 0.0
            l.enTerra = true
            l.saltsRestants = 2
            return
        }

        l.vy += GRAVETAT * dt
        val yAntiga = l.y
        l.x += l.vx * dt
        l.y += l.vy * dt

        // Col·lisió amb plataformes (només per dalt; les flotants es poden travessar cap avall)
        val estavaEnTerra = l.enTerra
        l.enTerra = false
        l.plataformaActual = null
        if (l.vy >= 0) {
            for (p in mapa.plataformes) {
                if (p.travessable && l.tempsTravessar > 0.0) continue
                val dinsX = l.x >= p.x - Lluitador.AMPLADA / 2 && l.x <= p.x + p.amplada + Lluitador.AMPLADA / 2
                if (dinsX && yAntiga <= p.y && l.y >= p.y) {
                    l.y = p.y
                    l.vy = 0.0
                    l.enTerra = true
                    l.plataformaActual = p
                    l.saltsRestants = 2
                    if (!estavaEnTerra) {
                        spawnaParticules(l.x, l.y, 5, 0xFFCBD5E1L, 95.0, 0.22, 3.2f)
                    }
                    break
                }
            }
        }
    }

    private fun accions(l: Lluitador, rival: Lluitador, e: Entrada) {
        val atacPremut = e.atac && !l.atacAnterior
        val habPremuda = e.habilitat && !l.habilitatAnterior
        l.atacAnterior = e.atac
        l.habilitatAnterior = e.habilitat

        if (l.atordit > 0 || l.tempsEsquiva > 0) return

        if (atacPremut && l.cooldownAtac <= 0) {
            l.cooldownAtac = 0.40
            l.tempsAtacant = 0.18
            val x0 = if (l.cara > 0) l.x + Lluitador.AMPLADA / 2 else l.x - Lluitador.AMPLADA / 2 - ALCANCE_ATAC
            val x1 = x0 + ALCANCE_ATAC
            if (solapa(x0, x1, l.y - Lluitador.ALCADA - 6.0, l.y + 4.0, rival)) {
                val danyAtacActual = if (l.tempsBoost > 0.0) l.personatge.danyAtac * 2 else l.personatge.danyAtac
                colpeja(rival, l, danyAtacActual, l.cara)
            }
        }

        if (habPremuda && l.cooldownHabilitat <= 0) {
            l.cooldownHabilitat = l.personatge.cooldownHabilitat.toDouble()
            val esMarc = l.personatge.id == 2 || l.personatge.nom.equals("Marc", ignoreCase = true)
            val tipusProjectil = if (esMarc) "cafe" else "llapis"
            val colorSpawn = if (esMarc) 0xFFFB923CL else 0xFF38BDF8L
            projectils += Projectil(
                x = l.x + l.cara * 32.0,
                y = l.y - Lluitador.ALCADA * 0.58,
                vx = l.cara * 760.0,
                vy = -30.0,
                propietari = l,
                dany = l.personatge.danyHabilitat,
                tipus = tipusProjectil
            )
            spawnaParticules(l.x + l.cara * 26.0, l.y - 36.0, 8, colorSpawn, 140.0, 0.25, 4.0f)
        }
    }

    private fun solapa(x0: Double, x1: Double, yDalt: Double, yBaix: Double, r: Lluitador): Boolean =
        x0 < r.x + Lluitador.AMPLADA / 2 && x1 > r.x - Lluitador.AMPLADA / 2 &&
            yDalt < r.y && yBaix > r.y - Lluitador.ALCADA

    private fun colpeja(v: Lluitador, a: Lluitador, dany: Int, dir: Int, multKb: Double = 1.0) {
        if (v.invulnerable > 0) return
        v.dany += dany
        a.danyCausat += dany
        v.tempsCopRebut = 0.24
        // Com més dany acumulat, més lluny surt projectat; els personatges pesats volen menys.
        val kb = (270 + v.dany * 7.4) * (70.0 / v.personatge.pes) * multKb
        v.vx = dir * kb
        v.vy = -kb * 0.56
        v.enTerra = false
        v.plataformaActual = null
        v.atordit = 0.26
        v.invulnerable = 0.20
        tempsTremolor = max(tempsTremolor, min(0.22, 0.06 + v.dany * 0.0012))

        val colorImpacte = if (a.idJugador == 1) 0xFF38BDF8L else 0xFFFF7043L
        spawnaParticules(v.x, v.y - Lluitador.ALCADA * 0.55, 14, colorImpacte, 260.0, 0.35, 5.2f)
        indicadors += IndicadorDany(v.x, v.y - Lluitador.ALCADA - 12.0, "+$dany%", colorImpacte)
    }

    private fun moureProjectils(dt: Double) {
        val it = projectils.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.angle += 16.0 * dt
            p.vida -= dt

            // Estela del projectil
            if (Random.nextDouble() < 0.65) {
                val colorEstela = if (p.tipus == "cafe") 0xFFFDBA74L else 0xFF7DD3FCL
                spawnaParticules(p.x, p.y, 1, colorEstela, 45.0, 0.20, 3.0f)
            }

            val rival = if (p.propietari === lluitadors[0]) lluitadors[1] else lluitadors[0]
            val tocat = p.x >= rival.x - Lluitador.AMPLADA / 2 - 8.0 &&
                p.x <= rival.x + Lluitador.AMPLADA / 2 + 8.0 &&
                p.y >= rival.y - Lluitador.ALCADA && p.y <= rival.y
            if (tocat) {
                colpeja(rival, p.propietari, p.dany, if (p.vx > 0) 1 else -1)
                spawnaParticules(p.x, p.y, 16, 0xFFFACC15L, 240.0, 0.32, 4.5f)
                it.remove()
            } else if (p.vida <= 0.0 || p.x < -80 || p.x > mapa.amplada + 80 || p.y > mapa.alcada + 80) {
                it.remove()
            }
        }
    }

    private fun comprovaSortides() {
        for (l in lluitadors) {
            val fora = l.x < -MARGE_SORTIDA || l.x > mapa.amplada + MARGE_SORTIDA ||
                l.y > mapa.alcada + MARGE_SORTIDA || l.y < -MARGE_SORTIDA * 2.5
            if (fora) {
                // Efecte visual KO a la vora de la pantalla on ha sortit
                val kx = l.x.coerceIn(30.0, mapa.amplada - 30.0)
                val ky = l.y.coerceIn(30.0, mapa.alcada - 30.0)
                val angle = atan2(mapa.alcada / 2.0 - ky, mapa.amplada / 2.0 - kx)
                val colorKO = if (l.idJugador == 1) 0xFF3F8CFFL else 0xFFFF5252L
                efectesKO += EfecteKO(kx, ky, angle, colorKO)
                spawnaParticules(kx, ky, 26, colorKO, 360.0, 0.50, 6.5f)
                tempsTremolor = 0.28

                l.vides--
                if (l.vides <= 0) {
                    acabada = true
                    guanyador = lluitadors.first { it !== l }
                    return
                }
                l.reapareix()
            }
        }
    }

    private fun acabaPerTemps() {
        acabada = true
        val (a, b) = lluitadors
        guanyador = when {
            a.vides != b.vides -> if (a.vides > b.vides) a else b
            a.danyCausat != b.danyCausat -> if (a.danyCausat > b.danyCausat) a else b
            else -> null // empat
        }
    }

    private fun spawnaParticules(x: Double, y: Double, quantitat: Int, colorHex: Long, velocitatMax: Double, vida: Double, radi: Float) {
        repeat(quantitat) {
            val ang = Random.nextDouble(0.0, Math.PI * 2.0)
            val spd = Random.nextDouble(velocitatMax * 0.25, velocitatMax)
            particules += Particula(
                x = x,
                y = y,
                vx = cos(ang) * spd,
                vy = sin(ang) * spd - 40.0,
                vida = vida * Random.nextDouble(0.7, 1.15),
                vidaMax = vida,
                radi = radi,
                colorHex = colorHex
            )
        }
    }

    private fun spawnaAnellSalt(x: Double, y: Double) {
        for (i in 0 until 14) {
            val ang = (Math.PI * 2.0 / 14.0) * i
            particules += Particula(
                x = x + cos(ang) * 14.0,
                y = y + sin(ang) * 4.0,
                vx = cos(ang) * 140.0,
                vy = sin(ang) * 35.0,
                vida = 0.28,
                vidaMax = 0.28,
                radi = 4.0f,
                colorHex = 0xFFE0F2FEL
            )
        }
    }

    fun aPartida(id: Int, data: String): Partida = Partida(
        id = id,
        data = data,
        idMapa = mapa.id,
        duradaSegons = temps.toInt(),
        participacions = lluitadors.map {
            Participacio(it.idJugador, it.personatge.id, it.vides, it.danyCausat, it === guanyador)
        }
    )
}
