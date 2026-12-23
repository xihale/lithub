package com.lithub.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReducedMotionResolverTest {

    @Test
    fun `isSystemAnimatorScaleDisabled treats zero and negative values as reduced motion`() {
        assertTrue(isSystemAnimatorScaleDisabled(0f))
        assertTrue(isSystemAnimatorScaleDisabled(-0f))
        assertTrue(isSystemAnimatorScaleDisabled(-1f))
        assertFalse(isSystemAnimatorScaleDisabled(0.5f))
        assertFalse(isSystemAnimatorScaleDisabled(1f))
        assertFalse(isSystemAnimatorScaleDisabled(2f))
        assertFalse(isSystemAnimatorScaleDisabled(Float.NaN))
        assertFalse(isSystemAnimatorScaleDisabled(Float.POSITIVE_INFINITY))
    }

    @Test
    fun `resolveEffectiveReducedMotion returns true when either in-app or system flag is enabled`() {
        assertFalse(
            resolveEffectiveReducedMotion(
                inAppReducedMotion = false,
                systemAnimatorScaleZero = false,
            ),
        )
        assertTrue(
            resolveEffectiveReducedMotion(
                inAppReducedMotion = true,
                systemAnimatorScaleZero = false,
            ),
        )
        assertTrue(
            resolveEffectiveReducedMotion(
                inAppReducedMotion = false,
                systemAnimatorScaleZero = true,
            ),
        )
        assertTrue(
            resolveEffectiveReducedMotion(
                inAppReducedMotion = true,
                systemAnimatorScaleZero = true,
            ),
        )
    }
}
