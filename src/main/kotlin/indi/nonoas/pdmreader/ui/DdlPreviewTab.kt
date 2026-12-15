package indi.nonoas.pdmreader.ui

import github.nonoas.jfx.flat.ui.concurrent.TaskHandler
import javafx.application.Platform
import javafx.beans.value.ObservableValue
import javafx.concurrent.Task
import javafx.scene.control.Label
import javafx.scene.control.Tab
import javafx.scene.layout.StackPane
import org.slf4j.LoggerFactory

internal class DdlPreviewTab(owner: Tab, private val ddlText: ObservableValue<String>) : Tab("DDL") {
    private val active = selectedProperty().and(owner.selectedProperty()).and(owner.tabPaneProperty().isNotNull)
    private var pending: Task<DdlCodeArea>? = null
    private var area: DdlCodeArea? = null

    init {
        isClosable = false
        active.addListener { _, _, selected -> if (selected) showPreview() }
        ddlText.addListener { _, _, _ ->
            reset()
            if (active.get()) showPreview()
        }
        // 批量关闭页签时不会触发 onClosed。
        owner.tabPaneProperty().addListener { _, _, pane -> if (pane == null) reset() }
    }

    private fun showPreview() {
        if (area != null) return
        val task = pending
        if (task == null) {
            content = RoundedContentPane(StackPane(Label("正在准备 DDL…")))
            val ddl = ddlText.value
            if (ddl.isNotEmpty()) prepare(ddl)
            return
        }

        // 切走后保留准备结果，重新选中时再挂到场景中。
        val codeArea = task.value ?: return
        area = codeArea
        content = RoundedContentPane(codeArea.createPane())
        pending = null
    }

    private fun prepare(ddl: String) {
        val task = object : Task<DdlCodeArea>() {
            override fun call(): DdlCodeArea {
                // 后台只构造未挂载的节点，返回后完全交给 JavaFX 线程。
                val codeArea = DdlCodeArea(DdlHighlighter.prepare(ddl))
                if (isCancelled) Platform.runLater { codeArea.dispose() }
                return codeArea
            }
        }
        pending = task
        task.setOnSucceeded {
            if (pending === task && active.get()) showPreview()
        }
        task.setOnFailed {
            if (pending !== task) return@setOnFailed
            pending = null
            LoggerFactory.getLogger(DdlPreviewTab::class.java).error("DDL 预览失败", task.exception)
            content = RoundedContentPane(StackPane(Label("DDL 预览失败，请重新切换页签重试。")))
        }
        TaskHandler.backRun(task)
    }

    private fun reset() {
        pending?.let { task ->
            task.cancel()
            task.value?.dispose()
        }
        pending = null
        area?.dispose()
        area = null
        content = null
    }
}
