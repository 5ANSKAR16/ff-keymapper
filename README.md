# Free Fire KeyMapper

A dedicated Android application for playing Garena Free Fire with an external keyboard and mouse. Provides customizable keymapping with a visual drag-and-drop editor.

## Features

### Core Features
- **Keyboard & Mouse Mapping**: Map any keyboard key or mouse button to touchscreen actions
- **Visual Editor**: Drag-and-drop interface for positioning controls on screen
- **Mouse Look**: Use physical mouse movement to control in-game camera
- **Multiple Profiles**: Save and switch between different control layouts
- **Import/Export**: Share profiles as JSON files

### Control Types
- **Single Tap Button**: Tap once when key pressed
- **Hold Button**: Hold touch while key pressed
- **Virtual Joystick**: Directional movement control
- **Mouse Look Region**: Mouse movement controls camera
- **Left/Right Click Mapping**: Dedicated mouse button actions
- **Scroll Wheel Mapping**: Mouse wheel actions
- **Multi-Key Mapping**: Multiple keys trigger sequence
- **Custom Touch Action**: Custom gesture support

### Default Layout (WASD + Mouse)
- **W/A/S/D**: Movement
- **Left Click**: Fire/Shoot
- **Right Click**: Aim/Scope
- **Space**: Jump
- **Shift**: Sprint
- **C**: Crouch
- **Z**: Prone
- **R**: Reload
- **F**: Interact/Pick Up
- **1-4**: Weapon slots
- **Tab**: Inventory
- **Esc**: Menu

## Technical Architecture

### Services
1. **KeymappingAccessibilityService** - Core touch injection via Android AccessibilityService
2. **OverlayService** - Floating editor overlay (SYSTEM_ALERT_WINDOW)
3. **InputListenerService** - Keyboard/mouse event processing

### Engines
1. **MappingEngine** - Central coordinator translating physical input → touch actions
2. **MouseLookEngine** - Converts mouse movement to camera control swipes

### Data Layer
- **Room Database** - Profiles and controls persistence
- **SharedPreferences** - Settings and preferences
- **GSON** - JSON import/export

### UI
- **MainActivity** - Profile management, service control
- **EditorActivity** - Visual drag-and-drop editor
- **SettingsActivity** - Sensitivity, editor, general settings
- **ProfileManagerActivity** - Advanced profile management

## Requirements
- Android 7.0 (API 24) or higher
- Accessibility Service permission
- Overlay Permission (Draw over other apps)
- Free Fire installed (com.dts.freefireth or compatible package)

## Setup Instructions

1. **Install the app** from APK or build from source
2. **Grant Overlay Permission**: Settings → Apps → Free Fire KeyMapper → Display over other apps
3. **Enable Accessibility Service**: Settings → Accessibility → Free Fire KeyMapper → Turn on
4. **Create a Profile**: Open app → Create Profile → Name it
5. **Customize Controls**: Open Editor → Drag controls to match Free Fire UI
6. **Launch Free Fire**: Use "Launch Game" button or open Free Fire normally
7. **Play**: Controls automatically activate when Free Fire is in foreground

## Building from Source

```bash
# Clone repository
git clone <repository-url>

# Open in Android Studio
# Build → Make Project (Ctrl+F9)
# Build → Build Bundle(s)/APK(s) → Build APK(s)
```

## Project Structure

```
app/
├── src/main/
│   ├── java/com/freefire/keymapper/
│   │   ├── model/           # Data models (Profile, Controls, Input)
│   │   ├── engine/          # MappingEngine, MouseLookEngine
│   │   ├── service/         # Accessibility, Overlay, Input services
│   │   ├── storage/         # Room DB, Repository, Preferences
│   │   ├── ui/              # Activities, Editor views
│   │   │   └── editor/      # MappingEditorView, components
│   │   └── util/            # PermissionUtils, InputUtils, BootReceiver
│   ├── res/
│   │   ├── layout/          # Activity layouts
│   │   ├── menu/            # Menu resources
│   │   ├── values/          # Strings, colors, themes, dimens
│   │   └── xml/             # Accessibility config, file provider
│   └── AndroidManifest.xml
├── build.gradle.kts
└── proguard-rules.pro
```

## Important Notes

### Compatibility
- Uses Android's **AccessibilityService** for touch injection (authorized mechanism)
- Does **not** use root, Magisk, or system-level modifications
- Respects Free Fire's anti-cheat - only simulates touch input
- Some games may block accessibility-based input injection

### Limitations
- Mouse look requires AccessibilityService gestures (API 24+)
- Overlay editor requires SYSTEM_ALERT_WINDOW permission
- Performance depends on device and Android version
- Not compatible with games that block accessibility services

### Safety
- No network permissions required for core functionality
- No data collection or analytics
- Profiles stored locally on device
- Open source - audit the code

## License

MIT License - See LICENSE file for details.

## Disclaimer

This application is not affiliated with, endorsed by, or connected to Garena or Free Fire. It is an independent tool for accessibility and input customization. Use at your own risk and in accordance with Free Fire's Terms of Service.