package presentacio

import dades.HistorialRepository
import dades.fitxers.*
import dades.model.Mapa
import dades.model.Personatge
import java.nio.file.Files
import java.nio.file.Path

/** Tot el que el joc necessita un cop carregat des dels fitxers. */
class Context(
    val gestor: GestorFitxers,
    val config: Configuracio,
    val personatges: List<Personatge>,
    val mapes: List<Mapa>,
    val historial: HistorialRepository,
    val perfils: PerfilsAleatori,
    val avisos: List<String>
)

/** Carrega fitxers amb la política d'errors de l'apartat 2.9: avisar i continuar de manera controlada. */
fun carregarContext(arrel: Path = Path.of("data")): Context {
    val avisos = mutableListOf<String>()
    val gestor = GestorFitxers(arrel)
    val store = JsonStore()

    try {
        gestor.inicialitzar()
    } catch (e: ErrorFitxer) {
        avisos += "No es poden crear les carpetes de dades: ${e.message}"
    }

    val configStore = ConfigStore(gestor.config.resolve("config.properties"))
    val config = try {
        configStore.carregar()
    } catch (e: ErrorFitxer.NoExisteix) {
        Configuracio().also { runCatching { configStore.desar(it) } }
    } catch (e: ErrorFitxer) {
        avisos += "${e.message}. S'usa la configuració per defecte."
        Configuracio()
    }

    val csv = gestor.contingut.resolve("personatges.csv")
    val jsonPers = gestor.contingut.resolve("personatges.json")
    val conversor = ConversorCsv(store)
    val cal = Files.exists(csv) && (!Files.exists(jsonPers) ||
        Files.getLastModifiedTime(csv) > Files.getLastModifiedTime(jsonPers))
    if (cal) {
        try {
            gestor.ferBackup(jsonPers)
            conversor.personatgesCsvAJson(csv, jsonPers).errors.forEach { avisos += "Importació: $it" }
        } catch (e: ErrorFitxer) {
            avisos += "No s'ha pogut importar el CSV: ${e.message}"
        }
    }

    val personatges = try {
        PersonatgeFitxerRepository(jsonPers, store).tots()
    } catch (e: ErrorFitxer.FormatIncorrecte) {
        runCatching { gestor.apartarCorrupte(jsonPers) }
        avisos += "personatges.json corrupte (mogut a corruptes/): ${e.message}"
        emptyList()
    } catch (e: ErrorFitxer) {
        avisos += e.message ?: "Error carregant personatges"
        emptyList()
    }

    val mapes = try {
        MapaFitxerRepository(gestor.contingut.resolve("mapes.json"), store).tots()
    } catch (e: ErrorFitxer) {
        avisos += "Mapes: ${e.message}"
        emptyList()
    }

    val perfils = PerfilsAleatori(gestor.perfils.resolve("perfils.dat"))
    try {
        if (!Files.exists(gestor.perfils.resolve("perfils.dat"))) {
            perfils.escriureTots(listOf(Perfil(1, "Jugador 1", 0, 0, 0), Perfil(2, "Jugador 2", 0, 0, 0)))
        }
    } catch (e: ErrorFitxer) {
        avisos += "Perfils: ${e.message}"
    }

    return Context(
        gestor, config, personatges, mapes,
        HistorialFitxerRepository(gestor.partides.resolve("historial.json"), store),
        perfils, avisos
    )
}
