package dades.fitxers

import dades.model.Partida
import dades.model.Personatge
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

data class ResultatImportacio(
    val personatges: List<Personatge>,
    val errors: List<String>
)

class ConversorCsv(private val store: JsonStore) {

    fun personatgesCsvAJson(csv: Path, json: Path): ResultatImportacio {
        if (!Files.exists(csv)) throw ErrorFitxer.NoExisteix(csv)
        val linies = try {
            Files.readAllLines(csv)
        } catch (e: IOException) {
            throw ErrorFitxer.SenseAcces(csv, e)
        }
        if (linies.size < 2)
            throw ErrorFitxer.DadesInvalides(csv, "el CSV no té cap personatge")

        val personatges = mutableListOf<Personatge>()
        val errors = mutableListOf<String>()

        linies.drop(1).forEachIndexed { i, linia ->
            val numLinia = i + 2 // +1 capçalera, +1 per comptar des de 1
            if (linia.isBlank()) return@forEachIndexed
            try {
                personatges += parsejarFila(linia)
            } catch (e: IllegalArgumentException) {
                errors += "Línia $numLinia: ${e.message}"
            }
        }

        val duplicats = personatges.groupingBy { it.id }.eachCount().filter { it.value > 1 }.keys
        if (duplicats.isNotEmpty()) errors += "Ids duplicats: $duplicats"

        if (personatges.isNotEmpty()) store.escriure(json, personatges.toList())
        return ResultatImportacio(personatges, errors)
    }

    private fun parsejarFila(linia: String): Personatge {
        val c = linia.split(";").map { it.trim() }
        require(c.size == 10) { "s'esperaven 10 columnes i n'hi ha ${c.size}" }

        fun enter(i: Int, nom: String) =
            c[i].toIntOrNull() ?: throw IllegalArgumentException("'$nom' no és un enter: '${c[i]}'")

        fun decimal(i: Int, nom: String) =
            c[i].replace(',', '.').toDoubleOrNull()
                ?: throw IllegalArgumentException("'$nom' no és un número: '${c[i]}'")

        require(c[1].isNotEmpty()) { "el nom és buit" }
        val velocitat = decimal(2, "velocitat")
        val pes = decimal(4, "pes")
        require(velocitat > 0) { "la velocitat ha de ser positiva" }
        require(pes > 0) { "el pes ha de ser positiu" }

        return Personatge(
            id = enter(0, "id"),
            nom = c[1],
            velocitat = velocitat,
            forcaSalt = decimal(3, "forca_salt"),
            pes = pes,
            danyAtac = enter(5, "dany_atac"),
            nomHabilitat = c[6],
            danyHabilitat = enter(7, "dany_habilitat"),
            cooldownHabilitat = enter(8, "cooldown_habilitat"),
            desbloquejat = c[9].toBooleanStrictOrNull()
                ?: throw IllegalArgumentException("'desbloquejat' ha de ser true/false")
        )
    }

    /** Extra: exporta l'historial de JSON a CSV per analitzar-lo en un full de càlcul. */
    fun historialJsonACsv(json: Path, csv: Path) {
        val partides: List<Partida> = store.llegir(json)
        val sb = StringBuilder(
            "id_partida;data;id_mapa;durada_segons;id_jugador;id_personatge;vides;dany;guanyador\n"
        )
        for (p in partides) for (x in p.participacions) {
            sb.append("${p.id};${p.data};${p.idMapa};${p.duradaSegons};")
                .append("${x.idJugador};${x.idPersonatge};${x.videsRestants};${x.danyCausat};${x.guanyador}\n")
        }
        try {
            Files.writeString(csv, sb.toString())
        } catch (e: IOException) {
            throw ErrorFitxer.SenseAcces(csv, e)
        }
    }
}
