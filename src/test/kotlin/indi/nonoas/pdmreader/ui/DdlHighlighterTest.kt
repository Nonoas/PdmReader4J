package indi.nonoas.pdmreader.ui

import java.util.concurrent.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DdlHighlighterTest {
    @Test
    fun shouldStopPreparingWhenCancelled() {
        Thread.currentThread().interrupt()
        try {
            assertFailsWith<CancellationException> { DdlHighlighter.prepare("CREATE TABLE T (ID INT);") }
        } finally {
            Thread.interrupted()
        }
    }

    @Test
    fun shouldKeepOffsetsAcrossBlankLinesAndTrailingSpaces() {
        val ddl = "CREATE TABLE T (  \n    \n    ID  INTEGER\n);"
        val document = DdlHighlighter.prepare(ddl)
        assertEquals(ddl, document.text)
        assertEquals(listOf("ddl-type"), document.getStyleOfChar(ddl.indexOf("INTEGER")))
    }

    @Test
    fun shouldHighlightSqlWithoutTreatingIdentifiersOrQuotedValuesAsKeywords() {
        val ddl = """
            CREATE TABLE SAMPLE (
                DATE  NUMBER(22, 8)  NOT NULL,
                NAME  VARCHAR2(64)   DEFAULT 'NOT NULL, it''s 42',
                PRIMARY KEY (DATE, NAME)
            );
        """.trimIndent()
        val document = DdlHighlighter.prepare(ddl)
        assertEquals(ddl, document.text)
        fun checkStyle(text: String, expected: String?) {
            val start = ddl.indexOf(text)
            for (i in text.indices) {
                assertEquals(expected, document.getStyleOfChar(start + i).singleOrNull(), text)
            }
        }
        checkStyle("CREATE", "ddl-keyword")
        checkStyle("DATE", null)
        checkStyle("NUMBER", "ddl-type")
        checkStyle("22", "ddl-number")
        checkStyle("VARCHAR2", "ddl-type")
        checkStyle("DEFAULT", "ddl-keyword")
        checkStyle("'NOT NULL, it''s 42'", "ddl-string")
        checkStyle("PRIMARY", "ddl-keyword")
        checkStyle("KEY", "ddl-keyword")
        checkStyle("(DATE, NAME)", null)
    }
}
