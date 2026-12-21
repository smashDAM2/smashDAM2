package presentacio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dades.fitxers.ErrorFitxer
import dades.model.Mapa
import dades.model.Personatge
import dades.model.Plataforma
import logica.Joc
import logica.Lluitador
import logica.ObjectePortatil
import logica.Projectil
import org.jetbrains.skia.Image as SkiaImage
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

sealed interface Pantalla {
    data object Menu : Pantalla
    class Combat(val joc: Joc) : Pantalla
    class Resultat(val joc: Joc, val missatge: String) : Pantalla
}

private val COLORS = listOf(Color(0xFF3B82F6), Color(0xFFEF4444))

private fun carregarFonsMapa(nomFitxer: String): ImageBitmap? {
    if (nomFitxer.isBlank()) return null
    return runCatching {
        val rutaDisk = Path.of("data", "contingut", "fons", nomFitxer)
        val bytes = if (Files.exists(rutaDisk)) {
            Files.readAllBytes(rutaDisk)
        } else {
            object {}.javaClass.getResourceAsStream("/fons/$nomFitxer")?.readAllBytes()
        }
        bytes?.let { SkiaImage.makeFromEncoded(it).toComposeImageBitmap() }
    }.getOrNull()
}

@Composable
fun App(ctx: Context, tecles: MutableSet<Int>) {
    var pantalla by remember { mutableStateOf<Pantalla>(Pantalla.Menu) }
    val controls = remember(ctx) { Controls(ctx.config) }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF0F172A)) {
            when (val p = pantalla) {
                is Pantalla.Menu -> PantallaMenu(ctx) { a, b, m ->
                    tecles.clear()
                    pantalla = Pantalla.Combat(Joc(m, a, b))
                }
                is Pantalla.Combat -> PantallaCombat(p.joc, controls, tecles) {
                    pantalla = Pantalla.Resultat(p.joc, desarPartida(ctx, p.joc))
                }
                is Pantalla.Resultat -> PantallaResultat(p.joc, p.missatge) { pantalla = Pantalla.Menu }
            }
        }
    }
}

/** Al final de la partida: historial.json (seqüencial) + perfils.dat (aleatori). */
fun desarPartida(ctx: Context, joc: Joc): String = try {
    ctx.gestor.ferBackup(ctx.gestor.partides.resolve("historial.json"))
    val id = (ctx.historial.tot().maxOfOrNull { it.id } ?: 0) + 1
    val partida = joc.aPartida(id, LocalDateTime.now().withNano(0).toString())
    ctx.historial.afegir(partida)
    partida.participacions.forEach { ctx.perfils.registrarResultat(it.idJugador, it.guanyador, 100) }
    "Partida desada a l'historial (id = $id) i perfils actualitzats."
} catch (e: ErrorFitxer) {
    "ATENCIÓ: no s'ha pogut desar la partida. ${e.message}"
} catch (e: java.io.IOException) {
    "ATENCIÓ: error d'accés als perfils. ${e.message}"
}

@Composable
fun PantallaMenu(ctx: Context, onStart: (Personatge, Personatge, Mapa) -> Unit) {
    var s1 by remember { mutableStateOf(ctx.personatges.firstOrNull()) }
    var s2 by remember { mutableStateOf(ctx.personatges.getOrNull(1) ?: ctx.personatges.firstOrNull()) }
    var selMapa by remember { mutableStateOf(ctx.mapes.firstOrNull()) }

    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "SUPER SMASH DAM",
            fontSize = 44.sp,
            fontWeight = FontWeight.Black,
            color = Color(0xFFF8FAFC)
        )
        Text(
            "INS Daniel Blanxart · Combat de plataformes 2D",
            fontSize = 15.sp,
            color = Color(0xFF94A3B8)
        )
        ctx.avisos.forEach { Text("Avís: $it", color = Color(0xFFFFC107), fontSize = 14.sp) }

        val a = s1
        val b = s2
        val m = selMapa
        if (a == null || b == null || m == null) {
            Text("No hi ha personatges o mapes carregats. Revisa la carpeta data/contingut.")
            return@Column
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(Modifier.weight(1f)) {
                Selector("Jugador 1", COLORS[0], ctx.personatges, a) { s1 = it }
            }
            Box(Modifier.weight(1f)) {
                Selector("Jugador 2", COLORS[1], ctx.personatges, b) { s2 = it }
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .background(Color(0xFF1E293B), RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFF334155), RoundedCornerShape(14.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("ESCENARI DE COMBAT", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE2E8F0))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ctx.mapes.forEach { mp ->
                    val actiu = mp == m
                    if (actiu) {
                        Button(
                            onClick = { selMapa = mp },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
                        ) { Text(mp.nom, fontWeight = FontWeight.Bold) }
                    } else {
                        OutlinedButton(onClick = { selMapa = mp }) { Text(mp.nom) }
                    }
                }
            }
            val numFlotants = m.plataformes.count { it.travessable }
            val descMapa = if (numFlotants > 0) {
                "Plataforma principal + $numFlotants plataformes flotants travessables cap avall"
            } else {
                "${m.plataformes.size} plataformes fixes"
            }
            Text(descMapa, fontSize = 13.sp, color = Color(0xFF93C5FD))
        }

        Button(
            onClick = { onStart(a, b, m) },
            modifier = Modifier.height(54.dp).width(240.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
        ) {
            Text("LLUITAR!", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        }

        val c = ctx.config
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "J1: ${c.teclaEsquerra}/${c.teclaDreta} moure · ${c.teclaSalt} salt (x2 doble salt) · ${c.teclaEsquivar} esquivar/baixar · ${c.teclaAtac} atac · ${c.teclaHabilitat} habilitat",
                fontSize = 13.sp,
                color = Color(0xFFCBD5E1)
            )
            Text(
                "J2: ${c.p2Esquerra}/${c.p2Dreta} moure · ${c.p2Salt} salt (x2 doble salt) · ${c.p2Esquivar} esquivar/baixar · ${c.p2Atac} atac · ${c.p2Habilitat} habilitat",
                fontSize = 13.sp,
                color = Color(0xFFCBD5E1)
            )
            Text(
                "Objecte aleatori cada minut: agafa el portàtil per tenir 10s d'atac bàsic x2 (20%) i escut x2 (0,60s)",
                fontSize = 12.sp,
                color = Color(0xFF38BDF8)
            )
        }
    }
}

@Composable
private fun Selector(
    titol: String,
    color: Color,
    llista: List<Personatge>,
    actual: Personatge,
    onSel: (Personatge) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF1E293B), RoundedCornerShape(14.dp))
            .border(1.5.dp, color.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(titol, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            llista.forEach { p ->
                if (p == actual) {
                    Button(
                        onClick = { onSel(p) },
                        colors = ButtonDefaults.buttonColors(containerColor = color)
                    ) { Text(p.nom, fontWeight = FontWeight.Bold, color = Color.White) }
                } else {
                    OutlinedButton(onClick = { onSel(p) }) { Text(p.nom) }
                }
            }
        }
        Text(
            "Habilitat: ${actual.nomHabilitat} · Projectil de llançament (${actual.danyHabilitat}% dany · ${actual.cooldownHabilitat}s)",
            fontSize = 13.sp,
            color = Color(0xFFE2E8F0)
        )
        Text(
            "Atac bàsic: ${actual.danyAtac}% · Velocitat: ${actual.velocitat} · Pes: ${actual.pes.toInt()} kg",
            fontSize = 12.sp,
            color = Color(0xFF94A3B8)
        )
    }
}

@Composable
fun PantallaCombat(joc: Joc, controls: Controls, tecles: Set<Int>, onFi: () -> Unit) {
    var frame by remember { mutableStateOf(0L) }
    val fonsBitmap = remember(joc.mapa.fons) { carregarFonsMapa(joc.mapa.fons) }

    LaunchedEffect(joc) {
        var anterior = withFrameNanos { it }
        while (!joc.acabada) {
            val ara = withFrameNanos { it }
            val dt = min((ara - anterior) / 1_000_000_000.0, 0.05)
            anterior = ara
            joc.actualitza(dt, controls.jugador1(tecles), controls.jugador2(tecles))
            frame = ara
        }
        onFi()
    }

    // Lectura explícita de 'frame' perquè Compose actualitzi el rellotge i el HUD a cada fotograma
    val tempsRestantAra = if (frame >= 0L) joc.tempsRestant else joc.tempsRestant
    val (a, b) = joc.lluitadors

    val danyA = if (frame >= 0L) a.dany else a.dany
    val videsA = if (frame >= 0L) a.vides else a.vides
    val cdA = if (frame >= 0L) a.cooldownHabilitat else a.cooldownHabilitat
    val hitA = if (frame >= 0L) a.tempsCopRebut else a.tempsCopRebut
    val boostA = if (frame >= 0L) a.tempsBoost else a.tempsBoost

    val danyB = if (frame >= 0L) b.dany else b.dany
    val videsB = if (frame >= 0L) b.vides else b.vides
    val cdB = if (frame >= 0L) b.cooldownHabilitat else b.cooldownHabilitat
    val hitB = if (frame >= 0L) b.tempsCopRebut else b.tempsCopRebut
    val boostB = if (frame >= 0L) b.tempsBoost else b.tempsBoost

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            frame.hashCode() // llegim 'frame' perquè Compose redibuixi a cada fotograma
            dibuixa(joc, fonsBitmap)
        }

        // Rellotge central superior estil Smash (5:00)
        val minuts = tempsRestantAra.toInt() / 60
        val segons = tempsRestantAra.toInt() % 60
        val colorTemps = if (tempsRestantAra <= 30.0) Color(0xFFEF4444) else Color.White
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp)
                .background(Color(0xCC0F172A), RoundedCornerShape(12.dp))
                .border(1.5.dp, Color(0xFF475569), RoundedCornerShape(12.dp))
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            Text(
                "%d:%02d".format(minuts, segons),
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colorTemps
            )
        }

        // HUD inferior estil Super Smash Bros. (vides + % de dany + recàrrega + comptador portàtil 10s)
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 36.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            HudSmash(
                nomPersonatge = a.personatge.nom,
                nomHabilitat = a.personatge.nomHabilitat,
                maxCooldown = a.personatge.cooldownHabilitat.toDouble(),
                dany = danyA,
                vides = videsA,
                cooldownHabilitat = cdA,
                tempsCopRebut = hitA,
                tempsBoost = boostA,
                colorJugador = COLORS[0],
                etiqueta = "J1"
            )
            HudSmash(
                nomPersonatge = b.personatge.nom,
                nomHabilitat = b.personatge.nomHabilitat,
                maxCooldown = b.personatge.cooldownHabilitat.toDouble(),
                dany = danyB,
                vides = videsB,
                cooldownHabilitat = cdB,
                tempsCopRebut = hitB,
                tempsBoost = boostB,
                colorJugador = COLORS[1],
                etiqueta = "J2"
            )
        }
    }
}

private fun colorPercentatgeDany(dany: Double): Color = when {
    dany < 40.0 -> Color(0xFFF8FAFC)   // Blanc
    dany < 80.0 -> Color(0xFFFACC15)   // Groc càlid
    dany < 120.0 -> Color(0xFFFB923C)  // Taronja intens
    else -> Color(0xFFEF4444)          // Vermell fosc / crític
}

@Composable
private fun HudSmash(
    nomPersonatge: String,
    nomHabilitat: String,
    maxCooldown: Double,
    dany: Double,
    vides: Int,
    cooldownHabilitat: Double,
    tempsCopRebut: Double,
    tempsBoost: Double,
    colorJugador: Color,
    etiqueta: String
) {
    val shakeX = if (tempsCopRebut > 0) Random.nextInt(-5, 6).dp else 0.dp
    val shakeY = if (tempsCopRebut > 0) Random.nextInt(-4, 5).dp else 0.dp
    val esGaddiel = nomPersonatge.equals("Gaddiel", ignoreCase = true)
    val colorAuraPrincipal = if (esGaddiel) Color(0xFF2563EB) else Color(0xFFDC2626)
    val colorAuraBrillant = if (esGaddiel) Color(0xFF38BDF8) else Color(0xFFFCA5A5)

    Column(
        Modifier.offset(x = shakeX, y = shakeY),
        horizontalAlignment = if (etiqueta == "J1") Alignment.Start else Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Comptador en directe dels 10 segons quan el personatge té el portàtil actiu
        if (tempsBoost > 0.0) {
            val progBoost = (tempsBoost / Joc.DURADA_BOOST_OBJECTE).toFloat().coerceIn(0f, 1f)
            Column(
                Modifier
                    .width(305.dp)
                    .background(Color(0xE60F172A), RoundedCornerShape(12.dp))
                    .border(2.dp, colorAuraBrillant, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "PORTÀTIL x2 · ATAC 20% / ESCUT 0,60s",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colorAuraBrillant
                    )
                    Text(
                        "${"%.1f".format(tempsBoost)}s",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF1E293B))
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progBoost)
                            .background(Brush.horizontalGradient(listOf(colorAuraPrincipal, colorAuraBrillant)))
                    )
                }
            }
        }

        Row(
            Modifier
                .width(305.dp)
                .background(Color(0xD90F172A), RoundedCornerShape(16.dp))
                .border(
                    width = if (tempsBoost > 0.0) 2.5.dp else 2.dp,
                    color = if (tempsBoost > 0.0) colorAuraBrillant else colorJugador,
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier
                            .background(colorJugador, RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(etiqueta, fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color.White)
                    }
                    Text(
                        nomPersonatge.uppercase(),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                // Icones de vides (stocks) estil Smash
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(3) { idx ->
                        val activa = idx < vides
                        Box(
                            Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (activa) colorJugador else Color(0xFF334155))
                                .border(1.5.dp, if (activa) Color.White else Color(0xFF475569), CircleShape)
                        )
                    }
                    Text(
                        "x${vides.coerceAtLeast(0)}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFCBD5E1)
                    )
                }

                // Barra i comptador de recàrrega de l'habilitat especial
                val maxCd = maxCooldown.coerceAtLeast(0.1)
                val progres = (1.0 - (cooldownHabilitat / maxCd)).toFloat().coerceIn(0f, 1f)
                val llesta = cooldownHabilitat <= 0.01
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (llesta) "$nomHabilitat · LLESTA!"
                        else "$nomHabilitat · ${"%.1f".format(cooldownHabilitat)}s",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (llesta) Color(0xFF4ADE80) else Color(0xFFFBBF24)
                    )
                    Box(
                        Modifier
                            .width(155.dp)
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF334155))
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(if (llesta) 1f else progres)
                                .background(if (llesta) Color(0xFF22C55E) else colorJugador)
                        )
                    }
                }
            }

            // Percentatge de dany gegant estil Smash
            Text(
                text = "${dany.toInt()}%",
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                color = colorPercentatgeDany(dany)
            )
        }
    }
}

private fun DrawScope.dibuixa(joc: Joc, fonsBitmap: ImageBitmap?) {
    val mapa = joc.mapa
    val s = min(size.width / mapa.amplada, size.height / mapa.alcada).toFloat()
    val offsetX = (size.width - mapa.amplada * s) / 2f
    val offsetY = (size.height - mapa.alcada * s) / 2f

    // Fons exterior fosc per a qualsevol relació d'aspecte
    drawRect(Color(0xFF090D16), size = size)

    val shakeX = if (joc.tempsTremolor > 0) Random.nextFloat() * 10f - 5f else 0f
    val shakeY = if (joc.tempsTremolor > 0) Random.nextFloat() * 10f - 5f else 0f

    translate(offsetX + shakeX, offsetY + shakeY) {
        scale(s, s, Offset.Zero) {
            val wMapa = mapa.amplada.toFloat()
            val hMapa = mapa.alcada.toFloat()

            // 1. Imatge de fons de l'escenari (Passadís o Aula de DAM)
            if (fonsBitmap != null) {
                drawImage(
                    image = fonsBitmap,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(mapa.amplada, mapa.alcada)
                )
                // Lleu vel de contrast perquè els personatges i plataformes destaquin nítidament
                drawRect(Color(0x260F172A), size = Size(wMapa, hMapa))
            } else {
                drawRect(Color(0xFF1E293B), size = Size(wMapa, hMapa))
            }

            // Vora subtil d'avís de límit d'eliminació (Blast Zone)
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0x33EF4444), Color.Transparent, Color.Transparent, Color(0x44EF4444))
                ),
                size = Size(wMapa, hMapa)
            )

            // 2. Plataformes temàtiques segons l'escenari
            mapa.plataformes.forEach { p ->
                dibuixaPlataformaTematica(p, mapa.tema)
            }

            // 3. Ombres dels lluitadors sobre la plataforma més propera a sota
            joc.lluitadors.forEach { l ->
                val platSota = mapa.plataformes
                    .filter { l.x >= it.x && l.x <= it.x + it.amplada && it.y >= l.y - 2.0 }
                    .minByOrNull { it.y - l.y }
                if (platSota != null) {
                    val dist = (platSota.y - l.y).coerceAtLeast(0.0).toFloat()
                    val factor = (1f - dist / 280f).coerceIn(0.2f, 1f)
                    drawOval(
                        color = Color.Black.copy(alpha = 0.35f * factor),
                        topLeft = Offset((l.x - 18f * factor).toFloat(), (platSota.y - 4f).toFloat()),
                        size = Size(36f * factor, 8f * factor)
                    )
                }
            }

            // 4. Plataformes temporals de reaparició
            joc.lluitadors.forEachIndexed { idx, l ->
                if (l.tempsPlataformaRespawn > 0.0) {
                    val cResp = COLORS[idx]
                    val px = (l.x - 36.0).toFloat()
                    val py = l.y.toFloat()
                    drawRoundRect(
                        color = cResp.copy(alpha = 0.35f),
                        topLeft = Offset(px, py),
                        size = Size(72f, 10f),
                        cornerRadius = CornerRadius(5f, 5f)
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.85f),
                        topLeft = Offset(px, py),
                        size = Size(72f, 10f),
                        cornerRadius = CornerRadius(5f, 5f),
                        style = Stroke(2f)
                    )
                }
            }

            // 4.5 Objecte aleatori (portàtil) sobre la plataforma
            joc.objecteActiu?.let { obj ->
                dibuixaObjectePortatil(obj)
            }

            // 5. Personatges articulats realistes (amb aura brillant i comptador si tenen el portàtil)
            joc.lluitadors.forEachIndexed { i, l ->
                dibuixaLluitadorRealista(l, COLORS[i])
            }

            // 6. Projectils (Llapis giratori de Gaddiel o Tassa de cafè giratòria de Marc)
            joc.projectils.forEach { p ->
                if (p.tipus == "cafe") {
                    dibuixaProjectilCafe(p)
                } else {
                    dibuixaProjectilLlapis(p)
                }
            }

            // 7. Partícules d'impacte, doble salt, vapor, aura i esquiva
            joc.particules.forEach { pt ->
                val alfa = (pt.vida / pt.vidaMax).toFloat().coerceIn(0f, 1f)
                drawCircle(
                    color = Color(pt.colorHex).copy(alpha = alfa),
                    radius = pt.radi * (0.5f + 0.5f * alfa),
                    center = Offset(pt.x.toFloat(), pt.y.toFloat())
                )
            }

            // 8. Efectes KO quan un jugador surt dels límits
            joc.efectesKO.forEach { ko ->
                val prog = 1f - (ko.vida / ko.vidaMax).toFloat().coerceIn(0f, 1f)
                val alfa = (1f - prog).coerceIn(0f, 1f)
                val c = Color(ko.colorHex)
                drawCircle(
                    color = c.copy(alpha = alfa * 0.6f),
                    radius = 25f + prog * 130f,
                    center = Offset(ko.x.toFloat(), ko.y.toFloat()),
                    style = Stroke(width = 8f * (1f - prog))
                )
                rotate(degrees = Math.toDegrees(ko.angle).toFloat(), pivot = Offset(ko.x.toFloat(), ko.y.toFloat())) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(Color.White.copy(alpha = alfa), c.copy(alpha = alfa * 0.7f), Color.Transparent)
                        ),
                        topLeft = Offset(ko.x.toFloat(), (ko.y - 38f * (1f - prog * 0.5f)).toFloat()),
                        size = Size(420f, 76f * (1f - prog * 0.5f))
                    )
                }
            }

            // 9. Indicadors flotants visuals
            joc.indicadors.forEach { ind ->
                val alfa = (ind.vida / ind.vidaMax).toFloat().coerceIn(0f, 1f)
                drawCircle(
                    color = Color(ind.colorHex).copy(alpha = alfa * 0.25f),
                    radius = 16f,
                    center = Offset(ind.x.toFloat(), ind.y.toFloat())
                )
            }
        }
    }
}

private fun DrawScope.dibuixaObjectePortatil(obj: ObjectePortatil) {
    val cx = obj.x.toFloat()
    val baseY = obj.y.toFloat()
    val pols = sin(obj.tempsVida * 5.0).toFloat()
    val bob = sin(obj.tempsVida * 4.0).toFloat() * 4f
    val yPortatil = baseY - 5f + bob

    // Halo de localització brillant sobre la plataforma
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x6638BDF8), Color(0x262563EB), Color.Transparent),
            center = Offset(cx, yPortatil - 12f),
            radius = 38f + pols * 4f
        ),
        radius = 38f + pols * 4f,
        center = Offset(cx, yPortatil - 12f)
    )
    drawOval(
        color = Color(0xBB38BDF8),
        topLeft = Offset(cx - 20f - pols * 2f, baseY - 4f),
        size = Size(40f + pols * 4f, 8f),
        style = Stroke(width = 1.8f)
    )

    // Pantalla oberta del portàtil
    drawRoundRect(
        color = Color(0xFF0F172A),
        topLeft = Offset(cx - 15f, yPortatil - 25f),
        size = Size(30f, 20f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(
        color = Color(0xFF38BDF8),
        topLeft = Offset(cx - 15f, yPortatil - 25f),
        size = Size(30f, 20f),
        cornerRadius = CornerRadius(3f, 3f),
        style = Stroke(width = 1.6f)
    )
    // Interior de la pantalla amb línies de codi DAM
    drawRect(
        color = Color(0xFF1E3A8A),
        topLeft = Offset(cx - 12.5f, yPortatil - 22.5f),
        size = Size(25f, 15f)
    )
    drawLine(Color(0xFF4ADE80), Offset(cx - 10f, yPortatil - 19f), Offset(cx + 4f, yPortatil - 19f), 2f)
    drawLine(Color(0xFFFACC15), Offset(cx - 10f, yPortatil - 15f), Offset(cx + 8f, yPortatil - 15f), 2f)
    drawLine(Color(0xFF38BDF8), Offset(cx - 10f, yPortatil - 11f), Offset(cx + 1f, yPortatil - 11f), 2f)
    drawCircle(Color(0xFF94A3B8), 1.2f, Offset(cx, yPortatil - 23.8f))

    // Base / teclat metàl·lic del portàtil
    drawRoundRect(
        color = Color(0xFFE2E8F0),
        topLeft = Offset(cx - 18f, yPortatil - 5f),
        size = Size(36f, 5f),
        cornerRadius = CornerRadius(2f, 2f)
    )
    drawRect(
        color = Color(0xFF64748B),
        topLeft = Offset(cx - 16f, yPortatil - 2f),
        size = Size(32f, 2f)
    )
}

private fun DrawScope.dibuixaPlataformaTematica(p: Plataforma, tema: String) {
    val x = p.x.toFloat()
    val y = p.y.toFloat()
    val w = p.amplada.toFloat()

    if (tema == "classe") {
        if (!p.travessable) {
            val h = 28f
            drawRect(Color(0xFF1E293B), Offset(x + 36f, y + h), Size(16f, 140f))
            drawRect(Color(0xFF1E293B), Offset(x + w - 52f, y + h), Size(16f, 140f))
            drawRoundRect(
                color = Color(0xFF78350F),
                topLeft = Offset(x, y),
                size = Size(w, h),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = Color(0xFFD97706),
                topLeft = Offset(x, y),
                size = Size(w, 8f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = Color(0xFF451A03),
                topLeft = Offset(x, y),
                size = Size(w, h),
                cornerRadius = CornerRadius(6f, 6f),
                style = Stroke(2f)
            )
        } else {
            val h = 15f
            drawRoundRect(
                color = Color(0xFFB45309),
                topLeft = Offset(x, y),
                size = Size(w, h),
                cornerRadius = CornerRadius(5f, 5f)
            )
            drawRoundRect(
                color = Color(0xFFFBBF24),
                topLeft = Offset(x + 2f, y),
                size = Size(w - 4f, 4f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRect(Color(0xFF1E293B), Offset(x + 18f, y - 5f), Size(24f, 5f))
            drawRect(Color(0xFF2563EB), Offset(x + w - 42f, y - 4f), Size(22f, 4f))

            val cx = x + w / 2f
            drawLine(Color(0xCCFEF3C7), Offset(cx - 8f, y + 6f), Offset(cx, y + 11f), strokeWidth = 2f)
            drawLine(Color(0xCCFEF3C7), Offset(cx, y + 11f), Offset(cx + 8f, y + 6f), strokeWidth = 2f)
        }
    } else {
        if (!p.travessable) {
            val h = 26f
            drawRect(Color(0xFF334155), Offset(x + 40f, y + h), Size(18f, 160f))
            drawRect(Color(0xFF334155), Offset(x + w - 58f, y + h), Size(18f, 160f))
            drawRoundRect(
                color = Color(0xFF334155),
                topLeft = Offset(x, y),
                size = Size(w, h),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = Color(0xFF38BDF8),
                topLeft = Offset(x, y),
                size = Size(w, 7f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRect(Color(0xFFFACC15), Offset(x, y), Size(14f, h))
            drawRect(Color(0xFFFACC15), Offset(x + w - 14f, y), Size(14f, h))
        } else {
            val h = 15f
            drawRoundRect(
                color = Color(0xFF0F766E),
                topLeft = Offset(x, y),
                size = Size(w, h),
                cornerRadius = CornerRadius(5f, 5f)
            )
            drawRoundRect(
                color = Color(0xFF2DD4BF),
                topLeft = Offset(x + 2f, y),
                size = Size(w - 4f, 4f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            val cx = x + w / 2f
            drawLine(Color(0xCCCCFBF1), Offset(cx - 8f, y + 6f), Offset(cx, y + 11f), strokeWidth = 2f)
            drawLine(Color(0xCCCCFBF1), Offset(cx, y + 11f), Offset(cx + 8f, y + 6f), strokeWidth = 2f)
        }
    }
}

private fun DrawScope.dibuixaLluitadorRealista(l: Lluitador, colorBase: Color) {
    val cx = l.x.toFloat()
    val footY = l.y.toFloat()
    val dir = l.cara.toFloat()
    val esGaddiel = l.personatge.id == 1 || l.personatge.nom.equals("Gaddiel", ignoreCase = true)

    val alfa = when {
        l.tempsEsquiva > 0.0 -> 0.42f
        l.invulnerable > 0.0 && (l.invulnerable * 14).toInt() % 2 == 0 -> 0.38f
        else -> 1f
    }

    // Aura brillant amb els colors principals del personatge i comptador circular (10s)
    if (l.tempsBoost > 0.0) {
        val auraPrincipal = if (esGaddiel) Color(0xFF2563EB) else Color(0xFFDC2626)
        val auraBrillant = if (esGaddiel) Color(0xFF38BDF8) else Color(0xFFFCA5A5)
        val polsAura = sin(l.tempsBoost * 10.0).toFloat()

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    auraBrillant.copy(alpha = 0.45f),
                    auraPrincipal.copy(alpha = 0.30f),
                    Color.Transparent
                ),
                center = Offset(cx, footY - 32f),
                radius = 56f + polsAura * 5f
            ),
            radius = 56f + polsAura * 5f,
            center = Offset(cx, footY - 32f)
        )
        drawCircle(
            color = auraBrillant.copy(alpha = 0.85f),
            radius = 37f + polsAura * 2.5f,
            center = Offset(cx, footY - 32f),
            style = Stroke(width = 2.8f)
        )

        // Indicador circular del comptador de 10s damunt del personatge
        val gaugeCenter = Offset(cx, footY - 82f)
        val fraccio = (l.tempsBoost / Joc.DURADA_BOOST_OBJECTE).toFloat().coerceIn(0f, 1f)
        drawCircle(
            color = Color(0xDD0F172A),
            radius = 10.5f,
            center = gaugeCenter
        )
        drawCircle(
            color = Color(0xFF475569),
            radius = 10.5f,
            center = gaugeCenter,
            style = Stroke(width = 1.5f)
        )
        drawArc(
            color = auraBrillant,
            startAngle = -90f,
            sweepAngle = 360f * fraccio,
            useCenter = false,
            topLeft = Offset(gaugeCenter.x - 8.5f, gaugeCenter.y - 8.5f),
            size = Size(17f, 17f),
            style = Stroke(width = 3.2f, cap = StrokeCap.Round)
        )
        drawCircle(
            color = auraPrincipal,
            radius = 3.5f,
            center = gaugeCenter
        )
    }

    if (l.tempsEsquiva > 0.0) {
        val colorEscut = if (l.tempsBoost > 0.0) Color(0xFF22D3EE) else Color(0xAA38BDF8)
        val radiEscut = if (l.tempsBoost > 0.0) 41f else 36f
        drawCircle(
            color = colorEscut.copy(alpha = 0.22f),
            radius = radiEscut,
            center = Offset(cx, footY - 32f)
        )
        drawCircle(
            color = colorEscut,
            radius = radiEscut,
            center = Offset(cx, footY - 32f),
            style = Stroke(width = if (l.tempsBoost > 0.0) 4f else 3f)
        )
    }

    val stride = sin(l.animCaminar).toFloat() * 9f
    val airTuck = if (!l.enTerra) -5f else 0f
    val hipY = footY - 24f + airTuck
    val shoulderY = hipY - 21f
    val headCenterY = shoulderY - 12f

    // Paleta de colors segons personatge (Gaddiel vs Marc)
    val pell = if (esGaddiel) Color(0xFFF1C29B) else Color(0xFFE8B48A)
    val cabell = if (esGaddiel) Color(0xFF291D18) else Color(0xFF5C341E)
    val robaPrincipal = if (esGaddiel) Color(0xFF1D4ED8) else Color(0xFFDC2626)
    val robaSecundaria = if (esGaddiel) Color(0xFF3B82F6) else Color(0xFFF8FAFC)
    val pantalo = if (esGaddiel) Color(0xFF1E293B) else Color(0xFF334155)
    val sabata = if (esGaddiel) Color(0xFFF8FAFC) else Color(0xFF111827)
    val detallSabata = if (esGaddiel) Color(0xFF2563EB) else Color(0xFFEF4444)

    // 1. Braç posterior
    val backArmEndX = cx - dir * (6f + stride * 0.7f)
    val backArmEndY = shoulderY + 15f - airTuck * 0.5f
    drawLine(
        color = robaSecundaria.copy(alpha = alfa * 0.9f),
        start = Offset(cx - dir * 3f, shoulderY + 2f),
        end = Offset(backArmEndX, backArmEndY),
        strokeWidth = 5.5f,
        cap = StrokeCap.Round
    )
    drawCircle(pell.copy(alpha = alfa), 3.2f, Offset(backArmEndX, backArmEndY))

    // 2. Motxilla d'institut (Gaddiel)
    if (esGaddiel) {
        drawRoundRect(
            color = Color(0xFF0F172A).copy(alpha = alfa),
            topLeft = Offset(cx - dir * 15f - 5f, shoulderY + 1f),
            size = Size(10f, 18f),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }

    // 3. Cames articulades
    val leftFootX = cx - stride
    val rightFootX = cx + stride
    val leftFootY = footY + (if (!l.enTerra) -3f else 0f)
    val rightFootY = footY + (if (!l.enTerra) -6f else 0f)

    drawLine(pantalo.copy(alpha = alfa * 0.85f), Offset(cx - 2f, hipY), Offset(leftFootX, leftFootY - 4f), 6.5f, StrokeCap.Round)
    drawRoundRect(sabata.copy(alpha = alfa), Offset(leftFootX - 5f, leftFootY - 5f), Size(11f, 5f), CornerRadius(2f, 2f))

    drawLine(pantalo.copy(alpha = alfa), Offset(cx + 2f, hipY), Offset(rightFootX, rightFootY - 4f), 6.5f, StrokeCap.Round)
    drawRoundRect(sabata.copy(alpha = alfa), Offset(rightFootX - 5f, rightFootY - 5f), Size(12f, 5f), CornerRadius(2f, 2f))
    drawRect(detallSabata.copy(alpha = alfa), Offset(rightFootX - 3f, rightFootY - 3f), Size(8f, 2f))

    // 4. Tors
    drawRoundRect(
        color = robaPrincipal.copy(alpha = alfa),
        topLeft = Offset(cx - 9.5f, shoulderY),
        size = Size(19f, 22f),
        cornerRadius = CornerRadius(5f, 5f)
    )
    if (esGaddiel) {
        drawLine(Color(0xFF93C5FD).copy(alpha = alfa), Offset(cx + dir * 2f, shoulderY + 2f), Offset(cx + dir * 2f, hipY), 1.8f)
        drawCircle(robaSecundaria.copy(alpha = alfa), 5f, Offset(cx - dir * 6f, shoulderY + 3f))
    } else {
        drawRect(Color.White.copy(alpha = alfa), Offset(cx + dir * 1f, shoulderY + 2f), Size(4f, 19f))
        drawCircle(Color(0xFF1E293B).copy(alpha = alfa), 4.2f, Offset(cx + dir * 4f, shoulderY + 3f))
        drawCircle(Color(0xFF38BDF8).copy(alpha = alfa), 2.2f, Offset(cx + dir * 4f, shoulderY + 3f))
    }

    // 5. Cap, cabell i trets facials
    drawCircle(pell.copy(alpha = alfa), 10.5f, Offset(cx, headCenterY))

    if (esGaddiel) {
        drawArc(
            color = cabell.copy(alpha = alfa),
            startAngle = 165f,
            sweepAngle = 215f,
            useCenter = true,
            topLeft = Offset(cx - 11.5f, headCenterY - 12f),
            size = Size(23f, 18f)
        )
    } else {
        drawArc(
            color = cabell.copy(alpha = alfa),
            startAngle = 170f,
            sweepAngle = 205f,
            useCenter = true,
            topLeft = Offset(cx - 11.5f, headCenterY - 12.5f),
            size = Size(23f, 17f)
        )
        drawCircle(cabell.copy(alpha = alfa), 4.5f, Offset(cx + dir * 4f, headCenterY - 10.5f))
    }

    val eyeX = cx + dir * 4.5f
    val eyeY = headCenterY - 1f
    drawCircle(Color(0xFF0F172A).copy(alpha = alfa), 2.2f, Offset(eyeX, eyeY))
    drawCircle(Color.White.copy(alpha = alfa), 0.8f, Offset(eyeX + dir * 0.6f, eyeY - 0.6f))
    drawLine(
        color = cabell.copy(alpha = alfa),
        start = Offset(eyeX - 2.5f, eyeY - 3.5f),
        end = Offset(eyeX + 2.5f, eyeY - 2.5f),
        strokeWidth = 1.6f
    )

    if (!esGaddiel) {
        drawRect(
            color = Color(0xFF0F172A).copy(alpha = alfa),
            topLeft = Offset(eyeX - 4f, eyeY - 3.2f),
            size = Size(8f, 5.5f),
            style = Stroke(width = 1.5f)
        )
    }

    // 6. Braç davanter i animació d'atac bàsic
    val atacant = l.tempsAtacant > 0.0
    val frontHandX = if (atacant) cx + dir * 24f else cx + dir * (5f + stride * 0.6f)
    val frontHandY = if (atacant) shoulderY + 6f else shoulderY + 14f

    drawLine(
        color = robaSecundaria.copy(alpha = alfa),
        start = Offset(cx + dir * 2f, shoulderY + 2f),
        end = Offset(frontHandX, frontHandY),
        strokeWidth = 6f,
        cap = StrokeCap.Round
    )
    drawCircle(pell.copy(alpha = alfa), 3.6f, Offset(frontHandX, frontHandY))

    if (atacant) {
        if (esGaddiel) {
            drawLine(
                color = Color(0xFF38BDF8),
                start = Offset(frontHandX, frontHandY),
                end = Offset(frontHandX + dir * 26f, frontHandY - 4f),
                strokeWidth = 4.5f,
                cap = StrokeCap.Round
            )
        }
        val arcLeft = if (l.cara > 0) cx + 6f else cx - 6f - Joc.ALCANCE_ATAC.toFloat()
        val arcTop = footY - Lluitador.ALCADA.toFloat() * 0.88f
        val arcW = Joc.ALCANCE_ATAC.toFloat()
        val arcH = Lluitador.ALCADA.toFloat() * 0.68f
        val startAng = if (l.cara > 0) -65f else 115f
        val sweepAng = 130f
        val slashColor = if (esGaddiel) Color(0xFF38BDF8) else Color(0xFFFACC15)

        drawArc(
            color = slashColor.copy(alpha = 0.45f),
            startAngle = startAng,
            sweepAngle = sweepAng,
            useCenter = false,
            topLeft = Offset(arcLeft, arcTop),
            size = Size(arcW, arcH),
            style = Stroke(width = 14f, cap = StrokeCap.Round)
        )
        drawArc(
            color = Color.White.copy(alpha = 0.9f),
            startAngle = startAng + 10f,
            sweepAngle = sweepAng - 20f,
            useCenter = false,
            topLeft = Offset(arcLeft + 4f, arcTop + 4f),
            size = Size(arcW - 8f, arcH - 8f),
            style = Stroke(width = 5f, cap = StrokeCap.Round)
        )
    }

    if (l.tempsCopRebut > 0.14) {
        drawCircle(Color.White.copy(alpha = 0.55f), 26f, Offset(cx, footY - 32f))
    }
}

private fun DrawScope.dibuixaProjectilLlapis(p: Projectil) {
    val px = p.x.toFloat()
    val py = p.y.toFloat()
    val dir = if (p.vx >= 0) 1f else -1f

    // Estela aerodinàmica blava
    drawLine(
        brush = Brush.horizontalGradient(
            if (dir > 0) listOf(Color.Transparent, Color(0xAA38BDF8))
            else listOf(Color(0xAA38BDF8), Color.Transparent),
            startX = px - dir * 42f,
            endX = px
        ),
        start = Offset(px - dir * 42f, py),
        end = Offset(px, py),
        strokeWidth = 7f,
        cap = StrokeCap.Round
    )

    // Llapis giratori detallat
    rotate(degrees = Math.toDegrees(p.angle).toFloat(), pivot = Offset(px, py)) {
        drawRect(Color(0xFFFACC15), Offset(px - 10f, py - 3.5f), Size(18f, 7f))
        drawRect(Color(0xFFF472B6), Offset(px - 15f, py - 3.5f), Size(5f, 7f))
        val pathPunta = Path().apply {
            moveTo(px + 8f, py - 3.5f)
            lineTo(px + 16f, py)
            lineTo(px + 8f, py + 3.5f)
            close()
        }
        drawPath(pathPunta, Color(0xFFFDE68A))
        drawCircle(Color(0xFF1E293B), 2f, Offset(px + 14.5f, py))
    }
}

private fun DrawScope.dibuixaProjectilCafe(p: Projectil) {
    val px = p.x.toFloat()
    val py = p.y.toFloat()
    val dir = if (p.vx >= 0) 1f else -1f

    // Estela càlida taronja/daurada del cafè calent
    drawLine(
        brush = Brush.horizontalGradient(
            if (dir > 0) listOf(Color.Transparent, Color(0xAAFB923C))
            else listOf(Color(0xAAFB923C), Color.Transparent),
            startX = px - dir * 42f,
            endX = px
        ),
        start = Offset(px - dir * 42f, py),
        end = Offset(px, py),
        strokeWidth = 8f,
        cap = StrokeCap.Round
    )

    // Got de cafè giratori amb colors vermell/blanc de Marc
    rotate(degrees = Math.toDegrees(p.angle).toFloat(), pivot = Offset(px, py)) {
        drawRoundRect(
            color = Color(0xFFF8FAFC),
            topLeft = Offset(px - 7f, py - 9f),
            size = Size(14f, 18f),
            cornerRadius = CornerRadius(3f, 3f)
        )
        drawRect(
            color = Color(0xFFDC2626),
            topLeft = Offset(px - 7.5f, py - 3f),
            size = Size(15f, 7f)
        )
        drawRoundRect(
            color = Color(0xFF1E293B),
            topLeft = Offset(px - 8.5f, py - 11.5f),
            size = Size(17f, 3.5f),
            cornerRadius = CornerRadius(2f, 2f)
        )
    }
}

@Composable
fun PantallaResultat(joc: Joc, missatge: String, onTornar: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val g = joc.guanyador
        Text(
            if (g == null) "EMPAT!" else "GUANYA ${g.personatge.nom.uppercase()}!",
            fontSize = 48.sp,
            fontWeight = FontWeight.Black,
            color = if (g == null) Color.White else if (g.idJugador == 1) COLORS[0] else COLORS[1]
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "Durada del combat: ${joc.temps.toInt() / 60}:${"%02d".format(joc.temps.toInt() % 60)}",
            fontSize = 20.sp,
            color = Color(0xFFCBD5E1)
        )
        Spacer(Modifier.height(12.dp))
        joc.lluitadors.forEach {
            Text(
                "${it.personatge.nom}: ${it.vides.coerceAtLeast(0)} vides restants · ${it.danyCausat}% de dany causat",
                fontSize = 18.sp,
                color = Color.White
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(missatge, fontSize = 14.sp, color = Color(0xFF94A3B8))
        Spacer(Modifier.height(26.dp))
        Button(
            onClick = onTornar,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
        ) { Text("Tornar al menú", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
    }
}
