import dades.fitxers.*
import dades.model.Personatge
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FitxersTest {

    private val store = JsonStore()

    @Test
    fun `desar i recuperar un personatge dona el mateix objecte`() {
        val ruta = createTempDirectory("smash").resolve("p.json")
        val original = listOf(Personatge(1, "Ana", 5.0, 12.0, 70.0, 6, "Llançar apunts", 12, 4))
        store.escriure(ruta, original)
        assertEquals(original, store.llegir<List<Personatge>>(ruta))
    }

    @Test
    fun `llegir un fitxer inexistent llanca NoExisteix`() {
        val ruta = createTempDirectory("smash").resolve("no-hi-es.json")
        assertFailsWith<ErrorFitxer.NoExisteix> { store.llegir<List<Personatge>>(ruta) }
    }

    @Test
    fun `un JSON trencat llanca FormatIncorrecte`() {
        val ruta = createTempDirectory("smash").resolve("p.json")
        ruta.writeText("[{ \"id\": 1, \"nom\": ")
        assertFailsWith<ErrorFitxer.FormatIncorrecte> { store.llegir<List<Personatge>>(ruta) }
    }

    @Test
    fun `el CSV amb una fila dolenta converteix les bones i informa de l'error`() {
        val dir = createTempDirectory("smash")
        val csv = dir.resolve("p.csv")
        csv.writeText(
            "id;nom;velocitat;forca_salt;pes;dany_atac;nom_habilitat;dany_habilitat;cooldown_habilitat;desbloquejat\n" +
                "1;Ana;5.0;12.0;70;6;Llançar apunts;12;4;true\n" +
                "2;Marc;ràpid;11.0;65;5;Cafè;0;8;true\n"
        )
        val r = ConversorCsv(store).personatgesCsvAJson(csv, dir.resolve("p.json"))
        assertEquals(1, r.personatges.size)
        assertTrue(r.errors.single().startsWith("Línia 3"))
    }

    @Test
    fun `accessos sequencial i aleatori retornen el mateix perfil`() {
        val f = PerfilsAleatori(createTempDirectory("smash").resolve("perfils.dat"))
        f.escriureTots((1..50).map { Perfil(it, "j$it", it * 10, 0, 0) })
        assertEquals(f.cercarSequencial(37), f.llegirAleatori(37))
    }

    @Test
    fun `sumarPunts nomes canvia el camp punts`() {
        val f = PerfilsAleatori(createTempDirectory("smash").resolve("perfils.dat"))
        f.escriureTots(listOf(Perfil(1, "Gaddiel", 100, 2, 1)))
        f.sumarPunts(1, 100)
        assertEquals(Perfil(1, "Gaddiel", 200, 2, 1), f.llegirAleatori(1))
    }

    @Test
    fun `configuracio es desa i es recupera`() {
        val cs = ConfigStore(createTempDirectory("smash").resolve("config.properties"))
        cs.desar(Configuracio(volum = 30))
        assertEquals(30, cs.carregar().volum)
    }

    @Test
    fun `volum fora de rang llanca DadesInvalides`() {
        val ruta = createTempDirectory("smash").resolve("config.properties")
        ruta.writeText("volum=500")
        assertFailsWith<ErrorFitxer.DadesInvalides> { ConfigStore(ruta).carregar() }
    }
}
