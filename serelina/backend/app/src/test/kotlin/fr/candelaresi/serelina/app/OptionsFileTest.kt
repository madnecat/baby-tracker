package fr.candelaresi.serelina.app

import fr.candelaresi.serelina.app.config.InvalidOptionsException
import fr.candelaresi.serelina.app.config.OptionsFile
import fr.candelaresi.serelina.app.config.SmtpSecurity
import java.nio.file.Files
import kotlin.io.path.deleteRecursively
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class OptionsFileTest {
    private val valid = """
        {
          // Un commentaire est permis.
          "webOrigin": "http://localhost:8090",
          "database": { "jdbcUrl": "jdbc:postgresql://db:5432/serelina", "user": "serelina_app", "password": "mot-de-passe-fictif" },
          "mail": { "host": "smtp.example.test", "port": 465, "security": "TLS", "username": "serelina@example.test", "password": "smtp-fictif", "fromAddress": "serelina@example.test" }
        }
    """.trimIndent()

    @OptIn(kotlin.io.path.ExperimentalPathApi::class)
    private fun withFile(content: String?, block: (java.nio.file.Path) -> Unit) {
        val dir = Files.createTempDirectory("options-")
        try {
            val file = dir.resolve("options.json")
            content?.let { file.writeText(it) }
            block(file)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `un fichier valide donne les options, avec les valeurs par defaut`() = withFile(valid) { file ->
        val options = OptionsFile.fromEnvironment(mapOf(OptionsFile.ENV_VAR to file.toString()))
        assertEquals(8080, options.httpPort)
        assertEquals(8081, options.healthPort)
        assertEquals("INFO", options.logLevel)
        assertEquals("http://localhost:8090", options.webOrigin)
        assertFalse(options.toString().contains("mot-de-passe-fictif"))
        assertEquals(SmtpSecurity.TLS, options.mail?.security)
        assertFalse(options.toString().contains("smtp-fictif"))
        assertFalse(options.toString().contains("serelina@example.test"))
    }

    @Test
    fun `un mot de passe SMTP sans chiffrement est refuse`() {
        withFile(valid.replace("\"security\": \"TLS\"", "\"security\": \"NONE\"")) { file ->
            val e = assertFailsWith<InvalidOptionsException> { OptionsFile.read(file) }
            assertFalse(e.message!!.contains("smtp-fictif"), e.message)
        }
        withFile(valid.replace("\"security\": \"TLS\"", "\"security\": \"SSL\"")) { file ->
            assertFailsWith<InvalidOptionsException> { OptionsFile.read(file) }
        }
        withFile(valid.replace("\"fromAddress\": \"serelina@example.test\"", "\"fromAddress\": \"Serelina\"")) { file ->
            assertFailsWith<InvalidOptionsException> { OptionsFile.read(file) }
        }
    }

    @Test
    fun `sans variable, sans fichier, ou avec un fichier invalide, l'app ne demarre pas et ne cite pas le contenu`() {
        assertFailsWith<InvalidOptionsException> { OptionsFile.fromEnvironment(emptyMap()) }
        withFile(null) { file -> assertFailsWith<InvalidOptionsException> { OptionsFile.read(file) } }
        for (content in listOf("hunter2", "[]", """{"database": {"jdbcUrl": "x", "user": "u", "password": "hunter2"}, "inconnu": 1}""")) {
            withFile(content) { file ->
                val e = assertFailsWith<InvalidOptionsException> { OptionsFile.read(file) }
                assertFalse(e.message!!.contains("hunter2"), e.message)
            }
        }
    }

    @Test
    fun `une valeur hors limites est refusee`() {
        withFile(valid.replace("\"webOrigin\": \"http://localhost:8090\"", "\"logLevel\": \"TRACE\"")) { file ->
            assertFailsWith<InvalidOptionsException> { OptionsFile.read(file) }
        }
    }

    @Test
    fun `la cle des tentatives doit faire 32 octets, et n'est jamais affichee`() {
        val short = java.util.Base64.getEncoder().encodeToString(ByteArray(16) { 7 })
        withFile(valid.replace("\"webOrigin\": \"http://localhost:8090\"", "\"webOrigin\": \"http://localhost:8090\", \"attemptsKey\": \"$short\"")) { file ->
            val e = assertFailsWith<InvalidOptionsException> { OptionsFile.read(file) }
            assertFalse(e.message!!.contains(short), e.message)
        }
        val key = java.util.Base64.getEncoder().encodeToString(ByteArray(32) { 9 })
        withFile(valid.replace("\"webOrigin\": \"http://localhost:8090\"", "\"webOrigin\": \"http://localhost:8090\", \"attemptsKey\": \"$key\"")) { file ->
            val options = OptionsFile.read(file)
            assertEquals(32, options.attemptsKeyBytes().size)
            assertFalse(options.toString().contains(key))
        }
    }
}
