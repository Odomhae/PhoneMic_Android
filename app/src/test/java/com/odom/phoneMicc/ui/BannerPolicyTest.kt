package com.odom.phoneMicc.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class BannerPolicyTest {

    @Test
    fun micOff_unlocked_showsAndLoads() {
        assertEquals(BannerPolicy(visible = true, allowLoad = true), bannerPolicy(micOn = false, locked = false))
    }

    @Test
    fun micOn_showsButNoNewLoads() {
        assertEquals(BannerPolicy(visible = true, allowLoad = false), bannerPolicy(micOn = true, locked = false))
    }

    @Test
    fun locked_hidesBanner_toPreventAccidentalClicks() {
        assertEquals(BannerPolicy(visible = false, allowLoad = false), bannerPolicy(micOn = true, locked = true))
    }
}
