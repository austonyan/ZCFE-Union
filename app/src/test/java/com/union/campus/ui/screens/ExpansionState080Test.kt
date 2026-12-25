package com.union.campus.ui.screens

import com.union.campus.ui.common.canExpandPreview
import com.union.campus.ui.common.expansionStateLabel
import org.junit.Test
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class ExpansionState080Test {
    @Test
    fun todoExpandControlOnlyExistsWhenPreviewIsExceeded() {
        assertFalse(canExpandPreview(itemCount = 0, previewLimit = 3))
        assertFalse(canExpandPreview(itemCount = 3, previewLimit = 3))
        assertTrue(canExpandPreview(itemCount = 4, previewLimit = 3))
    }

    @Test
    fun noticeExpandControlDisappearsWhenUnreadCountFallsToPreviewLimit() {
        assertFalse(canExpandPreview(itemCount = 5, previewLimit = 5, showAll = false))
        assertTrue(canExpandPreview(itemCount = 6, previewLimit = 5, showAll = false))
        assertFalse(canExpandPreview(itemCount = 6, previewLimit = 5, showAll = true))
    }

    @Test
    fun expandedStateUsesStableAccessibleStateLabels() {
        assertTrue(expansionStateLabel(expanded = true) == "已展开")
        assertTrue(expansionStateLabel(expanded = false) == "已收起")
    }
}
