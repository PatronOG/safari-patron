package safaripatron.sparkling

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SparklingNameTest {
    @Test fun plainLabel() {
        assertEquals("Wumpa", SparklingName.parse("SPARKLING Wumpa"))
        assertEquals("Foxtrot", SparklingName.parse("SPARKLING Foxtrot"))
    }

    @Test fun extrasAfterTheNameAreIgnored() {
        assertEquals("Wumpa", SparklingName.parse("SPARKLING Wumpa zZz"))
        assertEquals("Wumpa", SparklingName.parse("SPARKLING Wumpa ✦ 12m"))
        assertEquals("Wumpa", SparklingName.parse("sparkling wumpa ZZZ"))
    }

    @Test fun capturingAndOtherLabelsAreNotSparklings() {
        assertNull(SparklingName.parse("CAPTURING SPARKLING Wumpa"))
        assertNull(SparklingName.parse("Wumpa zZz"))
        assertNull(SparklingName.parse("SPARKLING"))
    }

    @Test fun everyKnownCritterIsReadBack() {
        for (c in safaripatron.data.Critters.all)
            assertEquals(c.name, SparklingName.parse("SPARKLING ${c.name} zZz"))
    }

    @Test fun anUnknownCritterKeepsItsFirstWord() {
        assertEquals("Newcritter", SparklingName.parse("SPARKLING Newcritter zZz"))
    }
}
