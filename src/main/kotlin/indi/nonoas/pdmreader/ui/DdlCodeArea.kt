package indi.nonoas.pdmreader.ui

import com.github.vertical_blank.sqlformatter.core.FormatConfig
import com.github.vertical_blank.sqlformatter.core.TokenTypes
import com.github.vertical_blank.sqlformatter.core.Tokenizer
import com.github.vertical_blank.sqlformatter.languages.PlSqlFormatter
import javafx.scene.control.ContextMenu
import javafx.scene.control.MenuItem
import org.fxmisc.flowless.VirtualizedScrollPane
import org.fxmisc.richtext.CodeArea
import org.fxmisc.richtext.model.ReadOnlyStyledDocument
import org.fxmisc.richtext.model.ReadOnlyStyledDocumentBuilder
import org.fxmisc.richtext.model.SegmentOps
import org.fxmisc.richtext.model.SimpleEditableStyledDocument
import org.fxmisc.richtext.model.StyleSpans
import org.fxmisc.richtext.model.StyleSpansBuilder
import java.util.concurrent.CancellationException

internal typealias DdlDocument = ReadOnlyStyledDocument<Collection<String>, String, Collection<String>>

internal class DdlCodeArea(document: DdlDocument) : CodeArea(SimpleEditableStyledDocument(document)) {
    // 菜单和滚动容器只能在 JavaFX 线程中初始化。
    fun createPane(): VirtualizedScrollPane<DdlCodeArea> {
        styleClass.add("ddl-code")
        isEditable = false
        isWrapText = false
        contextMenu = ContextMenu(
            MenuItem("复制").apply {
                disableProperty().bind(selectedTextProperty().map { it.isEmpty() })
                setOnAction { copy() }
            },
            MenuItem("全选").apply { setOnAction { selectAll() } },
        )
        return VirtualizedScrollPane(this).apply { styleClass.add("ddl-pane") }
    }
}

internal object DdlHighlighter {
    private val tokenizer = Tokenizer(
        PlSqlFormatter(FormatConfig.builder().build()).dialectConfig().plusReservedWords("PRIMARY", "KEY")
    )

    fun prepare(ddl: String): DdlDocument {
        val builder = ReadOnlyStyledDocumentBuilder<Collection<String>, String, Collection<String>>(
            SegmentOps.styledTextOps(), emptyList()
        )
        for (line in ddl.lineSequence()) {
            if (Thread.currentThread().isInterrupted) throw CancellationException()
            builder.addParagraph(line, highlightLine(line))
        }
        return builder.build()
    }

    private fun highlightLine(line: String): StyleSpans<Collection<String>> {
        if (line.isBlank()) return StyleSpans.singleton(emptyList(), line.length)
        val spans = StyleSpansBuilder<Collection<String>>()
        val primaryKey = line.trimStart().startsWith("PRIMARY KEY (")
        val column = line.startsWith("    ") && !primaryKey
        for ((index, token) in tokenizer.tokenize(line).withIndex()) {
            val spaces = token.whitespaceBefore.length
            if (spaces > 0) spans.add(emptyList(), spaces)
            val style = when {
                column && index == 1 -> listOf("ddl-type")
                (column && index == 0) || (primaryKey && index >= 2) -> emptyList()
                else -> tokenStyle(token.type)
            }
            spans.add(style, token.value.length)
        }
        val trailing = line.length - line.trimEnd().length
        if (trailing > 0) spans.add(emptyList(), trailing)
        return spans.create()
    }

    private fun tokenStyle(type: TokenTypes): List<String> = when (type) {
        TokenTypes.RESERVED, TokenTypes.RESERVED_TOP_LEVEL,
        TokenTypes.RESERVED_TOP_LEVEL_NO_INDENT, TokenTypes.RESERVED_NEWLINE -> listOf("ddl-keyword")
        TokenTypes.STRING -> listOf("ddl-string")
        TokenTypes.NUMBER -> listOf("ddl-number")
        TokenTypes.BLOCK_COMMENT, TokenTypes.LINE_COMMENT -> listOf("ddl-comment")
        else -> emptyList()
    }
}
