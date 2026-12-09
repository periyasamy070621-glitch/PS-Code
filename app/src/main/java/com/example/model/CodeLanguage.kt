package com.example.model

enum class CodeLanguage(
    val displayName: String,
    val extension: String,
    val badgeColorHex: Long,
    val isWebPreviewable: Boolean,
    val sandboxName: String,
    val keywords: List<String>,
    val starterFileName: String,
    val starterCode: String
) {
    HTML(
        displayName = "HTML",
        extension = "html",
        badgeColorHex = 0xFFE34F26,
        isWebPreviewable = true,
        sandboxName = "html",
        keywords = listOf(
            "<!DOCTYPE html>", "<html>", "<head>", "<body>", "<div>", "<section>",
            "<header>", "<main>", "<footer>", "<h1>", "<p>", "<button>",
            "<script>", "<style>", "<link>", "class=\"\"", "id=\"\""
        ),
        starterFileName = "index.html",
        starterCode = """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>CodeStudio App</title>
</head>
<body>
  <main class="card">
    <span class="badge">CodeStudio Live</span>
    <h1>Build Your Code. Anywhere.</h1>
    <p>Edit HTML, CSS, or JavaScript and tap Run to see instant updates.</p>
    <button id="demoBtn">Run Action</button>
    <p id="output" class="output"></p>
  </main>
</body>
</html>"""
    ),
    CSS(
        displayName = "CSS",
        extension = "css",
        badgeColorHex = 0xFF3794FF,
        isWebPreviewable = true,
        sandboxName = "css",
        keywords = listOf(
            "display: flex;", "display: grid;", "justify-content: center;",
            "align-items: center;", "background:", "color:", "border-radius:",
            "padding:", "margin:", "gap:", "transition:", "@media"
        ),
        starterFileName = "styles.css",
        starterCode = """* {
  box-sizing: border-box;
  margin: 0;
  padding: 0;
}

body {
  font-family: system-ui, -apple-system, sans-serif;
  background: #0d1117;
  color: #e6edf3;
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
}

.card {
  background: #161b22;
  border: 1px solid #30363d;
  border-radius: 16px;
  padding: 28px;
  max-width: 440px;
  width: 100%;
}

.badge {
  display: inline-block;
  padding: 4px 10px;
  border-radius: 999px;
  background: rgba(55, 148, 255, 0.16);
  color: #3794ff;
  font-size: 12px;
  font-weight: 600;
  margin-bottom: 12px;
}

h1 {
  font-size: 22px;
  margin-bottom: 10px;
}

p {
  color: #8b949e;
  line-height: 1.5;
  margin-bottom: 18px;
}

button {
  background: #3fb950;
  color: #04260f;
  border: none;
  border-radius: 8px;
  padding: 10px 18px;
  font-weight: 700;
  cursor: pointer;
}

.output {
  margin-top: 14px;
  margin-bottom: 0;
  color: #79c0ff;
  font-family: monospace;
}"""
    ),
    JAVASCRIPT(
        displayName = "JavaScript",
        extension = "js",
        badgeColorHex = 0xFFF7DF1E,
        isWebPreviewable = true,
        sandboxName = "javascript",
        keywords = listOf(
            "const", "let", "function", "return", "async", "await",
            "console.log()", "document.querySelector()", "addEventListener",
            "if", "else", "for", "map", "filter", "try", "catch"
        ),
        starterFileName = "app.js",
        starterCode = """const btn = document.getElementById("demoBtn");
const output = document.getElementById("output");
let clicks = 0;

console.log("CodeStudio JS runtime ready.");

if (btn && output) {
  btn.addEventListener("click", () => {
    clicks += 1;
    const message = "Executed action #" + clicks;
    output.textContent = message;
    console.log(message);
  });
}"""
    ),
    PYTHON(
        displayName = "Python",
        extension = "py",
        badgeColorHex = 0xFF3FB950,
        isWebPreviewable = false,
        sandboxName = "python",
        keywords = listOf(
            "def", "class", "import", "from", "return", "print()",
            "if", "elif", "else", "for", "while", "in", "range()",
            "try", "except", "with", "lambda", "True", "False", "None"
        ),
        starterFileName = "main.py",
        starterCode = """def greet_developer(name: str) -> str:
    return f"Hello, {name}! Welcome to CodeStudio."


def fibonacci(limit: int) -> list[int]:
    seq = [0, 1]
    while len(seq) < limit:
        seq.append(seq[-1] + seq[-2])
    return seq[:limit]


if __name__ == "__main__":
    print(greet_developer("Developer"))
    print("Fibonacci:", fibonacci(8))"""
    ),
    JAVA(
        displayName = "Java",
        extension = "java",
        badgeColorHex = 0xFFED8B00,
        isWebPreviewable = false,
        sandboxName = "java",
        keywords = listOf(
            "public", "class", "static", "void", "main", "String",
            "int", "double", "boolean", "return", "System.out.println()",
            "if", "else", "for", "while", "new", "import"
        ),
        starterFileName = "Main.java",
        starterCode = """public class Main {
    public static void main(String[] args) {
        System.out.println("Hello from CodeStudio Java!");
        for (int i = 1; i <= 5; i++) {
            System.out.println("Step " + i + ": square = " + (i * i));
        }
    }
}"""
    ),
    C(
        displayName = "C",
        extension = "c",
        badgeColorHex = 0xFF5C6BC0,
        isWebPreviewable = false,
        sandboxName = "c",
        keywords = listOf(
            "#include <stdio.h>", "int main()", "printf()", "return 0;",
            "int", "char", "float", "double", "void", "struct",
            "if", "else", "for", "while", "sizeof"
        ),
        starterFileName = "main.c",
        starterCode = """#include <stdio.h>

int main(void) {
    printf("Hello from CodeStudio C!\\n");
    for (int i = 1; i <= 5; i++) {
        printf("i = %d\\n", i);
    }
    return 0;
}"""
    ),
    CPP(
        displayName = "C++",
        extension = "cpp",
        badgeColorHex = 0xFF00599C,
        isWebPreviewable = false,
        sandboxName = "cpp",
        keywords = listOf(
            "#include <iostream>", "using namespace std;", "std::cout",
            "int main()", "vector", "string", "auto", "return",
            "class", "public", "private", "if", "else", "for", "while"
        ),
        starterFileName = "main.cpp",
        starterCode = """#include <iostream>
#include <vector>

int main() {
    std::cout << "Hello from CodeStudio C++!" << std::endl;
    std::vector<int> nums = {2, 4, 6, 8};
    for (int n : nums) {
        std::cout << n << " ";
    }
    std::cout << std::endl;
    return 0;
}"""
    ),
    JSON(
        displayName = "JSON",
        extension = "json",
        badgeColorHex = 0xFFD29922,
        isWebPreviewable = false,
        sandboxName = "json",
        keywords = listOf("true", "false", "null", "\"name\":", "\"version\":"),
        starterFileName = "config.json",
        starterCode = """{
  "app": "CodeStudio",
  "version": "1.0.0",
  "features": [
    "syntax-highlighting",
    "live-preview",
    "gemini-ai"
  ],
  "cloudSync": true
}"""
    ),
    SQL(
        displayName = "SQL",
        extension = "sql",
        badgeColorHex = 0xFF336791,
        isWebPreviewable = false,
        sandboxName = "sql",
        keywords = listOf(
            "SELECT", "FROM", "WHERE", "INSERT INTO", "VALUES",
            "UPDATE", "SET", "DELETE FROM", "CREATE TABLE",
            "ORDER BY", "GROUP BY", "JOIN", "ON", "LIMIT"
        ),
        starterFileName = "queries.sql",
        starterCode = """CREATE TABLE projects (
    id INTEGER PRIMARY KEY,
    name TEXT NOT NULL,
    language TEXT NOT NULL
);

INSERT INTO projects (id, name, language)
VALUES (1, 'Starter Web', 'HTML'),
       (2, 'Data Pipeline', 'PYTHON');

SELECT id, name, language
FROM projects
ORDER BY id ASC;"""
    );

    companion object {
        fun fromNameSafe(raw: String?): CodeLanguage {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PYTHON
        }

        fun inferFromFileName(fileName: String): CodeLanguage {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return when (ext) {
                "html", "htm" -> HTML
                "css" -> CSS
                "js", "mjs" -> JAVASCRIPT
                "py" -> PYTHON
                "java" -> JAVA
                "c", "h" -> C
                "cpp", "cc", "cxx", "hpp" -> CPP
                "json" -> JSON
                "sql" -> SQL
                else -> PYTHON
            }
        }
    }
}
