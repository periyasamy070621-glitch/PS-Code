package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ExecutionRepository
import com.example.model.CodeLanguage
import com.example.model.ProjectNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("PS Code", appName)
    }

    @Test
    fun `executeSqlLocally runs DDL DML and SELECT queries cleanly`() {
        val repo = ExecutionRepository()
        val result = repo.executeSqlLocally(CodeLanguage.SQL.starterCode)
        assertEquals("", result.stderr)
        assertTrue(result.stdout.contains("Starter Web"))
        assertTrue(result.stdout.contains("Data Pipeline"))
        assertTrue(result.stdout.contains("Systems App"))
        assertTrue(result.stdout.contains("(3 rows)"))
    }

    @Test
    fun `buildReactPreviewDocument embeds React 18 Babel and strips ES imports`() {
        val repo = ExecutionRepository()
        val jsxNode = ProjectNode(
            id = "jsx1",
            name = "App.jsx",
            folder = false,
            language = CodeLanguage.REACT.name,
            content = """
                import React, { useState } from 'react';
                export default function App() {
                  const [n, setN] = useState(1);
                  return <h1>Count {n}</h1>;
                }
            """.trimIndent()
        )
        val cssNode = ProjectNode(
            id = "css1",
            name = "styles.css",
            folder = false,
            language = CodeLanguage.CSS.name,
            content = "body { color: #fff; }"
        )
        val doc = repo.buildReactPreviewDocument(listOf(jsxNode, cssNode), jsxNode)
        assertTrue(doc.contains("react-dom.production.min.js"))
        assertTrue(doc.contains("@babel/standalone"))
        assertTrue(doc.contains("body { color: #fff; }"))
        assertTrue(doc.contains("function App()"))
        assertTrue(doc.contains("ReactDOM.createRoot"))
    }
}
