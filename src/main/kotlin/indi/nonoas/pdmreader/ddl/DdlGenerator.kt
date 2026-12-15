package indi.nonoas.pdmreader.ddl

import com.github.vertical_blank.sqlformatter.SqlFormatter
import com.github.vertical_blank.sqlformatter.languages.Dialect
import indi.nonoas.pdmreader.model.PdmColumnDetail
import indi.nonoas.pdmreader.model.PdmTableDetails

class DdlGenerator {
    private val formatter = SqlFormatter.of(Dialect.PlSql)

    fun generate(table: PdmTableDetails): String {
        val physicalTableName = table.tableCode?.takeIf { it.isNotBlank() } ?: table.tableName
        val nameWidth = table.columns.maxOfOrNull { it.physicalName.length } ?: 0
        // 逐列格式化类型，保留 PDM 的标识符、默认值表达式和每个字段独占一行的布局。
        val formattedTypes = mutableMapOf<String, String>()
        val types = table.columns.map { column ->
            val rawType = resolveTypeDefinition(column)
            formattedTypes.getOrPut(rawType) { formatter.format(rawType) }
        }
        val typeWidth = types.maxOfOrNull { it.length } ?: 0
        val lines = table.columns.mapIndexed { index, column ->
            val name = column.physicalName.padEnd(nameWidth + 2)
            val type = types[index].padEnd(typeWidth + 2)
            "    $name$type${buildConstraints(column)}".trimEnd()
        }.toMutableList()

        val primaryKeyColumns = table.columns
            .filter { it.pkFlag }
            .sortedBy { it.ordinalPosition }
            .map { it.physicalName }

        if (primaryKeyColumns.isNotEmpty()) {
            lines += "    PRIMARY KEY (${primaryKeyColumns.joinToString(", ")})"
        }

        return buildString {
            append("CREATE TABLE ")
            append(physicalTableName)
            append(" (\n")
            append(lines.joinToString(",\n"))
            append("\n);")
        }
    }

    private val PdmColumnDetail.physicalName: String
        get() = code?.takeIf { it.isNotBlank() } ?: name

    private fun buildConstraints(column: PdmColumnDetail): String = listOfNotNull(
        column.defaultValue?.trim()?.takeIf { it.isNotEmpty() }?.let { "DEFAULT $it" },
        if (column.nullable) null else "NOT NULL",
    ).joinToString(" ")

    private fun resolveTypeDefinition(column: PdmColumnDetail): String {
        val rawType = column.dataType?.trim()
        if (!rawType.isNullOrEmpty()) {
            return rawType
        }

        return when {
            column.precision != null && column.scale != null -> "NUMBER(${column.precision},${column.scale})"
            column.precision != null -> "NUMBER(${column.precision})"
            column.length != null -> "VARCHAR2(${column.length})"
            else -> "VARCHAR2(255)"
        }
    }
}
