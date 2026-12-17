package com.example.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.example.model.CodeLanguage
import com.example.ui.theme.SyntaxColorPalette
import org.json.JSONArray
import org.json.JSONObject

object SyntaxHighlighter {
    private val commonKeywords = mapOf(
        CodeLanguage.PYTHON to setOf(
            "def", "class", "import", "from", "as", "return", "if", "elif", "else",
            "for", "while", "in", "not", "and", "or", "is", "try", "except",
            "finally", "with", "lambda", "yield", "pass", "break", "continue",
            "True", "False", "None", "async", "await", "print", "input", "len", "range"
        ),
        CodeLanguage.R to setOf(
            "function", "return", "if", "else", "for", "while", "repeat", "in",
            "next", "break", "TRUE", "FALSE", "NULL", "NA", "Inf", "NaN",
            "library", "require", "cat", "print", "c", "sum", "mean"
        ),
        CodeLanguage.JAVASCRIPT to setOf(
            "const", "let", "var", "function", "return", "if", "else", "for",
            "while", "switch", "case", "break", "continue", "try", "catch",
            "finally", "async", "await", "import", "export", "default", "new",
            "class", "extends", "true", "false", "null", "undefined", "console"
        ),
        CodeLanguage.TYPESCRIPT to setOf(
            "interface", "type", "enum", "implements", "const", "let", "var",
            "function", "return", "if", "else", "for", "while", "switch", "case",
            "try", "catch", "async", "await", "import", "export", "default",
            "new", "class", "extends", "string", "number", "boolean", "any",
            "void", "true", "false", "null", "undefined", "console"
        ),
        CodeLanguage.REACT to setOf(
            "const", "let", "var", "function", "return", "if", "else", "for",
            "import", "export", "default", "from", "true", "false", "null",
            "React", "useState", "useEffect", "useMemo", "useRef", "className", "onClick"
        ),
        CodeLanguage.JAVA to setOf(
            "public", "private", "protected", "class", "interface", "extends",
            "implements", "static", "final", "void", "return", "if", "else",
            "for", "while", "switch", "case", "new", "import", "package",
            "try", "catch", "throw", "throws", "true", "false", "null",
            "int", "double", "boolean", "char", "long", "String", "System"
        ),
        CodeLanguage.C to setOf(
            "int", "char", "float", "double", "void", "long", "short", "unsigned",
            "signed", "struct", "typedef", "enum", "return", "if", "else", "for",
            "while", "do", "switch", "case", "break", "continue", "sizeof",
            "const", "static", "NULL", "printf", "scanf"
        ),
        CodeLanguage.CPP to setOf(
            "int", "char", "float", "double", "void", "bool", "auto", "class",
            "struct", "public", "private", "protected", "namespace", "using",
            "return", "if", "else", "for", "while", "switch", "case", "new",
            "delete", "const", "virtual", "override", "template", "typename",
            "true", "false", "nullptr", "std", "cout", "endl", "vector", "string"
        ),
        CodeLanguage.CSHARP to setOf(
            "using", "namespace", "class", "struct", "interface", "public", "private",
            "protected", "static", "void", "return", "if", "else", "for", "foreach",
            "while", "switch", "case", "new", "var", "int", "string", "bool",
            "double", "true", "false", "null", "async", "await", "System", "Console"
        ),
        CodeLanguage.GO to setOf(
            "package", "import", "func", "return", "var", "const", "type", "struct",
            "interface", "if", "else", "for", "range", "switch", "case", "default",
            "go", "defer", "chan", "select", "make", "len", "true", "false", "nil", "fmt"
        ),
        CodeLanguage.RUST to setOf(
            "fn", "let", "mut", "const", "static", "struct", "enum", "impl", "trait",
            "pub", "use", "mod", "match", "if", "else", "for", "in", "while", "loop",
            "return", "true", "false", "Some", "None", "Ok", "Err", "i32", "u32", "String"
        ),
        CodeLanguage.SCALA to setOf(
            "object", "class", "case", "trait", "extends", "with", "def", "val", "var",
            "if", "else", "for", "yield", "match", "return", "import", "package",
            "true", "false", "null", "Unit", "Int", "String", "Array", "println"
        ),
        CodeLanguage.DART to setOf(
            "void", "main", "var", "final", "const", "class", "extends", "implements",
            "if", "else", "for", "in", "while", "switch", "case", "return", "import",
            "async", "await", "Future", "int", "double", "String", "bool", "List", "Map",
            "true", "false", "null", "print"
        ),
        CodeLanguage.RUBY to setOf(
            "def", "end", "class", "module", "if", "elsif", "else", "unless", "case",
            "when", "while", "until", "for", "in", "do", "begin", "rescue", "ensure",
            "return", "yield", "true", "false", "nil", "puts", "print", "require"
        ),
        CodeLanguage.PHP to setOf(
            "echo", "print", "function", "return", "class", "public", "private",
            "protected", "static", "if", "elseif", "else", "for", "foreach", "as",
            "while", "switch", "case", "new", "try", "catch", "array", "true", "false", "null"
        ),
        CodeLanguage.SWIFT to setOf(
            "let", "var", "func", "return", "struct", "class", "enum", "protocol",
            "extension", "if", "else", "guard", "for", "in", "while", "switch", "case",
            "import", "true", "false", "nil", "Int", "Double", "String", "Bool", "print"
        ),
        CodeLanguage.SQL to setOf(
            "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "SET",
            "DELETE", "CREATE", "TABLE", "ALTER", "DROP", "JOIN", "INNER", "LEFT",
            "RIGHT", "ON", "GROUP", "BY", "ORDER", "ASC", "DESC", "LIMIT",
            "PRIMARY", "KEY", "INTEGER", "TEXT", "NOT", "NULL", "AND", "OR", "AS"
        ),
        CodeLanguage.CSS to setOf(
            "display", "flex", "grid", "color", "background", "border", "border-radius",
            "padding", "margin", "font-size", "font-family", "font-weight", "width",
            "height", "min-height", "max-width", "align-items", "justify-content",
            "gap", "position", "top", "left", "right", "bottom", "cursor", "transition"
        ),
        CodeLanguage.JSON to setOf("true", "false", "null"),
        CodeLanguage.HTML to emptySet()
    )

    fun highlight(
        code: String,
        language: CodeLanguage,
        palette: SyntaxColorPalette
    ): AnnotatedString {
        if (code.isEmpty()) return AnnotatedString("")
        val builder = AnnotatedString.Builder(code)

        // Highlight numbers
        Regex("\\b\\d+(?:\\.\\d+)?\\b").findAll(code).forEach { match ->
            builder.addStyle(
                SpanStyle(color = palette.number),
                match.range.first,
                match.range.last + 1
            )
        }

        // Highlight language-specific tokens
        when (language) {
            CodeLanguage.HTML -> {
                Regex("</?[a-zA-Z0-9\\-]+|/?\\s*>").findAll(code).forEach { match ->
                    builder.addStyle(
                        SpanStyle(color = palette.typeOrTag, fontWeight = FontWeight.Medium),
                        match.range.first,
                        match.range.last + 1
                    )
                }
                Regex("\\b[a-zA-Z\\-]+(?=\\s*=)").findAll(code).forEach { match ->
                    builder.addStyle(
                        SpanStyle(color = palette.function),
                        match.range.first,
                        match.range.last + 1
                    )
                }
            }

            CodeLanguage.CSS -> {
                Regex("[.#][a-zA-Z_][a-zA-Z0-9_\\-]*").findAll(code).forEach { match ->
                    builder.addStyle(
                        SpanStyle(color = palette.typeOrTag, fontWeight = FontWeight.Medium),
                        match.range.first,
                        match.range.last + 1
                    )
                }
                Regex("@[a-zA-Z\\-]+").findAll(code).forEach { match ->
                    builder.addStyle(
                        SpanStyle(color = palette.keyword),
                        match.range.first,
                        match.range.last + 1
                    )
                }
            }

            else -> {
                val keywords = commonKeywords[language].orEmpty()
                if (keywords.isNotEmpty()) {
                    val wordRegex = Regex("\\b[A-Za-z_][A-Za-z0-9_]*\\b")
                    wordRegex.findAll(code).forEach { match ->
                        val token = match.value
                        val matched = if (language == CodeLanguage.SQL) {
                            keywords.contains(token.uppercase())
                        } else {
                            keywords.contains(token)
                        }
                        if (matched) {
                            builder.addStyle(
                                SpanStyle(color = palette.keyword, fontWeight = FontWeight.Medium),
                                match.range.first,
                                match.range.last + 1
                            )
                        }
                    }
                }
                if (language == CodeLanguage.REACT) {
                    Regex("</?[A-Za-z0-9]+|/?\\s*>").findAll(code).forEach { match ->
                        builder.addStyle(
                            SpanStyle(color = palette.typeOrTag, fontWeight = FontWeight.Medium),
                            match.range.first,
                            match.range.last + 1
                        )
                    }
                }
                // Preprocessor directives for C / C++
                if (language == CodeLanguage.C || language == CodeLanguage.CPP) {
                    Regex("#[a-zA-Z_]+").findAll(code).forEach { match ->
                        builder.addStyle(
                            SpanStyle(color = palette.keyword),
                            match.range.first,
                            match.range.last + 1
                        )
                    }
                }
                // Function calls
                Regex("\\b([a-zA-Z_][a-zA-Z0-9_]*)\\s*(?=\\()").findAll(code).forEach { match ->
                    val nameGroup = match.groups[1] ?: return@forEach
                    val token = nameGroup.value
                    if (token !in commonKeywords[language].orEmpty()) {
                        builder.addStyle(
                            SpanStyle(color = palette.function),
                            nameGroup.range.first,
                            nameGroup.range.last + 1
                        )
                    }
                }
            }
        }

        // Strings (override inner tokens)
        Regex("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'|`([^`\\\\]|\\\\.)*`").findAll(code).forEach { match ->
            builder.addStyle(
                SpanStyle(color = palette.string),
                match.range.first,
                match.range.last + 1
            )
        }

        // Comments (override everything inside comments)
        val commentPatterns = when (language) {
            CodeLanguage.PYTHON, CodeLanguage.R, CodeLanguage.RUBY -> listOf(Regex("#[^\\n]*"))
            CodeLanguage.PHP -> listOf(Regex("//[^\\n]*"), Regex("#[^\\n]*"), Regex("/\\*[\\s\\S]*?\\*/"))
            CodeLanguage.SQL -> listOf(Regex("--[^\\n]*"), Regex("/\\*[\\s\\S]*?\\*/"))
            CodeLanguage.HTML -> listOf(Regex("<!--[\\s\\S]*?-->"))
            CodeLanguage.CSS -> listOf(Regex("/\\*[\\s\\S]*?\\*/"))
            CodeLanguage.JSON -> emptyList()
            else -> listOf(Regex("//[^\\n]*"), Regex("/\\*[\\s\\S]*?\\*/"))
        }
        commentPatterns.forEach { regex ->
            regex.findAll(code).forEach { match ->
                builder.addStyle(
                    SpanStyle(color = palette.comment),
                    match.range.first,
                    match.range.last + 1
                )
            }
        }

        return builder.toAnnotatedString()
    }

    fun visualTransformation(
        language: CodeLanguage,
        palette: SyntaxColorPalette
    ): VisualTransformation = VisualTransformation { text ->
        TransformedText(
            highlight(text.text, language, palette),
            OffsetMapping.Identity
        )
    }

    fun formatCode(code: String, language: CodeLanguage): String {
        if (language == CodeLanguage.JSON) {
            val trimmed = code.trim()
            return try {
                if (trimmed.startsWith("[")) JSONArray(trimmed).toString(2)
                else JSONObject(trimmed).toString(2)
            } catch (_: Exception) {
                code
            }
        }
        if (language == CodeLanguage.PYTHON || language == CodeLanguage.RUBY) {
            return code.lines().joinToString("\n") { it.trimEnd() }
        }
        // Brace-based auto-indentation for C-family, JS/TS/React, Go, Rust, Scala, Dart, PHP, Swift, CSS
        var indent = 0
        val out = mutableListOf<String>()
        code.lines().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("}") || trimmed.startsWith("]")) {
                indent = (indent - 1).coerceAtLeast(0)
            }
            out.add(if (trimmed.isEmpty()) "" else "  ".repeat(indent) + trimmed)
            val opens = trimmed.count { it == '{' }
            val closes = trimmed.count { it == '}' }
            val net = opens - closes
            if (trimmed.startsWith("}")) {
                indent = (indent + net + 1).coerceAtLeast(0)
            } else {
                indent = (indent + net).coerceAtLeast(0)
            }
        }
        return out.joinToString("\n")
    }

    fun autocompleteSuggestions(
        text: String,
        cursorOffset: Int,
        language: CodeLanguage
    ): List<String> {
        val safeCursor = cursorOffset.coerceIn(0, text.length)
        val prefixStart = (safeCursor - 1 downTo 0)
            .takeWhile { chIdx ->
                val ch = text[chIdx]
                ch.isLetterOrDigit() || ch == '_' || ch == '<' || ch == '#' || ch == '@'
            }
            .lastOrNull() ?: safeCursor
        val token = text.substring(prefixStart, safeCursor)
        if (token.isBlank()) return language.keywords.take(5)
        return language.keywords
            .filter { it.startsWith(token, ignoreCase = true) && !it.equals(token, ignoreCase = false) }
            .take(5)
    }

    fun applyAutoIndentOnNewline(previousText: String, newText: String, cursorIndex: Int): Pair<String, Int>? {
        if (newText.length != previousText.length + 1) return null
        val insertedAt = (cursorIndex - 1).coerceIn(0, newText.length - 1)
        if (newText[insertedAt] != '\n') return null

        val lineStart = newText.lastIndexOf('\n', (insertedAt - 1).coerceAtLeast(0))
            .let { if (it == -1) 0 else it + 1 }
        val prevLine = if (insertedAt > lineStart) newText.substring(lineStart, insertedAt) else ""
        val leadingSpaces = prevLine.takeWhile { it == ' ' || it == '\t' }
        val extraIndent = if (prevLine.trimEnd().endsWith("{") || prevLine.trimEnd().endsWith(":")) "  " else ""
        val indentToInsert = leadingSpaces + extraIndent
        if (indentToInsert.isEmpty()) return null

        val updated = buildString {
            append(newText.substring(0, insertedAt + 1))
            append(indentToInsert)
            append(newText.substring(insertedAt + 1))
        }
        return updated to (insertedAt + 1 + indentToInsert.length)
    }
}
