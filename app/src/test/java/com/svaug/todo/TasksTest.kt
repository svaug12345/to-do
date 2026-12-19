package com.svaug.todo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Vérifications lancées automatiquement par le robot GitHub : si l'une échoue, rien n'est publié. */
class TasksTest {
    private val abc = listOf(Task(1, "A", false), Task(2, "B", true, done = true), Task(3, "C", false))

    @Test fun enregistrerPuisRelire() = assertEquals(abc, Tasks.fromJson(Tasks.toJson(abc)))

    @Test fun uneTacheParLigneSansPuces() = assertEquals(
        listOf("Appeler Paul", "Relire le contrat", "Note", "Payer", "Budget", "2.5 kg de pommes", "Simple"),
        Tasks.parse("# Pro\n- Appeler Paul\n* [ ] Relire le contrat\n\n• Note\n1. Payer\n- **Budget**\n2.5 kg de pommes\n☐ Simple\n"),
    )

    @Test fun uneSeuleLigneResteTelleQuelle() = assertEquals(listOf("#1 du jour"), Tasks.parse("#1 du jour"))

    @Test fun texteVide() = assertTrue(Tasks.parse("  \n - \n").all { it.isNotBlank() })

    @Test fun annulerRemetChaqueTacheASaPlace() {
        val (left, removed) = Tasks.remove(abc, setOf(1, 3))
        assertEquals(listOf(abc[1]), left)
        assertEquals(abc, Tasks.restore(left, removed))
    }

    @Test fun comparerLesVersions() {
        assertTrue(Tasks.isNewer("1.10.0", "1.9.0"))
        assertTrue(Tasks.isNewer("v1.0.1", "1.0"))
        assertFalse(Tasks.isNewer("1.0.0", "1.0.0"))
        assertFalse(Tasks.isNewer("1.0.0", "1.1.0"))
    }
}
