package dades.fitxers

import dades.HistorialRepository
import dades.MapaRepository
import dades.PersonatgeRepository
import dades.model.Mapa
import dades.model.Partida
import dades.model.Personatge
import java.nio.file.Path

class PersonatgeFitxerRepository(
    private val ruta: Path,
    private val store: JsonStore
) : PersonatgeRepository {
    private val cache: List<Personatge> by lazy { store.llegir<List<Personatge>>(ruta) }
    override fun tots() = cache
    override fun perId(id: Int) = cache.firstOrNull { it.id == id }
}

class MapaFitxerRepository(
    private val ruta: Path,
    private val store: JsonStore
) : MapaRepository {
    private val cache: List<Mapa> by lazy { store.llegir<List<Mapa>>(ruta) }
    override fun tots() = cache
}

class HistorialFitxerRepository(
    private val ruta: Path,
    private val store: JsonStore
) : HistorialRepository {
    override fun tot(): List<Partida> =
        try {
            store.llegir<List<Partida>>(ruta)
        } catch (e: ErrorFitxer.NoExisteix) {
            emptyList() // primera vegada: encara no hi ha historial
        }

    override fun afegir(partida: Partida) {
        store.escriure(ruta, tot() + partida)
    }
}
