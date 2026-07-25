package fi.tuska.beerclock.bac

import fi.tuska.beerclock.settings.Gender
import fi.tuska.beerclock.settings.UserPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours

/**
 * Reference values, hand-verified against literature in the 2026-07 code
 * review: alcohol density 789 g/L, Vd multipliers 0.71 (male) / 0.58
 * (female), burn-off β = 0.15 g/L/h, 12 g of alcohol per Finnish standard
 * unit. Sanity fixture: 0.33 l × 4.6 % ≈ 1.0 Finnish unit.
 */
class BacFormulasTest {

    private val prefs = UserPreferences() // 70 kg male, 12 g/unit

    @Test
    fun alcoholAmountFromQuantityAndAbv() {
        // 33 cl of 4.6% beer
        assertEquals(0.01518, BacFormulas.getAlcoholLiters(33.0, 4.6), 1e-9)
        assertEquals(11.977, BacFormulas.getAlcoholGrams(33.0, 4.6), 0.001)
    }

    @Test
    fun standardBeerIsOneFinnishUnit() {
        val units = BacFormulas.getUnitsFromDisplayQuantityAbv(33.0, 4.6, prefs)
        assertEquals(1.0, units, 0.01)
    }

    @Test
    fun unitsFromAlcoholWeight() {
        assertEquals(1.0, BacFormulas.getUnitsFromAlcoholWeight(12.0, prefs), 1e-9)
    }

    @Test
    fun volumeOfDistribution() {
        assertEquals(49.7, BacFormulas.volumeOfDistribution(70.0, Gender.MALE.volumeOfDistributionMultiplier), 1e-9)
        assertEquals(34.8, BacFormulas.volumeOfDistribution(60.0, Gender.FEMALE.volumeOfDistributionMultiplier), 1e-9)
    }

    @Test
    fun burnOffRateFollowsBeta() {
        // β = 0.15 g/L/h × Vd
        assertEquals(7.455, BacFormulas.alcoholBurnOffRate(49.7), 1e-9)
    }

    @Test
    fun burnOffOverTime() {
        val rate = BacFormulas.alcoholBurnOffRate(49.7)
        assertEquals(10.0 - 7.455, BacFormulas.burnOffAlcohol(10.0, 1.hours, rate), 1e-9)
        // Never negative
        assertEquals(0.0, BacFormulas.burnOffAlcohol(10.0, 10.hours, rate), 1e-9)
    }

    @Test
    fun bloodAlcoholConcentration() {
        // 11.977 g in 49.7 L of distribution ≈ 0.241 per mille
        assertEquals(0.241, BacFormulas.bloodAlcoholConcentration(11.977, prefs), 0.001)
        // Inverse
        assertEquals(
            11.977,
            BacFormulas.alcoholGramsWhenBacIs(
                BacFormulas.bloodAlcoholConcentration(11.977, prefs),
                prefs
            ),
            1e-9
        )
    }

    @Test
    fun sqlUnitMultiplierMatchesUnitFormula() {
        // Multiplier applied in SQL as quantity_liters * abv_fraction * m; see
        // countUnitsByTime in DrinkRecord.sq. For default prefs m = 789 / 12.
        val m = prefs.alcoholAbvLitersToUnitMultiplier
        assertEquals(789.0 / 12.0, m, 1e-9)
        // 0.33 L at abv fraction 0.046 ≈ one unit
        assertEquals(1.0, 0.33 * 0.046 * m, 0.01)
    }

    @Test
    fun timeToBurnIsInverseOfBurnRate() {
        val rate = BacFormulas.alcoholBurnOffRate(49.7)
        val time = BacFormulas.timeToBurnAlcohol(12.0, rate)
        assertEquals(12.0, BacFormulas.alcoholBurnedDuring(time, rate), 1e-9)
    }
}
