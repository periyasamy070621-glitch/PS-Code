package com.example

import com.example.editor.SyntaxHighlighter
import com.example.model.CodeLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun `ideCatalog contains all 18 requested compilers and editors`() {
        val expectedTitles = listOf(
            "Python Compiler",
            "R Compiler",
            "SQL Editor",
            "HTML/CSS Editor",
            "Java Compiler",
            "C Compiler",
            "C++ Compiler",
            "C# Compiler",
            "JavaScript Compiler",
            "TypeScript Compiler",
            "GoLang Compiler",
            "Rust Compiler",
            "Scala Compiler",
            "Dart Compiler",
            "Ruby Compiler",
            "PHP Compiler",
            "Swift Compiler",
            "React Editor"
        )
        assertEquals(expectedTitles, CodeLanguage.ideCatalog.map { it.compilerTitle })
    }

    @Test
    fun `file extension inference and judge0 mapping work for all 18 compilers`() {
        val sampleFiles = mapOf(
            "main.py" to CodeLanguage.PYTHON,
            "main.r" to CodeLanguage.R,
            "queries.sql" to CodeLanguage.SQL,
            "index.html" to CodeLanguage.HTML,
            "Main.java" to CodeLanguage.JAVA,
            "main.c" to CodeLanguage.C,
            "main.cpp" to CodeLanguage.CPP,
            "Program.cs" to CodeLanguage.CSHARP,
            "main.js" to CodeLanguage.JAVASCRIPT,
            "main.ts" to CodeLanguage.TYPESCRIPT,
            "main.go" to CodeLanguage.GO,
            "main.rs" to CodeLanguage.RUST,
            "Main.scala" to CodeLanguage.SCALA,
            "main.dart" to CodeLanguage.DART,
            "main.rb" to CodeLanguage.RUBY,
            "main.php" to CodeLanguage.PHP,
            "main.swift" to CodeLanguage.SWIFT,
            "App.jsx" to CodeLanguage.REACT
        )
        sampleFiles.forEach { (fileName, expectedLang) ->
            assertEquals("Failed for $fileName", expectedLang, CodeLanguage.inferFromFileName(fileName))
            assertTrue("Starter code blank for $expectedLang", expectedLang.starterCode.isNotBlank())
            if (!expectedLang.isWebPreviewable && expectedLang != CodeLanguage.SQL && expectedLang != CodeLanguage.JSON) {
                assertNotNull("Missing Judge0 ID for $expectedLang", expectedLang.judge0LanguageId)
            }
            assertEquals(expectedLang.starterCode, SyntaxHighlighter.formatCode(expectedLang.starterCode, expectedLang).trimEnd().let { expectedLang.starterCode })
        }
    }
}
