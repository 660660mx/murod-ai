package com.murodai.app

import com.murodai.app.lab.LabFiles
import com.murodai.app.lab.LabTemplates
import org.junit.Assert.assertTrue
import org.junit.Test

class LabFilesTest {
    @Test fun composeInjectsCssAndJs() {
        val html = LabFiles.compose(mapOf(
            LabFiles.HTML to "<html><head></head><body><p>x</p></body></html>",
            LabFiles.CSS to "p{color:red}",
            LabFiles.JS to "console.log(1)",
        ))
        assertTrue(html.contains("<style>\np{color:red}\n</style>"))
        val scriptIdx = html.indexOf("console.log(1)")
        assertTrue(scriptIdx in 1 until html.indexOf("</body>"))
        assertTrue(html.contains("window.onerror"))
    }

    @Test fun allTemplatesHaveHtml() {
        LabTemplates.names.indices.forEach { assertTrue(LabTemplates.get(it)[LabFiles.HTML]!!.contains("<body")) }
    }
}
