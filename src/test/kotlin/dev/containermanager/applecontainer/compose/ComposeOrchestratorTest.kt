package dev.containermanager.applecontainer.compose

import org.junit.Assert.assertEquals
import org.junit.Test

class ComposeOrchestratorTest {

    @Test
    fun qualifiesSingleLabelAlias() {
        assertEquals("cassandra.myproject.applecontainer", qualifyComposeAlias("cassandra", "myproject.applecontainer"))
    }

    @Test
    fun preservesFullyQualifiedAlias() {
        assertEquals("db.example.test", qualifyComposeAlias("db.example.test", "myproject.applecontainer"))
    }
}