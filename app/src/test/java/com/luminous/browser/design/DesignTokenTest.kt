package com.luminous.browser.design

import com.luminous.browser.ui.theme.Dimens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Structural rules for the design tokens: one 4 dp spacing ladder, one radius scale, motion that
 * stays out of the way, and touch targets that stay honest.
 */
class DesignTokenTest {

    private val spacingLadder = listOf(
        Dimens.SPACE_XS, Dimens.SPACE_SM, Dimens.SPACE_MD, Dimens.SPACE_LG,
        Dimens.SPACE_XL, Dimens.SPACE_XXL, Dimens.SPACE_3XL, Dimens.SPACE_4XL
    )

    @Test
    fun spacingIsAStrictFourDpLadder() {
        assertEquals("spacing scale changed shape; update layouts deliberately", 8, spacingLadder.size)
        spacingLadder.forEach { value ->
            assertEquals("$value dp is off the 4 dp ladder", 0, value % 4)
            assertTrue("$value dp must be positive", value > 0)
        }
        assertEquals(spacingLadder.sorted(), spacingLadder)
        assertEquals(spacingLadder.distinct(), spacingLadder)
    }

    @Test
    fun radiusScaleIncreasesAndIsUnique() {
        val radii = listOf(
            Dimens.RADIUS_XS, Dimens.RADIUS_SM, Dimens.RADIUS_MD,
            Dimens.RADIUS_LG, Dimens.RADIUS_XL, Dimens.RADIUS_SHEET
        )
        assertEquals(radii.sorted(), radii)
        assertEquals(radii.distinct(), radii)
        assertTrue("radius must stay subtle: ${radii.max()}", radii.max() <= 32)
    }

    @Test
    fun touchTargetsRespectThePlatformMinimum() {
        assertEquals("Android's minimum accessible touch target is 48 dp", 48, Dimens.TOUCH_TARGET_MIN)
        assertTrue("primary buttons must be at least 48 dp tall", Dimens.PRIMARY_BUTTON_HEIGHT >= 48)
        assertTrue(
            "icon buttons may not exceed the touch minimum",
            Dimens.ICON_BUTTON_SIZE in 40..Dimens.TOUCH_TARGET_MIN
        )
        assertTrue("pills must be comfortably tappable", Dimens.CONTROL_HEIGHT >= 44)
        assertTrue("the address field must be comfortably tappable", Dimens.ADDRESS_FIELD_HEIGHT >= 44)
    }

    @Test
    fun iconsStaySmallerThanTheirContainers() {
        assertTrue(Dimens.ICON_SM < Dimens.ICON_MD)
        assertTrue(Dimens.ICON_MD < Dimens.ICON_LG)
        assertTrue(Dimens.ICON_LG <= Dimens.ICON_BUTTON_SIZE)
    }

    @Test
    fun motionStaysLightweight() {
        assertTrue(Dimens.MOTION_FAST < Dimens.MOTION_STANDARD)
        assertTrue(Dimens.MOTION_STANDARD <= Dimens.MOTION_SHEET)
        assertTrue("animations must stay under 300 ms", Dimens.MOTION_SHEET <= 300)
        assertTrue(Dimens.MOTION_FAST >= 100)
    }

    @Test
    fun hairlinesAndShadowsStaySubtle() {
        assertEquals(1, Dimens.HAIRLINE)
        assertTrue("card elevation is a hint, not a drop shadow", Dimens.ELEVATION_CARD <= 2)
        assertTrue("floating elevation is reserved for toolbars", Dimens.ELEVATION_FLOATING <= 8)
    }

    @Test
    fun tabletWidthCeilingsAreSanelyBounded() {
        assertTrue(Dimens.SHEET_MAX_WIDTH >= 480 && Dimens.SHEET_MAX_WIDTH <= 720)
        assertEquals(Dimens.SHEET_MAX_WIDTH, Dimens.CONTENT_MAX_WIDTH)
    }
}
