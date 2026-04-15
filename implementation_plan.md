# Full-Stack Audio Converter & Ringtone Maker: Complete Implementation Plan

## 1. Project Overview
This document outlines the end-to-end implementation strategy for a modern Android application backed by a .NET API. The system handles standard audio format conversion, precise audio trimming for ringtones (.ogg), and extreme compression for embedded microcontrollers (1MB limit, 8kHz-16kHz mono).

## 2. System Architecture

### 2.1. Frontend (Android Client)
* **Language:** Kotlin
* **UI Toolkit:** Jetpack Compose (Material Design 3)
* **Architecture:** MVVM (Model-View-ViewModel) + Clean Architecture
* **Dependency Injection:** Dagger-Hilt
* **Networking:** Retrofit + OkHttp + Kotlin Coroutines
* **Audio Processing (Local):** Amplituda (for waveform rendering), ExoPlayer (for previewing cuts)

### 2.2. Backend (Processing API)
* **Framework:** ASP.NET Core Web API (.NET 8)
* **Media Engine:** FFmpeg (via `Xabe.FFmpeg` wrapper)
* **Task Queue:** BackgroundService (In-memory for v1, Redis/RabbitMQ for v2)
* **Storage:** Temporary local block storage with a 24-hour retention cron job.

---

## 3. Phase 1: Backend .NET API Development

### 3.1. Project Setup
1. Initialize a new ASP.NET Core Web API project.
2. Install necessary NuGet packages: `Xabe.FFmpeg`, `Swashbuckle.AspNetCore` (for Swagger/OpenAPI).
3. Ensure FFmpeg executables (`ffmpeg`, `ffprobe`) are deployed to the server and paths are configured in `appsettings.json`.

### 3.2. Core Endpoints
* `POST /api/v1/audio/convert`: Accepts multipart form data (the audio file) and parameters (target format, bitrate).
* `POST /api/v1/audio/trim`: Accepts file, `start_time`, `end_time`, and fade parameters.
* `POST /api/v1/audio/compress-mcu`: Accepts file and forces extreme compression parameters.

### 3.3. FFmpeg Command Execution Strategies
Implement service classes that map requests to precise FFmpeg arguments:
* **Standard Conversion:** `-i {input} -c:a {codec} -b:a {bitrate} {output}`
* **Ringtone (OGG):** `-i {input} -ss {start} -to {end} -c:a libvorbis -q:a 4 {output}`
* **Microcontroller (1MB limit):** `-i {input} -ac 1 -ar 16000 -c:a libmp3lame -b:a 24k {output}` (or raw WAV depending on MCU payload).

---

## 4. Phase 2: Android App Foundation & UI

### 4.1. Theme Configuration (Material 3)
Define dynamic theming mapping system states to our Blue & White aesthetic.
* **Light Theme:** Background `#FFFFFF`, Primary `#0A56F1`, Surface `#F8F9FA`, On-Surface `#1D1D1D`.
* **Dark Theme:** Background `#121212`, Primary `#A8C7FA`, Surface `#1E1E1E`, On-Surface `#E3E3E3`.

### 4.2. Core UI Components (Jetpack Compose)
1.  **DashboardScreen:** Floating action button for `ActivityResultContracts.GetContent()` to select `audio/*`.
2.  **ProfileSelectorBottomSheet:** Displays three main cards: Standard, Ringtone, Microcontroller.
3.  **TrimmerScreen:** * Integrate Amplituda to generate waveform point arrays.
    * Draw points on a Compose `Canvas`.
    * Implement a `RangeSlider` overlay for start/end timestamps.
4.  **ProcessingScreen:** Indeterminate circular progress indicator combined with a text status stream (Uploading -> Processing -> Downloading).

---

## 5. Phase 3: Client-Server Integration

### 5.1. File Transmission
* Convert the chosen `Uri` from the Android MediaStore to a temporary `File`.
* Construct a `MultipartBody.Part` using OkHttp.
* Track upload/download progress using a custom OkHttp `RequestBody` and emit progress states to the ViewModel via `StateFlow`.

### 5.2. Handling Background Operations
* Use Kotlin Coroutines (`Dispatchers.IO`) for network calls.
* Ensure the screen prevents sleep mode during active transmission by keeping the screen on `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON`, or implement a Foreground Service for large files.

---

## 6. Phase 4: Ringtone System Integration

### 6.1. Permissions Handling
1. Check if `Settings.System.canWrite(context)` is true.
2. If false, launch Intent: `Settings.ACTION_MANAGE_WRITE_SETTINGS`.

### 6.2. MediaStore Insertion
* Upon downloading the `.ogg` file, use `ContentValues` to define:
    * `MediaStore.Audio.Media.DISPLAY_NAME`
    * `MediaStore.Audio.Media.MIME_TYPE` = "audio/ogg"
    * `MediaStore.Audio.Media.IS_RINGTONE` = 1
    * `MediaStore.Audio.Media.IS_MUSIC` = 0
* Insert via `contentResolver.insert()`.
* Pass the resulting URI to `RingtoneManager.setActualDefaultRingtoneUri()`.

---

## 7. Phase 5: Deployment & Optimization
* **Backend:** Deploy via Docker container to a Linux VPS. Expose port via Nginx reverse proxy.
* **Android Build:** Enable R8 Minification (`isMinifyEnabled = true`). Shrink resources. Sign the release APK via Android Studio Keystore.
