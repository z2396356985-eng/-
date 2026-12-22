package com.lingren.app

import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayScaleSaverTest {
    @Test
    fun mapsEnumIndexesBackAndForth() {
        val expected = DisplayScale(
            fontSize = SizeOption.Large,
            buttonSize = SizeOption.Small,
            spacing = SpacingOption.Loose,
        )

        val restored = DisplayScaleSaver.fromIndexes(
            fontSizeIndex = SizeOption.entries.indexOf(expected.fontSize),
            buttonSizeIndex = SizeOption.entries.indexOf(expected.buttonSize),
            spacingIndex = SpacingOption.entries.indexOf(expected.spacing),
        )

        assertEquals(expected, restored)
    }
}
