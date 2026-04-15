# 🎵 Audio Anticom: Privacy-First Offline Audio Suite

**Audio Anticom** is a professional-grade, fully offline Android application built with modern engineering principles. Unlike most audio converters that rely on server-side processing, this app performs all encoding and trimming **100% locally** on your device, ensuring maximum privacy and zero data usage.

## ✨ Features

- **🚀 100% Offline Processing**: Powered by `FFmpeg`, all conversions happen on-device. No cloud, no tracking, no data leaks.
- **✂️ Professional Trimmer**: 
  - **10x Precision Zoom**: Frame-perfect audio cutting for ringtones and notifications.
  - **Symmetric Waveform**: High-fidelity visualization of audio peaks.
  - **Manual Entry**: Type exact start/end segments down to the millisecond.
- **🔄 Multi-Format Converter**:
  - Support for **MP3, WAV, AAC, and OGG**.
  - Configurable bitrates and conversion profiles.
- **📂 Storage Access Framework (SAF)**: 
  - Save your files anywhere (SD Card, Downloads, Custom Folders).
  - Persistent folder permissions for seamless workflow.
- **🎨 Modern UI/UX**: 
  - Built with **Jetpack Compose** and **Material 3**.
  - Smooth animations and Glassmorphic design aesthetics.
  - Native Splash Screen support.

## 🛠️ Technology Stack

- **Lanuage**: Kotlin
- **UI Framework**: Jetpack Compose (Material 3)
- **Audio Engine**: 
  - `ffmpeg-kit-full` (RxFFmpeg) for hardware-accelerated encoding.
  - `Media3 ExoPlayer` for low-latency playback.
  - `MediaMetadataRetriever` for precision duration detection.
- **Dependency Injection**: Dagger Hilt
- **Architecture**: MVVM with Clean Architecture principles.
- **Storage**: Android SAF (Storage Access Framework).

## 📦 Getting Started

### Prerequisites

- Android Studio Koala / Ladybug or newer.
- Android SDK 34 (UpsideDownCake) or higher.

### Installation

1. Clone the repository:
   ```bash
   git clone https://github.com/yourusername/audio-anticom.git
   ```
2. Open the project in Android Studio.
3. Sync Project with Gradle Files.
4. Run on a physical device (recommended for FFmpeg performance).

## 🤝 Contributing

Contributions are welcome! Please feel free to submit a Pull Request.

## 📜 License

This project is licensed under the MIT License - see the LICENSE file for details.

---
*Built with ❤️ and privacy by the Advanced Agentic Coding Team.*
