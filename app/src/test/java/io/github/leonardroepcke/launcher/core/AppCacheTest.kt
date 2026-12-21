package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class AppCacheTest {
    @Test fun roundTripKeepsAppsAndNames() {
        val apps = withUniqueNames(testApps + App("Clock", "a.clock", "Main") + App("Clock", "b.clock", "Main"))
        assertEquals(apps, decodeApps(encodeApps(apps)))
    }

    @Test fun separatorsInLabelsAreFlattened() {
        val decoded = decodeApps(encodeApps(listOf(App("Odd\tName\nApp", "x.odd", "Main"))))
        assertEquals(listOf(App("Odd Name App", "x.odd", "Main")), decoded)
    }

    @Test fun categorySurvivesTheCache() {
        val game = App("Chess", "x.chess", "Main", category = "games")
        assertEquals(listOf(game), decodeApps(encodeApps(listOf(game))))
    }

    @Test fun cacheFromOlderVersionLoads() =
        assertEquals(listOf(App("Chess", "x.chess", "Main")), decodeApps("Chess\tx.chess\tMain"))

    @Test fun brokenRowsAreSkipped() = assertEquals(emptyList<App>(), decodeApps("only-label\n\nlabel\t\tMain"))

    @Test fun emptyTextIsEmptyList() = assertEquals(emptyList<App>(), decodeApps(""))
}

class UniqueNamesTest {
    private fun referenceUniqueNames(apps: List<App>): List<App> {
        val ordered = apps.sortedWith(compareBy({ commandName(it.label) }, { it.packageName }, { it.activityName }))
        val named = ordered.fold(Pair(emptyList<App>(), emptySet<String>())) { (done, taken), app ->
            val base = commandName(app.label)
            val name = generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base-$it" }.first { it !in taken }
            Pair(done + app.copy(name = name), taken + name)
        }
        return named.first
    }

    private fun randomApps(random: Random): List<App> {
        val labels = listOf("Clock", "clock", "Clock 2", "Maps", "Google Maps", "google  maps", "Files", "File", "Signal")
        return List(random.nextInt(0, 40)) {
            App(labels.random(random), "pkg.${random.nextInt(0, 6)}", "Activity${random.nextInt(0, 3)}")
        }
    }

    @Test fun matchesReferenceOnRandomAppLists() {
        val random = Random(42)
        repeat(500) {
            val apps = randomApps(random)
            assertEquals(referenceUniqueNames(apps), withUniqueNames(apps))
        }
    }

    @Test fun resolutionIsUnchangedOnRandomAppLists() {
        val random = Random(7)
        repeat(200) {
            val apps = randomApps(random)
            val config = Config(shown = apps.map { it.key }.toSet())
            val reference = referenceUniqueNames(apps)
            val fast = withUniqueNames(apps)
            listOf("clock", "clock-2", "c", "google-maps", "g", "file", "fi", "sig", "x").forEach { query ->
                assertEquals(resolveApp(query, reference, config), resolveApp(query, fast, config))
            }
        }
    }
}
