package presentacio

import dades.fitxers.*
import dades.model.Participacio
import dades.model.Partida
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDateTime
import kotlin.system.measureNanoTime

/**
 * VERSIÓ DE CONSOLA (sense gràfics) per provar la capa de fitxers.
 * Arguments opcionals:
 *   --demo-acces         compara accés seqüencial i aleatori
 *   --partida-prova      desa una partida d'exemple a l'historial
 *   --exportar-historial converteix historial.json a historial.csv
 *   --volum=NN           canvia el volum i el desa a config.properties
 */
fun main(args: Array<String>) {
    val gestor = GestorFitxers(Path.of("data"))
    val store = JsonStore()

    // 1. Carpetes
    try {
        gestor.inicialitzar()
    } catch (e: ErrorFitxer) {
        println("ERROR FATAL: ${e.message}")
        return
    }

    // 2. Configuració: si falla, valors per defecte + avís
    val configStore = ConfigStore(gestor.config.resolve("config.properties"))
    var config = try {
        configStore.carregar()
    } catch (e: ErrorFitxer.NoExisteix) {
        println("AVÍS: no hi havia configuració; es crea la per defecte.")
        Configuracio().also { runCatching { configStore.desar(it) } }
    } catch (e: ErrorFitxer) {
        println("AVÍS: ${e.message}. S'usa la configuració per defecte.")
        Configuracio()
    }

    args.firstOrNull { it.startsWith("--volum=") }?.let {
        val nou = it.substringAfter("=").toIntOrNull()
        if (nou == null || nou !in 0..100) {
            println("ERROR: el volum ha de ser un número entre 0 i 100.")
        } else {
            config = config.copy(volum = nou)
            try { configStore.desar(config) } catch (e: ErrorFitxer) { println("ERROR: ${e.message}") }
        }
    }

    // 3. Personatges: CSV -> JSON si cal (o si el CSV és més nou), i càrrega
    val csv = gestor.contingut.resolve("personatges.csv")
    val jsonPers = gestor.contingut.resolve("personatges.json")
    val conversor = ConversorCsv(store)

    val cal = Files.exists(csv) && (!Files.exists(jsonPers) ||
        Files.getLastModifiedTime(csv) > Files.getLastModifiedTime(jsonPers))
    if (cal) {
        try {
            gestor.ferBackup(jsonPers)
            val r = conversor.personatgesCsvAJson(csv, jsonPers)
            println("Importats ${r.personatges.size} personatges des del CSV.")
            r.errors.forEach { println("AVÍS importació: $it") }
        } catch (e: ErrorFitxer) {
            println("AVÍS: no s'ha pogut importar el CSV (${e.message})")
        }
    }

    val personatgeRepo = PersonatgeFitxerRepository(jsonPers, store)
    val personatges = try {
        personatgeRepo.tots()
    } catch (e: ErrorFitxer.FormatIncorrecte) {
        gestor.apartarCorrupte(jsonPers)
        println("AVÍS: personatges.json corrupte, mogut a corruptes/. ${e.message}")
        emptyList()
    } catch (e: ErrorFitxer) {
        println("ERROR: ${e.message}")
        emptyList()
    }

    // 4. Mapes
    val mapes = try {
        MapaFitxerRepository(gestor.contingut.resolve("mapes.json"), store).tots()
    } catch (e: ErrorFitxer) {
        println("ERROR carregant mapes: ${e.message}")
        emptyList()
    }

    println("=== Super Smash DAM ===")
    println("Personatges: ${personatges.joinToString { it.nom }}")
    println("Mapes: ${mapes.joinToString { it.nom }}")
    println("Volum: ${config.volum}")

    // Historial
    val historialRuta = gestor.partides.resolve("historial.json")
    val historial = HistorialFitxerRepository(historialRuta, store)

    if ("--partida-prova" in args) {
        try {
            gestor.ferBackup(historialRuta)
            val partides = historial.tot()
            val p = Partida(
                id = (partides.maxOfOrNull { it.id } ?: 0) + 1,
                data = LocalDateTime.now().withNano(0).toString(),
                idMapa = 1,
                duradaSegons = 134,
                participacions = listOf(
                    Participacio(1, 1, 3, 87, true),
                    Participacio(2, 2, 0, 41, false)
                )
            )
            historial.afegir(p)
            println("Partida de prova desada (id=${p.id}).")
        } catch (e: ErrorFitxer) {
            println("ERROR desant la partida: ${e.message}")
        }
    }

    try {
        println("Partides a l'historial: ${historial.tot().size}")
    } catch (e: ErrorFitxer) {
        println("ERROR llegint l'historial: ${e.message}")
    }

    if ("--exportar-historial" in args) {
        try {
            val sortida = gestor.partides.resolve("historial.csv")
            conversor.historialJsonACsv(historialRuta, sortida)
            println("Historial exportat a $sortida")
        } catch (e: ErrorFitxer) {
            println("ERROR exportant: ${e.message}")
        }
    }

    if ("--demo-acces" in args) demoAcces(gestor.perfils)
}

fun demoAcces(carpeta: Path) {
    val perfils = PerfilsAleatori(carpeta.resolve("perfils-demo.dat"))
    val n = 100_000
    perfils.escriureTots((1..n).map { Perfil(it, "jugador$it", 0, 0, 0) })

    val tSeq = measureNanoTime { perfils.cercarSequencial(n) }
    val tAle = measureNanoTime { perfils.llegirAleatori(n) }

    println("--- Demo accés a $n perfils (buscant l'últim) ---")
    println("Seqüencial: ${tSeq / 1_000_000.0} ms")
    println("Aleatori:   ${tAle / 1_000_000.0} ms")
    println("Resultat: ${perfils.llegirAleatori(n)}")
}
