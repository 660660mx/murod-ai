package com.murodai.app

import com.murodai.app.ai.model.ModelManager
import org.junit.Assert.assertEquals
import org.junit.Test

class ModelManagerTest {
    @Test fun sanitizeRemovesPathAndUnsafeChars() {
        assertEquals(".._.._evil_name.litertlm", ModelManager.sanitize("../../evil name.litertlm"))
        assertEquals("gemma-3n-E4B.litertlm", ModelManager.sanitize("gemma-3n-E4B.litertlm"))
    }
}
