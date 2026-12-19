package com.svaug.todo

import com.sun.net.httpserver.HttpServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress

/** Vérifications lancées automatiquement par le robot GitHub : si l'une échoue, rien n'est publié. */
class TasksTest {
    private val abc = State(listOf("Valise"), listOf(Task("1", DAY, "A"), Task("2", PRO, "B", done = true), Task("3", "Valise", "C")))

    private fun State.run(vararg ops: String) = ops.fold(this) { s, o -> s.apply(JSONObject(o)) }

    @Test fun enregistrerPuisRelire() = assertEquals(abc, State.fromJson(abc.toJson()))

    @Test fun uneTacheParLigneSansPuces() = assertEquals(
        listOf("Appeler Paul", "Relire le contrat", "Note", "Payer", "Budget", "2.5 kg de pommes", "Simple"),
        Tasks.parse("# Pro\n- Appeler Paul\n* [ ] Relire le contrat\n\n• Note\n1. Payer\n- **Budget**\n2.5 kg de pommes\n☐ Simple\n"),
    )

    @Test fun uneSeuleLigneResteTelleQuelle() = assertEquals(listOf("#1 du jour"), Tasks.parse("#1 du jour"))

    @Test fun ajouterDeuxFoisLaMemeNAjouteQuUneTache() {
        val op = """{"op":"add","id":"9","list":"du JOUR","text":"X"}"""
        val s = abc.run(op, op)
        assertEquals(4, s.tasks.size)
        assertEquals(DAY, s.tasks.last().list)
    }

    @Test fun cocherNeChangeRienDAutre() =
        assertEquals(Task("1", DAY, "A", true), abc.run("""{"op":"set","id":"1","done":true}""").tasks[0])

    @Test fun listesSpecifiques() {
        val s = abc.run("""{"op":"addList","list":"Courses"}""", """{"op":"renameList","list":"Valise","to":"Ski"}""", """{"op":"set","id":"1","list":"Courses"}""")
        assertEquals(listOf("Ski", "Courses"), s.lists)
        assertEquals(listOf("Courses", PRO, "Ski"), s.tasks.map { it.list })
        assertEquals(State(listOf("Courses"), s.tasks.take(2)), s.run("""{"op":"delList","list":"Ski"}"""))
    }

    @Test fun annulerRemetChaqueTacheASaPlace() {
        for (removed in listOf(setOf("1"), setOf("3"), setOf("1", "2"), setOf("1", "3"), setOf("1", "2", "3"))) {
            var n = 10
            val undo = Tasks.undo(abc.tasks, removed) { "${n++}" }
            val left = abc.copy(tasks = abc.tasks.filterNot { it.id in removed })
            assertEquals(listOf("A", "B", "C"), undo.fold(left) { s, o -> s.apply(o) }.tasks.map { it.text })
        }
    }

    @Test fun comparerLesVersions() {
        assertTrue(Tasks.isNewer("1.10.0", "1.9.0"))
        assertTrue(Tasks.isNewer("v1.0.1", "1.0"))
        assertFalse(Tasks.isNewer("1.0.0", "1.0.0"))
        assertFalse(Tasks.isNewer("1.0.0", "1.1.0"))
    }

    @Test fun echangeAvecRedirectionCommeChezGoogle() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var received = ""
        server.createContext("/exec") { e ->
            received = e.requestBody.reader().readText()
            e.responseHeaders.add("Location", "http://127.0.0.1:${server.address.port}/reponse")
            e.sendResponseHeaders(302, -1); e.close()
        }
        server.createContext("/reponse") { e ->
            val body = abc.toJson().put("ok", true).toString().toByteArray()
            e.sendResponseHeaders(200, body.size.toLong()); e.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            assertEquals(abc, Sync.exchange("http://127.0.0.1:${server.address.port}/exec", listOf(JSONObject("""{"op":"del","id":"é"}"""))))
            assertEquals("é", JSONObject(received).getJSONArray("ops").getJSONObject(0).getString("id"))
        } finally { server.stop(0) }
    }
}
