package dades.fitxers

import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

class JsonStore(
    @PublishedApi internal val json: Json = Json { prettyPrint = true }
) {
    inline fun <reified T> llegir(ruta: Path): T {
        if (!Files.exists(ruta)) throw ErrorFitxer.NoExisteix(ruta)
        val text = try {
            Files.readString(ruta)
        } catch (e: IOException) {
            throw ErrorFitxer.SenseAcces(ruta, e)
        }
        return try {
            json.decodeFromString<T>(text)
        } catch (e: SerializationException) {
            throw ErrorFitxer.FormatIncorrecte(ruta, e)
        } catch (e: IllegalArgumentException) {
            throw ErrorFitxer.FormatIncorrecte(ruta, e)
        }
    }

    /** Escriptura atòmica: primer a un .tmp i després es renombra sobre el definitiu. */
    inline fun <reified T> escriure(ruta: Path, valor: T) {
        val temporal = ruta.resolveSibling(ruta.fileName.toString() + ".tmp")
        try {
            Files.createDirectories(ruta.toAbsolutePath().parent)
            Files.writeString(temporal, json.encodeToString(valor))
            try {
                Files.move(
                    temporal, ruta,
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE
                )
            } catch (e: java.nio.file.AtomicMoveNotSupportedException) {
                Files.move(temporal, ruta, StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: IOException) {
            throw ErrorFitxer.SenseAcces(ruta, e)
        }
    }
}
