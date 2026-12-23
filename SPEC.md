# Free Fire Keyboard & Mouse Mapper - Implementation Specification

## Overview
Android application that enables keyboard and mouse control for Free Fire (and similar games) through accessibility service touch injection and overlay-based visual mapping editor.

---

## 1. Architecture Overview

### Core Services
```
┌─────────────────────────────────────────────────────────────────┐
│                      MainActivity                                │
│  (Permissions, Service Toggle, Profile Selection)               │
└──────────────────────────┬──────────────────────────────────────┘
                           │
        ┌──────────────────┼──────────────────┐
        ▼                  ▼                  ▼
┌───────────────┐  ┌───────────────┐  ┌───────────────┐
│Accessibility  │  │  Overlay      │  │  InputListener│
│Service        │  │  Service      │  │  Service      │
│(Touch Inject) │  │(Visual Editor)│  │(Key/Mouse     │
└───────┬───────┘  └───────┬───────┘  │ Listeners)    │
        │                  │          └───────┬───────┘
        └──────────────────┼──────────────────┘
                           ▼
                  ┌─────────────────┐
                  │  MappingEngine  │
                  │  (Core Logic)   │
                  └────────┬────────┘
                           │
            ┌──────────────┼──────────────┐
            ▼              ▼              ▼
      ┌───────────┐ ┌───────────┐ ┌───────────┐
      │MouseLook  │ │  Touch    │ │  Profile  │
      │Engine     │ │ Injector  │ │ Manager   │
      └───────────┘ └───────────┘ └───────────┘
```

---

## 2. Component Specifications

### 2.1 AccessibilityService - `KeymappingAccessibilityService.java`

**Purpose:** System-level touch injection for game control

**Configuration (res/xml/accessibility_service_config.xml):**
```xml
<accessibility-service
    xmlns:android="http://schemas.android.com/apk/res/android"
    android:accessibilityEventTypes="typeAllMask"
    android:accessibilityFeedbackType="feedbackGeneric"
    android:accessibilityFlags="flagDefault|flagRequestTouchExplorationMode|flagIncludeNotImportantViews"
    android:canRetrieveWindowContent="true"
    android:canRequestTouchExploration="true"
    android:description="@string/accessibility_service_desc"
    android:notificationTimeout="100"
    android:packageNames="com.dts.freefireth,com.dts.freefiremax"
    android:settingsActivity="com.freefire.keymapper.ui.SettingsActivity" />
```

**Key Methods:**
```java
public class KeymappingAccessibilityService extends AccessibilityService {
    
    // Touch injection via GestureDescription
    public boolean injectTouch(float x, float y, int action) {
        // action: DOWN, MOVE, UP
        // Build GestureDescription.StrokeDescription
        // dispatchGesture(gesture, callback, handler)
    }
    
    // Multi-touch support for joystick + buttons
    public boolean injectMultiTouch(List<TouchPoint> points) { ... }
    
    // Check if target game is in foreground
    private boolean isTargetGameForeground() { ... }
    
    // Service lifecycle
    @Override onServiceConnected() { initializeTouchInjector(); }
    @Override onAccessibilityEvent(AccessibilityEvent event) { ... }
    @Override onInterrupt() { cleanup(); }
}
```

**Gesture Injection Pattern:**
```java
// Single tap
GestureDescription.Builder builder = new GestureDescription.Builder();
builder.addStroke(new GestureDescription.StrokeDescription(
    Path().apply { moveTo(x, y) },
    0, 50  // startTime, duration
));
dispatchGesture(builder.build(), callback, handler);

// Swipe/drag
Path path = new Path();
path.moveTo(startX, startY);
path.lineTo(endX, endY);
builder.addStroke(new GestureDescription.StrokeDescription(path, 0, duration));
```

---

### 2.2 OverlayService - `OverlayService.java`

**Purpose:** Floating visual editor overlay (SYSTEM_ALERT_WINDOW)

**Window LayoutParams:**
```java
WindowManager.LayoutParams params = new WindowManager.LayoutParams(
    WindowManager.LayoutParams.MATCH_PARENT,
    WindowManager.LayoutParams.MATCH_PARENT,
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O 
        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        : WindowManager.LayoutParams.TYPE_PHONE,
    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
    PixelFormat.TRANSLUCENT
);
params.gravity = Gravity.TOP | Gravity.START;
```

**Key Features:**
- Transparent full-screen overlay
- Touch passthrough for game interaction (except editor handles)
- Editor UI: draggable controls, grid snap, alignment guides
- Show/hide via notification tile or floating button

**Editor States:**
```java
enum EditorMode {
    IDLE,           // Normal gameplay, overlay hidden
    EDITING,        // Drag-drop active, controls selectable
    TESTING,        // Simulate input in editor
    PREVIEW         // Show mapping preview without injection
}
```

---

### 2.3 InputListenerService - `InputListenerService.java`

**Purpose:** Capture physical keyboard/mouse events

**Keyboard Listener:**
```java
public class KeyboardListener implements View.OnKeyListener {
    @Override
    public boolean onKey(View v, int keyCode, KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            mappingEngine.onKeyDown(keyCode, event);
        } else if (event.getAction() == KeyEvent.ACTION_UP) {
            mappingEngine.onKeyUp(keyCode, event);
        }
        return true; // Consume event
    }
}
```

**Mouse Listener (Generic Motion):**
```java
public class MouseListener implements View.OnGenericMotionListener {
    @Override
    public boolean onGenericMotion(View v, MotionEvent event) {
        if ((event.getSource() & InputDevice.SOURCE_MOUSE) != 0) {
            switch (event.getAction()) {
                case MotionEvent.ACTION_HOVER_MOVE:
                case MotionEvent.ACTION_MOVE:
                    float deltaX = event.getAxisValue(MotionEvent.AXIS_X);
                    float deltaY = event.getAxisValue(MotionEvent.AXIS_Y);
                    mouseLookEngine.processMouseDelta(deltaX, deltaY);
                    break;
                case MotionEvent.ACTION_BUTTON_PRESS:
                case MotionEvent.ACTION_BUTTON_RELEASE:
                    int button = event.getButtonState();
                    mappingEngine.onMouseButton(button, event.getAction());
                    break;
                case MotionEvent.ACTION_SCROLL:
                    float vScroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
                    mappingEngine.onScroll(vScroll);
                    break;
            }
        }
        return true;
    }
}
```

**Gamepad/Controller Support:**
```java
// OnGenericMotionListener for joystick axes
// AXIS_X, AXIS_Y, AXIS_Z, AXIS_RZ, AXIS_HAT_X, AXIS_HAT_Y
// Button handling via OnKeyListener (KEYCODE_BUTTON_A, B, X, Y, L1, R1, etc.)
```

---

### 2.4 MappingEngine - `MappingEngine.java`

**Purpose:** Central coordinator translating physical input → touch actions

**Core Data Structures:**
```java
public class MappingEngine {
    private MappingProfile activeProfile;
    private TouchInjector touchInjector;
    private MouseLookEngine mouseLookEngine;
    private Map<Integer, ControlMapping> keyMappings;      // KeyCode → Mapping
    private Map<Integer, ControlMapping> mouseButtonMappings; // MouseButton → Mapping
    private Set<Integer> pressedKeys = new HashSet<>();
    
    // Input processing
    public void onKeyDown(int keyCode, KeyEvent event) {
        ControlMapping mapping = keyMappings.get(keyCode);
        if (mapping != null) {
            pressedKeys.add(keyCode);
            mapping.executePress(touchInjector);
        }
    }
    
    public void onKeyUp(int keyCode, KeyEvent event) {
        ControlMapping mapping = keyMappings.get(keyCode);
        if (mapping != null) {
            pressedKeys.remove(keyCode);
            mapping.executeRelease(touchInjector);
        }
    }
    
    public void onMouseDelta(float dx, float dy) {
        if (mouseLookEngine.isActive()) {
            mouseLookEngine.processDelta(dx, dy, touchInjector);
        }
    }
    
    // Profile switching
    public void setActiveProfile(MappingProfile profile) { ... }
    public MappingProfile getActiveProfile() { ... }
}
```

---

### 2.5 MouseLookEngine - `MouseLookEngine.java`

**Purpose:** Convert physical mouse movement → camera rotation via touch swipes

**Configuration:**
```java
public class MouseLookConfig {
    float sensitivityX = 1.0f;      // Horizontal sensitivity
    float sensitivityY = 1.0f;      // Vertical sensitivity
    boolean invertY = false;        // Invert vertical axis
    float acceleration = 1.0f;      // Mouse acceleration curve
    int swipeDurationMs = 16;       // Duration per swipe gesture (60fps)
    float deadzone = 0.5f;          // Ignore tiny movements
    boolean relativeMode = true;    // Relative vs absolute positioning
}
```

**Algorithm:**
```java
public class MouseLookEngine {
    private MouseLookConfig config;
    private float accumulatedX = 0;
    private float accumulatedY = 0;
    private boolean isActive = false;
    private RectF lookRegion;       // Screen region for mouse look
    
    public void processMouseDelta(float dx, float dy, TouchInjector injector) {
        if (!isActive) return;
        
        // Apply sensitivity and acceleration
        dx *= config.sensitivityX * config.acceleration;
        dy *= config.sensitivityY * config.acceleration;
        if (config.invertY) dy = -dy;
        
        // Deadzone
        if (Math.abs(dx) < config.deadzone && Math.abs(dy) < config.deadzone) return;
        
        // Accumulate for smooth swipes
        accumulatedX += dx;
        accumulatedY += dy;
        
        // Generate swipe gesture from center of look region
        float centerX = lookRegion.centerX();
        float centerY = lookRegion.centerY();
        float endX = centerX + accumulatedX;
        float endY = centerY + accumulatedY;
        
        // Clamp to region bounds
        endX = Math.max(lookRegion.left, Math.min(lookRegion.right, endX));
        endY = Math.max(lookRegion.top, Math.min(lookRegion.bottom, endY));
        
        // Inject swipe
        injector.injectSwipe(centerX, centerY, endX, endY, config.swipeDurationMs);
        
        // Reset accumulation (relative mode)
        accumulatedX = 0;
        accumulatedY = 0;
    }
    
    public void setLookRegion(RectF region) { this.lookRegion = region; }
    public void setActive(boolean active) { this.isActive = active; }
}
```

---

### 2.6 TouchInjector - `TouchInjector.java`

**Purpose:** Low-level touch injection via AccessibilityService

```java
public class TouchInjector {
    private KeymappingAccessibilityService accessibilityService;
    private Handler mainHandler = new Handler(Looper.getMainLooper());
    
    // Single touch
    public boolean injectTouch(float x, float y, int action) {
        return accessibilityService.injectTouch(x, y, action);
    }
    
    // Swipe gesture
    public boolean injectSwipe(float startX, float startY, 
                                float endX, float endY, int durationMs) {
        Path path = new Path();
        path.moveTo(startX, startY);
        path.lineTo(endX, endY);
        
        GestureDescription.Builder builder = new GestureDescription.Builder();
        builder.addStroke(new GestureDescription.StrokeDescription(
            path, 0, durationMs
        ));
        
        return accessibilityService.dispatchGesture(
            builder.build(), 
            new GestureResultCallback() {
                @Override public void onCompleted(GestureDescription gd) {}
                @Override public void onCancelled(GestureDescription gd) {}
            },
            mainHandler
        );
    }
    
    // Multi-touch for simultaneous joystick + buttons
    public boolean injectMultiTouch(List<TouchPoint> points) {
        GestureDescription.Builder builder = new GestureDescription.Builder();
        
        for (TouchPoint point : points) {
            Path path = new Path();
            path.moveTo(point.x, point.y);
            // For hold: zero-duration stroke at position
            builder.addStroke(new GestureDescription.StrokeDescription(
                path, 0, point.durationMs
            ));
        }
        
        return accessibilityService.dispatchGesture(
            builder.build(), callback, mainHandler
        );
    }
    
    // Hold and release
    public boolean injectHold(float x, float y, int durationMs) { ... }
    public boolean injectRelease(float x, float y) { ... }
}
```

---

## 3. Data Models

### 3.1 MappingProfile - `MappingProfile.java`
```java
@Entity(tableName = "mapping_profiles")
public class MappingProfile {
    @PrimaryKey(autoGenerate = true)
    public long id;
    
    @ColumnInfo
    public String name;
    
    @ColumnInfo
    public String gamePackageName;  // e.g., "com.dts.freefireth"
    
    @ColumnInfo
    public int screenWidth;         // Base resolution for mapping
    public int screenHeight;
    
    @ColumnInfo
    public long createdAt;
    public long updatedAt;
    
    @ColumnInfo
    public boolean isDefault;
    
    // Transient - loaded from mappings table
    @Ignore
    public List<ControlMapping> mappings = new ArrayList<>();
    
    @Ignore
    public MouseLookRegion mouseLookRegion;
    
    // JSON serialization for import/export
    public String toJson() { ... }
    public static MappingProfile fromJson(String json) { ... }
}
```

### 3.2 ControlMapping - `ControlMapping.java`
```java
@Entity(tableName = "control_mappings")
public class ControlMapping {
    @PrimaryKey(autoGenerate = true)
    public long id;
    
    @ColumnInfo(index = true)
    public long profileId;
    
    @ColumnInfo
    public int inputType;           // TYPE_KEY, TYPE_MOUSE_BUTTON, TYPE_GAMEPAD_BUTTON
    
    @ColumnInfo
    public int inputCode;           // KeyCode, MouseButton, GamepadButton
    
    @ColumnInfo
    public int actionType;          // ACTION_TAP, ACTION_HOLD, ACTION_SWIPE, ACTION_JOYSTICK
    
    // Touch target
    @ColumnInfo
    public float targetX;           // Normalized 0-1
    public float targetY;
    public float targetWidth;       // For regions (joystick, swipe area)
    public float targetHeight;
    
    // Action parameters
    @ColumnInfo
    public int swipeDurationMs;     // For swipe actions
    public float swipeEndX;         // Normalized end point
    public float swipeEndY;
    
    @ColumnInfo
    public int holdDurationMs;      // For hold actions
    
    @ColumnInfo
    public String joystickId;       // Reference to VirtualJoystick
    
    @ColumnInfo
    public boolean enabled = true;
    
    // Execution
    public void executePress(TouchInjector injector) { ... }
    public void executeRelease(TouchInjector injector) { ... }
}
```

### 3.3 VirtualButton - `VirtualButton.java`
```java
public class VirtualButton {
    public String id;
    public float x, y;              // Normalized position (0-1)
    public float width, height;     // Normalized size (0-1)
    public String label;            // Display text
    public int iconResId;           // Optional icon
    public int color;               // Button color
    public float opacity = 0.8f;
    
    // Visual states
    public boolean isPressed = false;
    public boolean isVisible = true;
    
    // Editor
    public boolean isSelected = false;
    public boolean isDragging = false;
}
```

### 3.4 VirtualJoystick - `VirtualJoystick.java`
```java
public class VirtualJoystick {
    public String id;
    public float centerX, centerY;  // Normalized base position
    public float baseRadius;        // Outer ring radius (normalized)
    public float stickRadius;       // Inner stick radius (normalized)
    public int mode;                // MODE_FIXED, MODE_FOLLOW, MODE_DYNAMIC
    
    // Visual
    public int baseColor = 0x80FFFFFF;
    public int stickColor = 0xCCFFFFFF;
    public float opacity = 0.7f;
    
    // Runtime state
    public float currentStickX = 0; // -1 to 1
    public float currentStickY = 0;
    public boolean isActive = false;
    public int activePointerId = -1;
    
    // Mapping to touch injection
    public RectF getTouchRegion() { ... }
    public void updateStickPosition(float x, float y) { ... }
    public void reset() { ... }
}
```

### 3.5 MouseLookRegion - `MouseLookRegion.java`
```java
public class MouseLookRegion {
    public String id;
    public float x, y;              // Normalized top-left
    public float width, height;     // Normalized size
    public boolean enabled = true;
    public MouseLookConfig config;  // Sensitivity, inversion, etc.
    
    // Visual editor
    public int borderColor = 0xFF00FF00;
    public int fillColor = 0x2200FF00;
    public boolean showInEditor = true;
    
    public RectF getScreenRect(int screenWidth, int screenHeight) {
        return new RectF(
            x * screenWidth, y * screenHeight,
            (x + width) * screenWidth, (y + height) * screenHeight
        );
    }
    
    public boolean contains(float x, float y) { ... }
}
```

---

## 4. Storage Layer

### 4.1 ProfileRepository - `ProfileRepository.java`
```java
@Dao
public interface ProfileDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(MappingProfile profile);
    
    @Update
    void update(MappingProfile profile);
    
    @Delete
    void delete(MappingProfile profile);
    
    @Query("SELECT * FROM mapping_profiles WHERE gamePackageName = :pkg ORDER BY updatedAt DESC")
    List<MappingProfile> getProfilesForGame(String pkg);
    
    @Query("SELECT * FROM mapping_profiles WHERE id = :id")
    MappingProfile getById(long id);
    
    @Query("SELECT * FROM mapping_profiles WHERE isDefault = 1 AND gamePackageName = :pkg")
    MappingProfile getDefaultProfile(String pkg);
}

@Dao
public interface MappingDao {
    @Insert
    long insert(ControlMapping mapping);
    
    @Update
    void update(ControlMapping mapping);
    
    @Delete
    void delete(ControlMapping mapping);
    
    @Query("SELECT * FROM control_mappings WHERE profileId = :profileId")
    List<ControlMapping> getMappingsForProfile(long profileId);
    
    @Query("DELETE FROM control_mappings WHERE profileId = :profileId")
    void deleteAllForProfile(long profileId);
}

@Database(entities = {MappingProfile.class, ControlMapping.class}, version = 1)
public abstract class AppDatabase extends RoomDatabase {
    public abstract ProfileDao profileDao();
    public abstract MappingDao mappingDao();
}
```

### 4.2 PreferencesManager - `PreferencesManager.java`
```java
public class PreferencesManager {
    private static final String PREFS_NAME = "keymapper_prefs";
    private SharedPreferences prefs;
    
    // Keys
    private static final String KEY_MOUSE_SENSITIVITY_X = "mouse_sens_x";
    private static final String KEY_MOUSE_SENSITIVITY_Y = "mouse_sens_y";
    private static final String KEY_MOUSE_INVERT_Y = "mouse_invert_y";
    private static final String KEY_MOUSE_ACCELERATION = "mouse_accel";
    private static final String KEY_MOUSE_DEADZONE = "mouse_deadzone";
    private static final String KEY_ACTIVE_PROFILE_ID = "active_profile_id";
    private static final String KEY_OVERLAY_ENABLED = "overlay_enabled";
    private static final String KEY_EDITOR_GRID_SNAP = "editor_grid_snap";
    private static final String KEY_EDITOR_GRID_SIZE = "editor_grid_size";
    private static final String KEY_ACCESSIBILITY_GRANTED = "a11y_granted";
    private static final String KEY_OVERLAY_PERMISSION = "overlay_perm";
    private static final String KEY_FIRST_LAUNCH = "first_launch";
    private static final String KEY_HAPTIC_FEEDBACK = "haptic_feedback";
    private static final String KEY_SOUND_FEEDBACK = "sound_feedback";
    
    // Getters/Setters with defaults
    public float getMouseSensitivityX() { 
        return prefs.getFloat(KEY_MOUSE_SENSITIVITY_X, 1.0f); 
    }
    public void setMouseSensitivityX(float v) { 
        prefs.edit().putFloat(KEY_MOUSE_SENSITIVITY_X, v).apply(); 
    }
    // ... similar for all settings
}
```

---

## 5. UI Components

### 5.1 MainActivity - `MainActivity.java`
```java
public class MainActivity extends AppCompatActivity {
    
    // UI Elements
    private Button btnEnableAccessibility;
    private Button btnEnableOverlay;
    private Spinner profileSpinner;
    private Switch switchServiceEnabled;
    private TextView tvStatus;
    private Button btnOpenEditor;
    private Button btnSettings;
    private Button btnProfileManager;
    
    // Permission Request Codes
    private static final int REQ_OVERLAY_PERMISSION = 1001;
    private static final int REQ_ACCESSIBILITY = 1002;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Check permissions
        // Load active profile
        // Update UI state
        // Start services if enabled
    }
    
    private void checkPermissions() {
        // Accessibility: startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        // Overlay: Settings.canDrawOverlays() + Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
    }
    
    private void updateServiceState() {
        // Toggle AccessibilityService + OverlayService
        // Save preference
    }
}
```

**Layout (res/layout/activity_main.xml):**
```xml
<LinearLayout xmlns:android="..."
    android:orientation="vertical"
    android:padding="16dp">
    
    <!-- Status Card -->
    <MaterialCardView>
        <TextView android:id="@+id/tvStatus" 
            android:text="Service: Stopped" />
    </MaterialCardView>
    
    <!-- Permissions -->
    <Button android:id="@+id/btnEnableAccessibility"
        android:text="Enable Accessibility Service" />
    <Button android:id="@+id/btnEnableOverlay"
        android:text="Enable Overlay Permission" />
    
    <!-- Profile Selection -->
    <Spinner android:id="@+id/profileSpinner" />
    
    <!-- Main Controls -->
    <Switch android:id="@+id/switchServiceEnabled"
        android:text="Enable KeyMapper" />
    
    <!-- Action Buttons -->
    <Button android:id="@+id/btnOpenEditor"
        android:text="Open Visual Editor" />
    <Button android:id="@+id/btnProfileManager"
        android:text="Manage Profiles" />
    <Button android:id="@+id/btnSettings"
        android:text="Settings" />
</LinearLayout>
```

---

### 5.2 EditorActivity - `EditorActivity.java`
```java
public class EditorActivity extends AppCompatActivity {
    private MappingEditorView editorView;
    private ControlPalette controlPalette;
    private FloatingActionButton btnSave;
    private FloatingActionButton btnTest;
    private FloatingActionButton btnUndo;
    private FloatingActionButton btnRedo;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Full screen, hide system bars
        // Load active profile into editorView
        // Setup palette with control types
    }
    
    // Handle save: serialize profile, update repository
    // Handle test: launch test mode with current mappings
}
```

---

### 5.3 MappingEditorView - `MappingEditorView.java` (Custom View)
```java
public class MappingEditorView extends ViewGroup {
    
    // Editor state
    private EditorMode mode = EditorMode.EDITING;
    private MappingProfile currentProfile;
    private List<DraggableControl> controls = new ArrayList<>();
    private DraggableControl selectedControl = null;
    
    // Grid
    private boolean showGrid = true;
    private float gridSize = 48f; // dp
    private boolean snapToGrid = true;
    
    // Visual guides
    private float[] alignmentGuidesX = new float[0];
    private float[] alignmentGuidesY = new float[0];
    
    // Touch handling
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                return handleTouchDown(event);
            case MotionEvent.ACTION_MOVE:
                return handleTouchMove(event);
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                return handleTouchUp(event);
        }
        return true;
    }
    
    // Drawing
    @Override
    protected void onDraw(Canvas canvas) {
        // Draw grid
        if (showGrid) drawGrid(canvas);
        
        // Draw mouse look region
        if (currentProfile.mouseLookRegion != null) {
            drawMouseLookRegion(canvas, currentProfile.mouseLookRegion);
        }
        
        // Draw all controls
        for (DraggableControl control : controls) {
            control.draw(canvas, control == selectedControl);
        }
        
        // Draw alignment guides
        drawAlignmentGuides(canvas);
    }
    
    // Control management
    public void addControl(ControlType type) { ... }
    public void removeControl(DraggableControl control) { ... }
    public void selectControl(DraggableControl control) { ... }
    public void deselectAll() { ... }
    
    // Serialization
    public MappingProfile toProfile() { ... }
    public void loadProfile(MappingProfile profile) { ... }
}
```

---

### 5.4 DraggableControl - `DraggableControl.java`
```java
public abstract class DraggableControl {
    public String id;
    public float x, y;           // Position (normalized 0-1)
    public float width, height;  // Size (normalized 0-1)
    public int controlType;      // TYPE_BUTTON, TYPE_JOYSTICK, TYPE_MOUSE_LOOK
    
    // Visual
    public Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    public Paint selectedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    public boolean isSelected = false;
    public boolean isDragging = false;
    private float dragStartX, dragStartY;
    
    // Touch handling
    public boolean contains(float x, float y) { ... }
    public void startDrag(float x, float y) { ... }
    public void updateDrag(float x, float y) { ... }
    public void endDrag(float x, float y, MappingEditorView editor) { ... }
    
    // Drawing
    public abstract void draw(Canvas canvas, boolean selected);
    public abstract void drawSelected(Canvas canvas);
    
    // Serialization
    public abstract ControlMapping toMapping();
    public static DraggableControl fromMapping(ControlMapping mapping) { ... }
}
```

**Concrete Types:**
```java
// Button control
public class ButtonControl extends DraggableControl {
    public String label = "A";
    public int iconResId = 0;
    public int backgroundColor = 0xCC333333;
    public int textColor = 0xFFFFFFFF;
    
    @Override draw() { 
        // Rounded rect + label/icon 
        // Selected: show resize handles, key binding indicator
    }
}

// Joystick control
public class JoystickControl extends DraggableControl {
    public int mode = VirtualJoystick.MODE_FIXED;
    public float baseRadius = 0.15f;
    public float stickRadius = 0.06f;
    
    @Override draw() {
        // Outer ring (base)
        // Inner circle (stick) - show at center or offset if previewing
        // Selected: show mode indicator, radius handles
    }
}

// Mouse look region
public class MouseLookControl extends DraggableControl {
    public MouseLookConfig config = new MouseLookConfig();
    
    @Override draw() {
        // Semi-transparent rectangle with crosshair center
        // Selected: show sensitivity handles, config button
    }
}
```

---

### 5.5 ControlPalette - `ControlPalette.java`
```java
public class ControlPalette extends RecyclerView.Adapter<ControlPalette.ViewHolder> {
    
    private List<ControlType> controlTypes = Arrays.asList(
        new ControlType("Button", ControlType.TYPE_BUTTON, R.drawable.ic_button),
        new ControlType("Joystick", ControlType.TYPE_JOYSTICK, R.drawable.ic_joystick),
        new ControlType("Mouse Look", ControlType.TYPE_MOUSE_LOOK, R.drawable.ic_mouse),
        new ControlType("D-Pad", ControlType.TYPE_DPAD, R.drawable.ic_dpad),
        new ControlType("Trigger", ControlType.TYPE_TRIGGER, R.drawable.ic_trigger)
    );
    
    // Drag to editor via OnDragListener
    // Or tap to add at center
}
```

---

### 5.6 SettingsActivity - `SettingsActivity.java`
```java
public class SettingsActivity extends AppCompatActivity {
    
    // Mouse Look Settings
    private SeekBar sbSensitivityX, sbSensitivityY;
    private Switch swInvertY;
    private SeekBar sbAcceleration;
    private SeekBar sbDeadzone;
    private SeekBar sbSwipeDuration;
    
    // General Settings
    private Switch swHapticFeedback;
    private Switch swSoundFeedback;
    private Switch swEditorGridSnap;
    private SeekBar sbEditorGridSize;
    private Switch swAutoStartService;
    
    // Profile Settings
    private Button btnExportProfile;
    private Button btnImportProfile;
    private Button btnResetDefaults;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Load preferences
        // Setup listeners
        // Apply changes immediately to MappingEngine
    }
}
```

---

### 5.7 ProfileManagerActivity - `ProfileManagerActivity.java`
```java
public class ProfileManagerActivity extends AppCompatActivity {
    private RecyclerView rvProfiles;
    private ProfileAdapter adapter;
    private FloatingActionButton fabCreateProfile;
    
    // Profile list with: name, game, last modified, default badge
    // Actions: set default, duplicate, rename, export, delete
    // Import from file (JSON)
    // Create new profile wizard
}
```

---

## 6. AndroidManifest.xml

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="com.freefire.keymapper">
    
    <!-- Permissions -->
    <uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_TYPE_SPECIAL_USE" />
    <uses-permission android:name="android.permission.VIBRATE" />
    <uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" />
    <uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" />
    
    <!-- Accessibility Service -->
    <queries>
        <package android:name="com.dts.freefireth" />
        <package android:name="com.dts.freefiremax" />
        <package android:name="com.garena.game.kg" />
    </queries>
    
    <application
        android:name=".KeymapperApplication"
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:theme="@style/Theme.Keymapper">
        
        <!-- Main Activity -->
        <activity
            android:name=".ui.MainActivity"
            android:exported="true"
            android:launchMode="singleTop">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
        
        <!-- Editor Activity (fullscreen) -->
        <activity
            android:name=".ui.EditorActivity"
            android:theme="@style/Theme.Keymapper.Fullscreen"
            android:launchMode="singleTop" />
        
        <!-- Settings -->
        <activity android:name=".ui.SettingsActivity" />
        <activity android:name=".ui.ProfileManagerActivity" />
        
        <!-- Accessibility Service -->
        <service
            android:name=".service.KeymappingAccessibilityService"
            android:label="@string/accessibility_service_name"
            android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"
            android:exported="true">
            <intent-filter>
                <action android:name="android.accessibilityservice.AccessibilityService" />
            </intent-filter>
            <meta-data
                android:name="android.accessibilityservice"
                android:resource="@xml/accessibility_service_config" />
        </service>
        
        <!-- Overlay Service -->
        <service
            android:name=".service.OverlayService"
            android:exported="false"
            android:foregroundServiceType="specialUse" />
        
        <!-- Input Listener Service -->
        <service
            android:name=".service.InputListenerService"
            android:exported="false" />
        
        <!-- Broadcast Receiver for boot completion -->
        <receiver
            android:name=".receiver.BootReceiver"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED" />
            </intent-filter>
        </receiver>
    </application>
</manifest>
```

---

## 7. Utility Classes

### 7.1 PermissionUtils - `PermissionUtils.java`
```java
public class PermissionUtils {
    
    public static boolean hasOverlayPermission(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return Settings.canDrawOverlays(context);
        }
        return true;
    }
    
    public static void requestOverlayPermission(Activity activity, int requestCode) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + activity.getPackageName()));
            activity.startActivityForResult(intent, requestCode);
        }
    }
    
    public static boolean isAccessibilityServiceEnabled(Context context, Class<?> serviceClass) {
        String enabledServices = Settings.Secure.getString(
            context.getContentResolver(),
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        );
        if (enabledServices == null) return false;
        
        TextUtils.SimpleStringSplitter splitter = new TextUtils.SimpleStringSplitter(':');
        splitter.setString(enabledServices);
        while (splitter.hasNext()) {
            if (splitter.next().contains(serviceClass.getName())) {
                return true;
            }
        }
        return false;
    }
    
    public static void openAccessibilitySettings(Context context) {
        Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        context.startActivity(intent);
    }
}
```

---

### 7.2 InputUtils - `InputUtils.java`
```java
public class InputUtils {
    
    // Key code to string mapping
    public static String keyCodeToString(int keyCode) { ... }
    public static int stringToKeyCode(String str) { ... }
    
    // Mouse button constants
    public static final int MOUSE_BUTTON_LEFT = 1;
    public static final int MOUSE_BUTTON_RIGHT = 2;
    public static final int MOUSE_BUTTON_MIDDLE = 4;
    public static final int MOUSE_BUTTON_BACK = 8;
    public static final int MOUSE_BUTTON_FORWARD = 16;
    
    // Gamepad button mapping
    public static final int GAMEPAD_A = KeyEvent.KEYCODE_BUTTON_A;      // 96
    public static final int GAMEPAD_B = KeyEvent.KEYCODE_BUTTON_B;      // 97
    public static final int GAMEPAD_X = KeyEvent.KEYCODE_BUTTON_X;      // 99
    public static final int GAMEPAD_Y = KeyEvent.KEYCODE_BUTTON_Y;      // 100
    public static final int GAMEPAD_L1 = KeyEvent.KEYCODE_BUTTON_L1;    // 102
    public static final int GAMEPAD_R1 = KeyEvent.KEYCODE_BUTTON_R1;    // 103
    public static final int GAMEPAD_L2 = KeyEvent.KEYCODE_BUTTON_L2;    // 104
    public static final int GAMEPAD_R2 = KeyEvent.KEYCODE_BUTTON_R2;    // 105
    public static final int GAMEPAD_START = KeyEvent.KEYCODE_BUTTON_START; // 108
    public static final int GAMEPAD_SELECT = KeyEvent.KEYCODE_BUTTON_SELECT; // 109
    public static final int GAMEPAD_THUMBL = KeyEvent.KEYCODE_BUTTON_THUMBL; // 106
    public static final int GAMEPAD_THUMBR = KeyEvent.KEYCODE_BUTTON_THUMBR; // 107
    public static final int GAMEPAD_DPAD_UP = KeyEvent.KEYCODE_DPAD_UP;
    public static final int GAMEPAD_DPAD_DOWN = KeyEvent.KEYCODE_DPAD_DOWN;
    public static final int GAMEPAD_DPAD_LEFT = KeyEvent.KEYCODE_DPAD_LEFT;
    public static final int GAMEPAD_DPAD_RIGHT = KeyEvent.KEYCODE_DPAD_RIGHT;
    
    // Normalize screen coordinates
    public static float normalizeX(float x, int screenWidth) { return x / screenWidth; }
    public static float normalizeY(float y, int screenHeight) { return y / screenHeight; }
    public static float denormalizeX(float nx, int screenWidth) { return nx * screenWidth; }
    public static float denormalizeY(float ny, int screenHeight) { return ny * screenHeight; }
}
```

---

## 8. Implementation Phases

### Phase 1: Core Infrastructure (Week 1-2)
1. Project setup, Gradle config (Room, Material Design)
2. AndroidManifest with all permissions and services
3. AccessibilityService basic structure + touch injection
4. OverlayService with basic window management
5. Room database + ProfileRepository

### Phase 2: Mapping Engine (Week 2-3)
1. MappingEngine core logic
2. TouchInjector with GestureDescription
3. MouseLookEngine with sensitivity config
4. InputListenerService (keyboard + mouse)
5. Basic key-to-touch mapping

### Phase 3: Visual Editor (Week 3-4)
1. MappingEditorView custom ViewGroup
2. DraggableControl hierarchy (Button, Joystick, MouseLook)
3. ControlPalette for adding controls
4. Grid, snap, alignment guides
5. EditorActivity integration

### Phase 4: Profile System (Week 4)
1. ProfileManagerActivity
2. JSON import/export
3. Profile switching in MainActivity
4. Default profile per game

### Phase 5: Settings & Polish (Week 5)
1. SettingsActivity with all options
2. Haptic/sound feedback
3. Auto-start on boot
4. Notification tile for quick toggle
5. Testing & bug fixes

### Phase 6: Advanced Features (Week 6+)
1. Gamepad/controller support
2. Macro/sequence support
3. Per-game sensitivity profiles
4. Cloud sync (optional)
5. Community profile sharing

---

## 9. Key Technical Considerations

### Touch Injection Reliability
- Use `GestureDescription` API (API 24+) for reliable injection
- Handle service interruption gracefully
- Verify target package before injecting
- Use `FLAG_INCLUDE_NOT_IMPORTANT_VIEWS` for game compatibility

### Performance
- Minimize allocation in touch injection path
- Reuse Path, GestureDescription.Builder objects
- Batch multi-touch into single dispatchGesture call
- Keep MappingEngine logic lightweight

### Game Compatibility
- Test with Free Fire Thailand (com.dts.freefireth)
- Test with Free Fire MAX (com.dts.freefiremax)
- Handle different screen resolutions (normalize coordinates)
- Handle game updates that may change UI layout

### Security/Privacy
- No network permission required (local only)
- No data collection
- Accessibility service only used for touch injection
- Overlay only for editor, not during gameplay

---

## 10. Testing Checklist

- [ ] Accessibility service enables/disables correctly
- [ ] Overlay permission request works
- [ ] Touch injection works in Free Fire
- [ ] Mouse look smooth, no jitter
- [ ] Keyboard keys map to correct touch positions
- [ ] Visual editor: drag, drop, resize, delete
- [ ] Grid snap and alignment guides work
- [ ] Profiles save/load correctly
- [ ] JSON import/export works
- [ ] Settings persist across restarts
- [ ] Service survives device reboot
- [ ] Multi-touch (joystick + buttons) works
- [ ] Gamepad controls work
- [ ] No memory leaks in services
- [ ] Battery usage minimal

---

## 11. Dependencies (build.gradle)

```gradle
dependencies {
    // AndroidX
    implementation "androidx.core:core-ktx:1.12.0"
    implementation "androidx.appcompat:appcompat:1.6.1"
    implementation "com.google.android.material:material:1.11.0"
    implementation "androidx.constraintlayout:constraintlayout:2.1.4"
    
    // Room Database
    def room_version = "2.6.1"
    implementation "androidx.room:room-runtime:$room_version"
    kapt "androidx.room:room-compiler:$room_version"
    implementation "androidx.room:room-ktx:$room_version"
    
    // Coroutines
    implementation "org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3"
    
    // JSON (for profile import/export)
    implementation "com.google.code.gson:gson:2.10.1"
    
    // Testing
    testImplementation "junit:junit:4.13.2"
    androidTestImplementation "androidx.test.ext:junit:1.1.5"
    androidTestImplementation "androidx.test.espresso:espresso-core:3.5.1"
}
```

---

## 12. File Structure Summary

```
app/src/main/
├── java/com/freefire/keymapper/
│   ├── KeymapperApplication.java
│   ├── service/
│   │   ├── KeymappingAccessibilityService.java
│   │   ├── OverlayService.java
│   │   └── InputListenerService.java
│   ├── engine/
│   │   ├── MappingEngine.java
│   │   ├── MouseLookEngine.java
│   │   └── TouchInjector.java
│   ├── model/
│   │   ├── MappingProfile.java
│   │   ├── ControlMapping.java
│   │   ├── VirtualButton.java
│   │   ├── VirtualJoystick.java
│   │   └── MouseLookRegion.java
│   ├── ui/
│   │   ├── MainActivity.java
│   │   ├── EditorActivity.java
│   │   ├── SettingsActivity.java
│   │   ├── ProfileManagerActivity.java
│   │   └── editor/
│   │       ├── MappingEditorView.java
│   │       ├── DraggableControl.java
│   │       ├── ButtonControl.java
│   │       ├── JoystickControl.java
│   │       ├── MouseLookControl.java
│   │       └── ControlPalette.java
│   ├── storage/
│   │   ├── ProfileRepository.java
│   │   ├── PreferencesManager.java
│   │   ├── AppDatabase.java
│   │   ├── ProfileDao.java
│   │   └── MappingDao.java
│   ├── util/
│   │   ├── PermissionUtils.java
│   │   └── InputUtils.java
│   └── receiver/
│       └── BootReceiver.java
├── res/
│   ├── layout/
│   │   ├── activity_main.xml
│   │   ├── activity_editor.xml
│   │   ├── activity_settings.xml
│   │   ├── activity_profile_manager.xml
│   │   ├── item_profile.xml
│   │   └── item_control_palette.xml
│   ├── xml/
│   │   └── accessibility_service_config.xml
│   ├── values/
│   │   ├── strings.xml
│   │   ├── colors.xml
│   │   ├── themes.xml
│   │   └── dimens.xml
│   ├── drawable/
│   │   ├── ic_button.xml
│   │   ├── ic_joystick.xml
│   │   ├── ic_mouse.xml
│   │   ├── ic_dpad.xml
│   │   └── ic_trigger.xml
│   └── menu/
│       └── editor_menu.xml
└── AndroidManifest.xml
```

---

*End of Specification Document*
