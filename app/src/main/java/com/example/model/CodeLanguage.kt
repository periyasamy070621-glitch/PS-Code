package com.example.model

enum class CodeLanguage(
    val displayName: String,
    val compilerTitle: String,
    val extension: String,
    val badgeColorHex: Long,
    val isWebPreviewable: Boolean,
    val sandboxName: String,
    val judge0LanguageId: Int?,
    val keywords: List<String>,
    val starterFileName: String,
    val starterCode: String
) {
    HTML(
        displayName = "HTML/CSS",
        compilerTitle = "HTML/CSS Editor",
        extension = "html",
        badgeColorHex = 0xFFE34F26,
        isWebPreviewable = true,
        sandboxName = "html",
        judge0LanguageId = null,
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
  <title>PS Code App</title>
</head>
<body>
  <main class="card">
    <span class="badge">PS Code Live</span>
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
        compilerTitle = "CSS Stylesheet",
        extension = "css",
        badgeColorHex = 0xFF3794FF,
        isWebPreviewable = true,
        sandboxName = "css",
        judge0LanguageId = null,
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
        compilerTitle = "JavaScript Compiler",
        extension = "js",
        badgeColorHex = 0xFFF7DF1E,
        isWebPreviewable = false,
        sandboxName = "javascript",
        judge0LanguageId = 102,
        keywords = listOf(
            "const", "let", "function", "return", "async", "await",
            "console.log()", "document.querySelector()", "addEventListener",
            "if", "else", "for", "map", "filter", "try", "catch"
        ),
        starterFileName = "main.js",
        starterCode = """const nums = [1, 2, 3, 4, 5];
const squares = nums.map((n) => n * n);

console.log("Hello from PS Code JavaScript!");
console.log("Squares:", squares);"""
    ),
    TYPESCRIPT(
        displayName = "TypeScript",
        compilerTitle = "TypeScript Compiler",
        extension = "ts",
        badgeColorHex = 0xFF3178C6,
        isWebPreviewable = false,
        sandboxName = "typescript",
        judge0LanguageId = 101,
        keywords = listOf(
            "interface", "type", "const", "let", "function", "return",
            "string", "number", "boolean", "async", "await", "console.log()",
            "if", "else", "for", "map", "export"
        ),
        starterFileName = "main.ts",
        starterCode = """interface Developer {
  name: string;
  tool: string;
}

const greet = (dev: Developer): string =>
  `Hello, ${'$'}{dev.name}! Welcome to ${'$'}{dev.tool}.`;

console.log(greet({ name: "Coder", tool: "PS Code TypeScript" }));"""
    ),
    PYTHON(
        displayName = "Python",
        compilerTitle = "Python Compiler",
        extension = "py",
        badgeColorHex = 0xFF3FB950,
        isWebPreviewable = false,
        sandboxName = "python",
        judge0LanguageId = 109,
        keywords = listOf(
            "def", "class", "import", "from", "return", "print()", "input()",
            "if", "elif", "else", "for", "while", "in", "range()",
            "try", "except", "with", "lambda", "True", "False", "None"
        ),
        starterFileName = "main.py",
        starterCode = """def greet_developer(name: str) -> str:
    return f"Hello, {name}! Welcome to PS Code."


def fibonacci(limit: int) -> list[int]:
    seq = [0, 1]
    while len(seq) < limit:
        seq.append(seq[-1] + seq[-2])
    return seq[:limit]


if __name__ == "__main__":
    print(greet_developer("Developer"))
    print("Fibonacci:", fibonacci(8))"""
    ),
    R(
        displayName = "R",
        compilerTitle = "R Compiler",
        extension = "r",
        badgeColorHex = 0xFF276DC3,
        isWebPreviewable = false,
        sandboxName = "r",
        judge0LanguageId = 99,
        keywords = listOf(
            "<-", "c()", "cat()", "print()", "function()", "return()",
            "sum()", "mean()", "length()", "if", "else", "for", "in", "TRUE", "FALSE"
        ),
        starterFileName = "main.r",
        starterCode = """nums <- c(10, 20, 30, 40, 50)
cat("Hello from PS Code R!\n")
cat("Sum:", sum(nums), "Mean:", mean(nums), "\n")"""
    ),
    JAVA(
        displayName = "Java",
        compilerTitle = "Java Compiler",
        extension = "java",
        badgeColorHex = 0xFFED8B00,
        isWebPreviewable = false,
        sandboxName = "java",
        judge0LanguageId = 91,
        keywords = listOf(
            "public", "class", "static", "void", "main", "String",
            "int", "double", "boolean", "return", "System.out.println()",
            "if", "else", "for", "while", "new", "import"
        ),
        starterFileName = "Main.java",
        starterCode = """public class Main {
    public static void main(String[] args) {
        System.out.println("Hello from PS Code Java!");
        for (int i = 1; i <= 5; i++) {
            System.out.println("Step " + i + ": square = " + (i * i));
        }
    }
}"""
    ),
    C(
        displayName = "C",
        compilerTitle = "C Compiler",
        extension = "c",
        badgeColorHex = 0xFF5C6BC0,
        isWebPreviewable = false,
        sandboxName = "c",
        judge0LanguageId = 103,
        keywords = listOf(
            "#include <stdio.h>", "int main()", "printf()", "scanf()", "return 0;",
            "int", "char", "float", "double", "void", "struct",
            "if", "else", "for", "while", "sizeof"
        ),
        starterFileName = "main.c",
        starterCode = """#include <stdio.h>

int main(void) {
    printf("Hello from PS Code C!\n");
    for (int i = 1; i <= 5; i++) {
        printf("i = %d\n", i);
    }
    return 0;
}"""
    ),
    CPP(
        displayName = "C++",
        compilerTitle = "C++ Compiler",
        extension = "cpp",
        badgeColorHex = 0xFF00599C,
        isWebPreviewable = false,
        sandboxName = "cpp",
        judge0LanguageId = 105,
        keywords = listOf(
            "#include <iostream>", "using namespace std;", "std::cout",
            "int main()", "vector", "string", "auto", "return",
            "class", "public", "private", "if", "else", "for", "while"
        ),
        starterFileName = "main.cpp",
        starterCode = """#include <iostream>
#include <vector>

int main() {
    std::cout << "Hello from PS Code C++!" << std::endl;
    std::vector<int> nums = {2, 4, 6, 8};
    for (int n : nums) {
        std::cout << n << " ";
    }
    std::cout << std::endl;
    return 0;
}"""
    ),
    CSHARP(
        displayName = "C#",
        compilerTitle = "C# Compiler",
        extension = "cs",
        badgeColorHex = 0xFF68217A,
        isWebPreviewable = false,
        sandboxName = "csharp",
        judge0LanguageId = 51,
        keywords = listOf(
            "using System;", "class", "static", "void", "Main()",
            "Console.WriteLine()", "int", "string", "bool", "var",
            "public", "private", "if", "else", "for", "foreach", "return"
        ),
        starterFileName = "Program.cs",
        starterCode = """using System;

class Program {
    static void Main() {
        Console.WriteLine("Hello from PS Code C#!");
        for (int i = 1; i <= 5; i++) {
            Console.WriteLine($"Step {i}: square = {i * i}");
        }
    }
}"""
    ),
    GO(
        displayName = "GoLang",
        compilerTitle = "GoLang Compiler",
        extension = "go",
        badgeColorHex = 0xFF00ADD8,
        isWebPreviewable = false,
        sandboxName = "go",
        judge0LanguageId = 107,
        keywords = listOf(
            "package main", "import \"fmt\"", "func main()", "fmt.Println()",
            "fmt.Printf()", "var", "const", "for", "range", "if", "else",
            "return", "struct", "type", "defer"
        ),
        starterFileName = "main.go",
        starterCode = """package main

import "fmt"

func main() {
    fmt.Println("Hello from PS Code GoLang!")
    for i := 1; i <= 5; i++ {
        fmt.Printf("Step %d: %d\n", i, i*i)
    }
}"""
    ),
    RUST(
        displayName = "Rust",
        compilerTitle = "Rust Compiler",
        extension = "rs",
        badgeColorHex = 0xFFDEA584,
        isWebPreviewable = false,
        sandboxName = "rust",
        judge0LanguageId = 108,
        keywords = listOf(
            "fn main()", "println!()", "let", "mut", "const", "fn",
            "match", "if", "else", "for", "in", "loop", "struct", "enum", "impl", "return"
        ),
        starterFileName = "main.rs",
        starterCode = """fn main() {
    println!("Hello from PS Code Rust!");
    let nums = [1, 2, 3, 4, 5];
    let sum: i32 = nums.iter().sum();
    println!("Sum = {}", sum);
}"""
    ),
    SCALA(
        displayName = "Scala",
        compilerTitle = "Scala Compiler",
        extension = "scala",
        badgeColorHex = 0xFFDC322F,
        isWebPreviewable = false,
        sandboxName = "scala",
        judge0LanguageId = 81,
        keywords = listOf(
            "object Main", "def main(args: Array[String]): Unit =", "println()",
            "val", "var", "def", "class", "case class", "match", "if", "else", "for", "map"
        ),
        starterFileName = "Main.scala",
        starterCode = """object Main {
  def main(args: Array[String]): Unit = {
    println("Hello from PS Code Scala!")
    val squares = (1 to 5).map(n => n * n)
    println("Squares: " + squares.mkString(", "))
  }
}"""
    ),
    DART(
        displayName = "Dart",
        compilerTitle = "Dart Compiler",
        extension = "dart",
        badgeColorHex = 0xFF0175C2,
        isWebPreviewable = false,
        sandboxName = "dart",
        judge0LanguageId = 90,
        keywords = listOf(
            "void main()", "print()", "var", "final", "const", "int", "String",
            "bool", "List", "Map", "class", "async", "await", "if", "else", "for", "return"
        ),
        starterFileName = "main.dart",
        starterCode = """void main() {
  print("Hello from PS Code Dart!");
  for (var i = 1; i <= 5; i++) {
    print("Item ${'$'}i -> ${'$'}{i * 10}");
  }
}"""
    ),
    RUBY(
        displayName = "Ruby",
        compilerTitle = "Ruby Compiler",
        extension = "rb",
        badgeColorHex = 0xFFCC342D,
        isWebPreviewable = false,
        sandboxName = "ruby",
        judge0LanguageId = 72,
        keywords = listOf(
            "puts", "print", "def", "end", "class", "module", "if", "elsif",
            "else", "unless", "each", "do", "return", "true", "false", "nil"
        ),
        starterFileName = "main.rb",
        starterCode = """puts "Hello from PS Code Ruby!"
(1..5).each do |i|
  puts "#{i} squared = #{i * i}"
end"""
    ),
    PHP(
        displayName = "PHP",
        compilerTitle = "PHP Compiler",
        extension = "php",
        badgeColorHex = 0xFF777BB4,
        isWebPreviewable = false,
        sandboxName = "php",
        judge0LanguageId = 98,
        keywords = listOf(
            "<?php", "?>", "echo", "function", "return", "if", "else",
            "elseif", "for", "foreach", "while", "array()", "true", "false"
        ),
        starterFileName = "main.php",
        starterCode = """<?php
echo "Hello from PS Code PHP!\n";
for (${'$'}i = 1; ${'$'}i <= 5; ${'$'}i++) {
    echo "Step ${'$'}i: " . (${'$'}i * ${'$'}i) . "\n";
}
?>"""
    ),
    SWIFT(
        displayName = "Swift",
        compilerTitle = "Swift Compiler",
        extension = "swift",
        badgeColorHex = 0xFFF05138,
        isWebPreviewable = false,
        sandboxName = "swift",
        judge0LanguageId = 83,
        keywords = listOf(
            "print()", "let", "var", "func", "return", "struct", "class",
            "enum", "if", "else", "for", "in", "switch", "case", "guard", "true", "false"
        ),
        starterFileName = "main.swift",
        starterCode = """print("Hello from PS Code Swift!")
let scores = [10, 20, 30, 40]
print("Total:", scores.reduce(0, +))"""
    ),
    REACT(
        displayName = "React",
        compilerTitle = "React Editor",
        extension = "jsx",
        badgeColorHex = 0xFF61DAFB,
        isWebPreviewable = true,
        sandboxName = "react",
        judge0LanguageId = null,
        keywords = listOf(
            "function App()", "React.useState()", "React.useEffect()", "return (",
            "<div className=\"\">", "<button onClick={}>", "<h1", "<p", "map()"
        ),
        starterFileName = "App.jsx",
        starterCode = """function App() {
  const [count, setCount] = React.useState(0);

  return (
    <div className="card">
      <span className="badge">React 18 Live</span>
      <h1>PS Code React Editor</h1>
      <p>Edit JSX components and tap Run to preview live.</p>
      <button onClick={() => setCount((c) => c + 1)}>
        Count: {count}
      </button>
    </div>
  );
}"""
    ),
    JSON(
        displayName = "JSON",
        compilerTitle = "JSON Formatter",
        extension = "json",
        badgeColorHex = 0xFFD29922,
        isWebPreviewable = false,
        sandboxName = "json",
        judge0LanguageId = null,
        keywords = listOf("true", "false", "null", "\"name\":", "\"version\":"),
        starterFileName = "config.json",
        starterCode = """{
  "app": "PS Code",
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
        compilerTitle = "SQL Editor",
        extension = "sql",
        badgeColorHex = 0xFF336791,
        isWebPreviewable = false,
        sandboxName = "sql",
        judge0LanguageId = 82,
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
       (2, 'Data Pipeline', 'PYTHON'),
       (3, 'Systems App', 'RUST');

SELECT id, name, language
FROM projects
ORDER BY id ASC;"""
    );

    companion object {
        val ideCatalog: List<CodeLanguage> = listOf(
            PYTHON,
            R,
            SQL,
            HTML,
            JAVA,
            C,
            CPP,
            CSHARP,
            JAVASCRIPT,
            TYPESCRIPT,
            GO,
            RUST,
            SCALA,
            DART,
            RUBY,
            PHP,
            SWIFT,
            REACT
        )

        fun fromNameSafe(raw: String?): CodeLanguage {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PYTHON
        }

        fun inferFromFileName(fileName: String): CodeLanguage {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return when (ext) {
                "html", "htm" -> HTML
                "css" -> CSS
                "js", "mjs" -> JAVASCRIPT
                "ts", "tsx" -> TYPESCRIPT
                "jsx" -> REACT
                "py" -> PYTHON
                "r" -> R
                "java" -> JAVA
                "c", "h" -> C
                "cpp", "cc", "cxx", "hpp" -> CPP
                "cs" -> CSHARP
                "go" -> GO
                "rs" -> RUST
                "scala" -> SCALA
                "dart" -> DART
                "rb" -> RUBY
                "php" -> PHP
                "swift" -> SWIFT
                "json" -> JSON
                "sql" -> SQL
                else -> PYTHON
            }
        }
    }
}
