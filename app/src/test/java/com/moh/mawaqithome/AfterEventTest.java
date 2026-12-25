package com.moh.mawaqithome;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class AfterEventTest {
    @Test public void olderSettingsKeepTheirBehaviour() {
        // adhan_return / ret_any_app decide after the adhan and the iqama
        for (String e : new String[]{AfterEvent.ADHAN, AfterEvent.IQAMA}) {
            assertEquals(AfterEvent.LAST_PLAYING, AfterEvent.legacy(e, true, false, 0));    // the defaults
            assertEquals(AfterEvent.LAST, AfterEvent.legacy(e, true, true, 0));
            assertEquals(AfterEvent.HOME, AfterEvent.legacy(e, false, true, 1));
        }
        // quran_after decides after the Quran and all scheduled adhkar
        for (String e : new String[]{AfterEvent.QURAN, AfterEvent.AZKAR, AfterEvent.SLEEP}) {
            assertEquals(AfterEvent.HOME, AfterEvent.legacy(e, true, true, 0));             // the default
            assertEquals(AfterEvent.LAST_PLAYING, AfterEvent.legacy(e, false, false, 1));
            assertEquals(AfterEvent.LAST, AfterEvent.legacy(e, false, true, 1));
        }
    }

    @Test public void lastAppOnlyWhenOneWasThere() {
        assertEquals(AfterEvent.TO_LAST, AfterEvent.target(AfterEvent.LAST_PLAYING, true, true, true, false, false));
        assertEquals(AfterEvent.TO_HOME, AfterEvent.target(AfterEvent.LAST_PLAYING, true, false, true, false, false));
        assertEquals(AfterEvent.TO_LAST, AfterEvent.target(AfterEvent.LAST, true, false, true, false, false));
        assertEquals(AfterEvent.TO_HOME, AfterEvent.target(AfterEvent.LAST, true, false, false, false, false));
        assertEquals(AfterEvent.TO_HOME, AfterEvent.target(AfterEvent.LAST, false, true, true, false, false));
        assertEquals(AfterEvent.TO_HOME, AfterEvent.target(AfterEvent.HOME, true, true, true, true, false));
    }

    @Test public void chosenAppOpensUnlessMissingOrATest() {
        assertEquals(AfterEvent.TO_APP, AfterEvent.target(AfterEvent.APP, false, false, false, true, false));
        assertEquals(AfterEvent.TO_APP, AfterEvent.target(AfterEvent.APP, true, true, true, true, false));
        assertEquals(AfterEvent.TO_HOME, AfterEvent.target(AfterEvent.APP, true, true, true, false, false));
        assertEquals(AfterEvent.TO_HOME, AfterEvent.target(AfterEvent.APP, true, true, true, true, true));
    }

    @Test public void adhkarSetsMapToTheirEvent() {
        assertEquals(AfterEvent.AZKAR, AfterEvent.ofAzkar("ms"));
        assertEquals(AfterEvent.SLEEP, AfterEvent.ofAzkar("sleep"));
        assertEquals(AfterEvent.IQAMA, AfterEvent.ofAzkar("after"));
    }
}
