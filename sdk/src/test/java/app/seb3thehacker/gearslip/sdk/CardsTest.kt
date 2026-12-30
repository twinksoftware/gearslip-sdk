package app.seb3thehacker.gearslip.sdk

import org.junit.Assert.assertEquals
import org.junit.Test

class CardsTest {
    @Test
    fun readsEveryAnswerGearslipGives() {
        assertEquals(CardResult.SHOWN, CardResult.of("shown"))
        assertEquals(CardResult.SHOWN_WITHOUT_PICTURE, CardResult.of("shown_without_picture"))
        assertEquals(CardResult.REMOVED, CardResult.of("removed"))
        assertEquals(CardResult.OFF, CardResult.of("off"))
        assertEquals(CardResult.EMPTY, CardResult.of("empty"))
    }

    @Test
    fun anythingElseIsUnavailable() {
        assertEquals(CardResult.UNAVAILABLE, CardResult.of(null))
        assertEquals(CardResult.UNAVAILABLE, CardResult.of("later"))
    }
}
