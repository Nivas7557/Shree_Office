# Shree Office

<p align="center">
  <strong>Fast, Privacy-First, Desktop-Class Office Suite with Smart Hybrid AI for Android</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white" alt="Platform" />
  <img src="https://img.shields.io/badge/Kotlin-2.0+-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose%20M3-4285F4?logo=jetpackcompose&logoColor=white" alt="Compose" />
  <img src="https://img.shields.io/badge/Formats-DOCX%20%7C%20XLSX%20%7C%20PPTX%20%7C%20PDF-blue" alt="Formats" />
  <img src="https://img.shields.io/badge/AI-Offline--First%20%2B%20Hybrid-10B981" alt="AI Engine" />
  <img src="https://img.shields.io/badge/License-Apache%202.0-orange" alt="License" />
</p>

---

## 📌 Overview

**Shree Office** is a modern, lightweight, desktop-grade productivity suite built entirely in **Kotlin** and **Jetpack Compose (Material 3)**. Designed for speed, privacy, and touch precision, it natively opens, edits, and saves standard Microsoft Office formats (**`.docx`**, **`.xlsx`**, **`.pptx`**) and **PDF** documents without third-party cloud lock-in or subscription barriers.

Integrated with a **3-Tier Smart Hybrid AI Copilot**, Shree Office delivers instant on-device formula generation, document summarization, and Telugu/English assistance that operates **100% offline by default**, while seamlessly scaling to local open-source models or private cloud APIs when desired.

---

## 🌟 Core Pillars

| Pillar | Description |
| :--- | :--- |
| **🔒 100% Private & Offline-First** | No telemetry, no forced accounts, no external tracking. Documents, caches, and AI models stay exclusively in app-private storage. |
| **📄 Genuine OOXML Fidelity** | Pure native parser & exporter for standard `.docx`, `.xlsx`, and `.pptx` files with ECMA-376 theme, table, and style fidelity. |
| **⚡ Zero-RAM Instant AI** | Built-in deterministic semantic engine delivers instant Telugu, Tanglish, and English assistance with **0 MB RAM** overhead. |
| **🎛️ Live Resource & Cache Control** | Live RAM (PSS) & CPU sparkline meters, execution backend selectors, and one-tap cache and weight managers. |
| **💎 Crystal Glass Design** | Material 3 polymorphic surfaces, adaptive tablet & foldable layouts, and fluid desktop-class ribbons. |

---

## 🚀 Key Features

### 📝 Word Processor (Docs)
- **High-Fidelity DOCX Engine**: Complete OOXML import and export supporting ECMA-376 themes, style inheritance, custom tints/shades, and embedded `docx_media` extraction.
- **Advanced Table Layout**: Multi-column proportional rendering, `gridSpan` (column span), `vMerge` (row span), explicit borders, and cell shading.
- **Typographic Precision**: Multi-level numbering lists (`numbering.xml`), bullet hierarchies, text boxes (`txbxContent`), headers/footers, and watermark detection.
- **Desktop Workflow**:
  - **Live Reading Time & Word Count**: Real-time words and reading duration (`~Xm read`) displayed in the status bar.
  - **Format Painter**: One-tap style copying with persistent active banner and quick cancellation.
  - **Paginated Print Layout & Read Mode**: Realistic multi-page canvas with pinch-to-zoom and two-way page navigation.
  - **Find & Replace**: Case-sensitive and whole-word text search across blocks.

### 📊 Spreadsheet Studio (Sheets)
- **Native XLSX & CSV**: Full workbook support with multi-sheet tabs, column freezing, grid styling, and cell borders.
- **Dynamic Array Formulas**: Genuine 2D array calculation and formula spill engine (`FILTER`, `SORT`, `UNIQUE`, `SEQUENCE`).
- **60+ Excel Functions**: Mathematical, statistical, logical, date/time, and lookup functions (`XLOOKUP`, `SUMIFS`, `COUNTIFS`, `INDEX/MATCH`, `LAMBDA`).
- **Live Formula Bar**:
  - **Intelligent Autocomplete**: Context-aware function suggestions strip (`=SUM`, `=XLOOKUP`) while typing.
  - **Live Syntax Guide**: Dynamic tooltip displaying function signature and argument hints for active nested functions.
  - **Quick Formula Keypad**: Instant access to symbols (`=`, `(`, `)`, `:`, `$`, `"`, `+`, `-`, `*`, `/`).
- **Interactive Charting**: Overlay cards supporting Bar, Column, Line, and Pie charts directly synced to sheet cell ranges.
- **Data Operations**: AutoFit column/row sizing, column sorting (Asc/Desc), range filtering, and conditional formatting rules.

### 📽️ Presentation Deck (Slides)
- **Native PPTX Workspaces**: Clean multi-slide deck editor with layout templates (Title, Two-Column, Blank).
- **Rich Elements**: Drag-to-edit text frames, bullet points, shape highlights, and slide transitions.
- **Speaker Notes**: Dedicated presenter notes drawer synced per slide.
- **AI Slide Generation**: Instant structured slide creation and bullet tightening from simple natural language prompts.

### 📑 PDF Studio & Print Engine
- Built-in PDF reader, page navigation, and document rendering.
- Integrated `PrintEngine` for standard Android printing and PDF export.

---

## 🤖 Smart Hybrid AI Architecture

Shree Office features a configurable **3-Tier AI Architecture** prioritizing device privacy and instant response:

```
                      ┌───────────────────────────────────────┐
                      │          User Natural Intent          │
                      │      (Telugu / Tanglish / English)    │
                      └──────────────────┬────────────────────┘
                                         │
                         [Smart Hybrid AI Router]
                                         │
         ┌───────────────────────────────┼───────────────────────────────┐
         ▼                               ▼                               ▼
 ┌───────────────┐              ┌────────────────┐              ┌────────────────┐
 │ 1. Zero-RAM   │              │ 2. Local Model │              │ 3. Private API │
 │   (Primary)   │              │  (Downloaded)  │              │    (BYOK/LAN)  │
 ├───────────────┤              ├────────────────┤              ├────────────────┤
 │ • 0 MB RAM    │              │ • MiniLM (ONNX)│              │ • Gemini Cloud │
 │ • 0 MB storage│              │ • SmolLM2 135M │              │ • Groq Cloud   │
 │ • Instant     │              │ • Qwen2.5 0.5B │              │ • OpenAI / Deep│
 │ • 100% offline│              │ • Llama3.2 1B  │              │ • Local Ollama │
 └───────────────┘              └────────────────┘              └────────────────┘
```

### AI Execution Strategies
1. **Offline Only (`★ 1st Priority`)**: Zero network requests ever. Runs 100% on-device utilizing the Zero-RAM rule engine and downloaded model weights.
2. **Smart Hybrid (`Auto Balanced`)**: Simple commands (adding rows, formatting, sorting, basic sums) execute instantly on-device; complex queries (executive summaries, bilingual Telugu translations, deep sheet audits) route to cloud/LAN AI when connected.
3. **Cloud First (`Max Intelligence`)**: Prioritizes cloud/BYOK reasoning for maximum capability, automatically falling back to the offline engine when disconnected.

### Offline Settings & Resource Dashboard
- **Real-Time Monitoring**: Live PSS memory, device RAM percentage, and CPU utilization sparklines (20-sample live window).
- **Hardware Acceleration**: Selectable execution backends (`AUTO`, `CPU NEON`, `GPU VULKAN`, `NPU NNAPI`).
- **Performance Tuning**: Configurable CPU thread allocation (`1..cores`) and Context Window (`512`, `1024`, `2048` tokens).
- **Smart Hibernation**: Automatically unloads idle model weights after 2 minutes to reclaim system memory.
- **Storage Management**: Granular breakdown and one-tap cleanup for `App Cache`, `DOCX Media`, and individual downloaded AI weights.

---

## 🛠️ Technology Stack

- **Language**: Kotlin 2.0+ (100% Kotlin DSL Gradle scripts)
- **UI Toolkit**: Jetpack Compose & Material Design 3 (M3)
- **Architecture**: MVVM + StateFlow + Clean Repositories
- **Storage & Documents**:
  - Custom pure Kotlin OOXML Importers & Exporters (`.docx`, `.xlsx`, `.pptx`)
  - Internal cache virtualization (`docx_media`, `pdf_cache`)
  - SharedPreferences for configuration persistence
- **Performance & Native Probing**:
  - `AiRuntimeMonitor` (real-time PSS memory & Process CPU timing)
  - `LocalModelRuntimeBridge` (optional C++ `llama.cpp` runtime probe with safe semantic fallback)
  - HTTP Range Resume for background AI weight transfers

---

## 🔒 Security & Privacy

- **No Remote Telemetry**: Zero user tracking, analytics, or behavioral collection.
- **Sandboxed Storage**: All documents, temporary buffers, and AI model weights stay strictly inside `context.filesDir` and `context.cacheDir`.
- **Zero Broad Permissions**: Does not request wide external storage permissions (`READ_EXTERNAL_STORAGE` / `MANAGE_EXTERNAL_STORAGE`); uses zero-permission system photo and document pickers.
- **BYOK Credential Protection**: API keys are stored in encrypted private shared preferences and never transmitted to third parties except the user-selected API provider.

---

<p align="center">
  Crafted with care for speed, productivity, and privacy.
</p>