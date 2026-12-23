package io.github.leonardroepcke.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactsTest {
    private val book = listOf(
        ContactNumber("Anna Müller", "+49 151 111"),
        ContactNumber("Anna Müller", "+49 7531 222", primary = true),
        ContactNumber("Annabell Roth", "0151 333"),
        ContactNumber("Bob", "0151 444"),
        ContactNumber("Bob", "0151444"),
        ContactNumber("Mama", "0151 555"),
        ContactNumber("Anna", "0151 666"),
    )

    @Test fun callIsPickedByInitial() {
        val asked = choose(tapBar(State(), "more"), "call")
        assertEquals(Effect.LoadContacts, asked.effect)
        val listed = reduce(asked.copy(effect = null), Event.ContactsLoaded(contactNames(book)))
        assertEquals(Effect.Call("Bob"), choose(choose(listed, "B"), "Bob").effect)
    }

    @Test fun contactNamesAreSortedAndUnique() =
        assertEquals(listOf("Anna", "Anna Müller", "Annabell Roth", "Bob", "Mama"), contactNames(book))

    @Test fun noContactsIsAnError() =
        assertEquals(LineKind.Error, reduce(State(), Event.ContactsLoaded(emptyList())).history.last().kind)

    @Test fun callResultIsLogged() {
        val state = reduce(State().copy(effect = Effect.Call("x")), Event.CallDone(error(callNotFound("x"))))
        assertNull(state.effect)
        assertEquals(Line("call: no contact: x", LineKind.Error), state.history.last())
    }

    @Test fun exactBeatsPrefix() = assertEquals("0151 666", findCallTarget("ANNA", book)?.number)

    @Test fun prefixMatches() = assertEquals("Annabell Roth", findCallTarget("annab", book)?.name)

    @Test fun prefixPicksAlphabeticalFirst() = assertEquals("Anna Müller", findCallTarget("anna m", book)?.name)

    @Test fun wordMatches() = assertEquals("Annabell Roth", findCallTarget("roth", book)?.name)

    @Test fun midWordDoesNotMatch() = assertNull(findCallTarget("oth", book))

    @Test fun notFound() = assertNull(findCallTarget("zoe", book))

    @Test fun blankNotFound() = assertNull(findCallTarget("  ", book))

    @Test fun primaryWins() =
        assertEquals(CallTarget("Anna Müller", "+49 7531 222", choices = 2, primary = true), findCallTarget("müller", book))

    @Test fun duplicateNumbersCountOnce() = assertEquals(CallTarget("Bob", "0151 444"), findCallTarget("bob", book))

    @Test fun messageMentionsChoice() = assertEquals(
        "calling Anna Müller +49 7531 222 (primary of 2 numbers)",
        callMessage(CallTarget("Anna Müller", "+49 7531 222", choices = 2, primary = true), direct = true),
    )

    @Test fun messageFirstOfMany() = assertEquals(
        "dialing Bob 1 (first of 3 numbers)",
        callMessage(CallTarget("Bob", "1", choices = 3), direct = false),
    )

    @Test fun messageForRawNumber() = assertEquals("dialing 0151 777", callMessage(CallTarget("0151 777", "0151 777"), direct = false))

    @Test fun recognisesNumbers() {
        assertTrue(isPhoneNumber("+49 (151) 123-45"))
        assertTrue(isPhoneNumber("*100#"))
        assertFalse(isPhoneNumber("mama"))
        assertFalse(isPhoneNumber("+ -"))
    }
}
