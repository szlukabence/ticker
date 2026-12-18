package dev.ticker.converter.core.math

import dev.ticker.converter.core.model.RateSnapshot
import dev.ticker.converter.fixtures.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class OfferCheckTest {
    private fun snap(czk: String) = RateSnapshot(
        mapOf("HUF" to BigDecimal.ONE, "CZK" to BigDecimal(czk)), emptyMap(), emptyMap(), Fixtures.T0,
    )
    private val daily = snap("15.8")
    private val round = snap("100")

    private fun check(offer: String?, price: String? = "100", fee: Int = 200, s: RateSnapshot? = round, code: String? = "HUF") =
        OfferCheck.evaluate(price?.let(::BigDecimal), "CZK", offer?.let(::BigDecimal), code, fee, s)

    private fun advice(v: OfferVerdict) = v as OfferVerdict.Advice
    private fun assertAdvice(pay: PayIn, saves: Int, v: OfferVerdict) {
        assertEquals(pay, advice(v).pay)
        assertEquals(0, BigDecimal(saves).compareTo(advice(v).saves))
    }

    @Test fun terminalDearerThanTheCard() {
        val v = check("20900", price = "1250", s = daily)
        assertAdvice(PayIn.LOCAL, 755, v)
        assertEquals(580, advice(v).markupBps)
    }

    @Test fun edgesOfAboutTheSame() {
        assertEquals(PayIn.EITHER, advice(check("10251")).pay)
        assertEquals(PayIn.EITHER, advice(check("10149")).pay)
        assertAdvice(PayIn.LOCAL, 52, check("10252"))
        assertAdvice(PayIn.OFFERED, 52, check("10148"))
    }

    @Test fun zeroFee() {
        val v = check("10300", fee = 0)
        assertAdvice(PayIn.LOCAL, 300, v)
        assertEquals(300, advice(v).markupBps)
    }

    @Test fun oddOffers() {
        advice(check("8000"))
        advice(check("15000"))
        assertEquals(OfferVerdict.Odd, check("7999"))
        assertEquals(OfferVerdict.Odd, check("15001"))
    }

    @Test fun thousandsDotReadAsDecimalIsOdd() =
        assertEquals(OfferVerdict.Odd, check("20.900", price = "1250", s = daily))

    @Test fun missingInput() {
        for (s in listOf(round, null)) {
            assertEquals(OfferVerdict.Incomplete, check("10000", price = null, s = s))
            assertEquals(OfferVerdict.Incomplete, check(null, s = s))
            assertEquals(OfferVerdict.Incomplete, check("10000", code = null, s = s))
        }
    }

    @Test fun noRates() {
        assertEquals(OfferVerdict.NoRates, check("10000", s = null))
        assertEquals(OfferVerdict.NoPair, check("10000", code = "XXX"))
    }
}
