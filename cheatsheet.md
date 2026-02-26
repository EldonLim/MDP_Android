# MDP Android Quiz Cheatsheet

---

## 1. PROJECT ARCHITECTURE OVERVIEW

### App Structure (Single Activity, Multiple Fragments)
```
MainActivity (AppCompatActivity)
├── HomeFragment        ← Grid map, robot control, obstacles
├── BluetoothFragment   ← Scan, pair, connect devices
└── MessagesFragment    ← Send/receive Bluetooth messages
```

### Navigation: BottomNavigationView + Navigation Component
- **activity_main.xml** → contains `BottomNavigationView` + `NavHostFragment`
- **mobile_navigation.xml** → defines 3 fragments as destinations, `startDestination = navigation_home`
- **bottom_nav_menu.xml** → 3 menu items (Home, Bluetooth, Messages) with icons

### Key Setup in `MainActivity.onCreate()`:
```java
binding = ActivityMainBinding.inflate(getLayoutInflater());
setContentView(binding.getRoot());
NavController navController = Navigation.findNavController(this, R.id.nav_host_fragment_activity_main);
NavigationUI.setupWithNavController(binding.navView, navController);
```

---

## 2. ANDROID ACTIVITY & FRAGMENT LIFECYCLE

### Activity Lifecycle
```
onCreate() → onStart() → onResume() → [RUNNING] → onPause() → onStop() → onDestroy()
```

### Fragment Lifecycle
```
onAttach() → onCreate() → onCreateView() → onViewCreated() → onResume()
         → onPause() → onDestroyView() → onDestroy() → onDetach()
```

### In This Project:
| Method | What Happens |
|---|---|
| `onCreateView()` | Inflate layout via ViewBinding, register BroadcastReceivers, initialize adapters |
| `onViewCreated()` | `findViewById()` for UI widgets, set click listeners |
| `onResume()` | Observe LiveData from ViewModel, update UI with current state |
| `onDestroyView()` | Set `binding = null` |
| `onDestroy()` | Unregister BroadcastReceivers via `LocalBroadcastManager` |

---

## 3. VIEW BINDING

Replaces `findViewById()`. Generates a binding class from XML layout.

```java
// In Activity:
ActivityMainBinding binding = ActivityMainBinding.inflate(getLayoutInflater());
setContentView(binding.getRoot());
BottomNavigationView navView = binding.navView;  // access by view ID

// In Fragment (onCreateView):
FragmentHomeBinding binding = FragmentHomeBinding.inflate(inflater, container, false);
View root = binding.getRoot();
return root;
```
- Must set `binding = null` in `onDestroyView()` to avoid memory leaks.

---

## 4. VIEWMODEL & LIVEDATA (MVVM Pattern)

### ViewModel
- Survives configuration changes (e.g., screen rotation)
- Created via: `new ViewModelProvider(this).get(HomeViewModel.class);`

### LiveData / MutableLiveData
- **MutableLiveData** → can `setValue()` / `postValue()` (use `postValue` from background thread)
- **LiveData** → read-only, returned to UI via getter

```java
// ViewModel:
private MutableLiveData<String> robotStatus = new MutableLiveData<>();
public LiveData<String> getRobotStatus() { return robotStatus; }
public void setRobotStatus(String s) { robotStatus.setValue(s); }

// Fragment (observe in onResume):
homeViewModel.getRobotStatus().observe(getViewLifecycleOwner(), new Observer<String>() {
    @Override
    public void onChanged(String s) {
        robotStatus.setText(s);  // update UI automatically when data changes
    }
});
```

### ViewModels in this project:
| ViewModel | LiveData Fields |
|---|---|
| `HomeViewModel` | `mReceivedText`, `robotStatus`, `targetStatus`, `Status` |
| `BluetoothViewModel` | `device` (connection status string) |
| `MessagesViewModel` | `deviceName` |

---

## 5. BROADCAST RECEIVERS & LOCALBROADCASTMANAGER

### What it does:
Enables communication between components (Activity ↔ Fragment, Fragment ↔ Fragment).

### Register (in `onCreateView`):
```java
LocalBroadcastManager.getInstance(requireActivity()).registerReceiver(
    mTextReceiver,
    new IntentFilter("getReceived")  // filter by action string
);
```

### Unregister (in `onDestroy`):
```java
LocalBroadcastManager.getInstance(requireActivity()).unregisterReceiver(mTextReceiver);
```

### Send Broadcast:
```java
Intent intent = new Intent("getConnectedDevice");
intent.putExtra("name", deviceName);
LocalBroadcastManager.getInstance(context).sendBroadcast(intent);
```

### Receive:
```java
private BroadcastReceiver mTextReceiver = new BroadcastReceiver() {
    @Override
    public void onReceive(Context context, Intent intent) {
        String textReceived = intent.getStringExtra("received");
        // process the message...
    }
};
```

### Broadcast flow in this app:
```
BluetoothFragment receives BT message via Handler
  → sendReceived(msg) broadcasts "getReceived" intent
    → HomeFragment.mTextReceiver receives it → updates map/robot
    → MessagesFragment.mTextReceiver receives it → shows in list
BluetoothFragment connection state changes
  → sendBluetoothStatus(name) broadcasts "getConnectedDevice" intent
    → HomeFragment.mNameReceiver receives it → updates BT status label
```

### System BroadcastReceiver (Bluetooth discovery):
```java
// Registered with context.registerReceiver() (NOT LocalBroadcastManager)
IntentFilter filter = new IntentFilter();
filter.addAction(BluetoothDevice.ACTION_FOUND);
filter.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
filter.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);
context.registerReceiver(bluetoothBroadcastReceiver, filter);
```

---

## 6. BLUETOOTH API

### Key Classes
| Class | Purpose |
|---|---|
| `BluetoothAdapter` | Represents the local BT adapter. Get with `BluetoothAdapter.getDefaultAdapter()` |
| `BluetoothDevice` | Represents a remote BT device |
| `BluetoothServerSocket` | Listening socket (server-side, `accept()` blocks) |
| `BluetoothSocket` | Connected socket for data transfer |

### UUID Used: `00001101-0000-1000-8000-00805F9B34FB` (SPP - Serial Port Profile)

### Permissions Required (AndroidManifest.xml):
```xml
<uses-permission android:name="android.permission.BLUETOOTH" />
<uses-permission android:name="android.permission.BLUETOOTH_ADMIN" />
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
<uses-permission android:name="android.permission.BLUETOOTH_SCAN" />
```

### Connection States:
```
STATE_NONE(0) → STATE_LISTEN(1) → STATE_CONNECTING(2) → STATE_CONNECTED(3)
                                                        → STATE_DISCONNECTED(4)
```

### 3 Threads in BluetoothController:

| Thread | Role |
|---|---|
| **AcceptThread** | Server-side. Calls `mAdapter.listenUsingRfcommWithServiceRecord(NAME, UUID)` then `mmServerSocket.accept()` (blocking). When connection accepted → calls `connected()` |
| **ConnectThread** | Client-side. Creates socket via `device.createRfcommSocketToServiceRecord(UUID)` then `mmSocket.connect()`. On success → calls `connected()` |
| **ConnectedThread** | Manages active connection. Reads from `InputStream` in loop, writes to `OutputStream`. Uses `Handler` to send messages to UI thread |

### Reading data (ConnectedThread.run):
```java
numBytes = mmInStream.read(mmBuffer);         // blocking read
Message readMsg = mHandler.obtainMessage(
    MessageConstants.MESSAGE_READ, numBytes, -1, mmBuffer);
readMsg.sendToTarget();                       // send to UI via Handler
```

### Writing data:
```java
mmOutStream.write(bytes);
```

### Handler Message Types (MessageConstants):
| Constant | Value | Purpose |
|---|---|---|
| `MESSAGE_STATE_CHANGE` | 1 | Connection state changed |
| `MESSAGE_READ` | 2 | Data received from remote |
| `MESSAGE_WRITE` | 3 | Data sent to remote |
| `MESSAGE_DEVICE_NAME` | 4 | Connected device name |
| `MESSAGE_TOAST` | 5 | Toast message to show |

### Handler in BluetoothFragment:
```java
public final Handler mHandler = new Handler(new Handler.Callback() {
    public boolean handleMessage(Message message) {
        switch (message.what) {
            case MESSAGE_STATE_CHANGE: // update UI based on message.arg1
            case MESSAGE_READ:         // readBuf = (byte[]) message.obj;
            case MESSAGE_DEVICE_NAME:  // message.getData().getString("device_name");
            case MESSAGE_TOAST:        // show toast
        }
    }
});
```

### Paired Devices:
```java
Set<BluetoothDevice> pairedDevices = bAdapter.getBondedDevices();
for (BluetoothDevice d : pairedDevices) {
    adapter.add(d.getName() + "\n" + d.getAddress());
}
```

### Scanning for Devices:
```java
bAdapter.startDiscovery();  // async → results come via ACTION_FOUND broadcast
```

### Connecting to Device:
```java
BluetoothDevice bDevice = bAdapter.getRemoteDevice(macAddress); // get by MAC
bController.connect(bDevice);
```

---

## 7. SINGLETON PATTERN

Used to share state across fragments/components.

### BluetoothControllerSingleton:
```java
public class BluetoothControllerSingleton {
    private static BluetoothController bController;
    public static BluetoothController getInstance(Handler handler) {
        if (bController == null) {
            bController = new BluetoothController(handler);
        }
        return bController;
    }
}
```

### DeviceSingleton (stores connected device name):
```java
public class DeviceSingleton {
    private static DeviceSingleton instance = null;
    private static String device = "";
    public static DeviceSingleton getInstance() {
        if (instance == null) instance = new DeviceSingleton();
        return instance;
    }
    public static String getDeviceName() { return getInstance().device; }
    public static void setDeviceName(String d) { getInstance().device = d; }
}
```

### MessageRepository (thread-safe message storage):
```java
public class MessageRepository {
    private static MessageRepository instance;
    private final List<String> Receivedmessages = Collections.synchronizedList(new ArrayList<>());
    private final List<String> Sentmessages = Collections.synchronizedList(new ArrayList<>());
    // addReceivedMessage(), addSentMessage() → add at index 0 (newest first)
    // getReceivedMessages() → returns copy of list (avoids ConcurrentModificationException)
}
```

---

## 8. GUI WIDGETS & LAYOUTS

### Layout Types Used:
| Layout | Description |
|---|---|
| `ConstraintLayout` | Flexible positioning with constraints (top-level) |
| `LinearLayout` | Children arranged in row (`horizontal`) or column (`vertical`) |
| `CardView` | Material card with rounded corners → `app:cardCornerRadius="20dp"` |
| `RelativeLayout` | Position children relative to each other or parent |

### Key Widgets:
| Widget | XML | Java Type | Purpose |
|---|---|---|---|
| `Button` | `<Button>` | `Button` | Clickable button (Reset, Start, Send, Scan) |
| `ToggleButton` | `<ToggleButton>` | `ToggleButton` | Two-state button (`textOn`/`textOff`) |
| `ImageButton` | `<ImageButton>` | `ImageButton` | Button with image (arrows, copy, clear) |
| `TextView` | `<TextView>` | `TextView` | Display text (status labels) |
| `EditText` | `<EditText>` | `EditText` | Text input (message input) |
| `ListView` | `<ListView>` | `ListView` | Scrollable list (devices, messages) |
| `RecyclerView` | `<RecyclerView>` | `RecyclerView` | Efficient scrollable list (obstacles) |
| `Spinner` | `<Spinner>` | `Spinner` | Dropdown selector (presets) |
| `ProgressBar` | `<ProgressBar>` | `ProgressBar` | Loading indicator (scanning) |
| `BottomNavigationView` | Material | `BottomNavigationView` | Bottom tab bar |

### Common Widget Attributes:
```xml
android:id="@+id/my_view"           <!-- unique ID, referenced as R.id.my_view -->
android:layout_width="match_parent"  <!-- fill parent / wrap_content / fixed dp -->
android:layout_height="wrap_content"
android:text="@string/button_start"  <!-- text from strings.xml -->
android:visibility="gone"            <!-- visible / invisible / gone -->
android:orientation="vertical"       <!-- for LinearLayout -->
android:background="@drawable/rounded_button"
android:fontFamily="@font/urbanist_semibold"
```

### Finding Views:
```java
// Via ViewBinding (preferred):
Button btn = binding.buttonStart;

// Via findViewById:
Button btn = getView().findViewById(R.id.button_start);
```

---

## 9. EVENT LISTENERS

### OnClickListener (Button/View):
```java
startBtn.setOnClickListener(new View.OnClickListener() {
    @Override
    public void onClick(View view) {
        map.sendMapToRpi();
    }
});
```

### OnCheckedChangeListener (ToggleButton):
```java
setRobot.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
    @Override
    public void onCheckedChanged(CompoundButton compoundButton, boolean isChecked) {
        map.setCanDrawRobot(isChecked);
    }
});
```

### OnItemClickListener (ListView):
```java
lvPairedDevices.setOnItemClickListener((adapterView, view, i, l) -> {
    String info = ((TextView) view).getText().toString();
    String address = info.substring(info.length() - 17); // MAC address
    connectDevice(address, deviceName);
});
```

### OnItemSelectedListener (Spinner):
```java
spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
    public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
        String selected = parent.getItemAtPosition(position).toString();
    }
    public void onNothingSelected(AdapterView<?> parent) { }
});
```

### OnTouchListener (RecyclerView drag):
```java
v.setOnTouchListener(new View.OnTouchListener() {
    public boolean onTouch(View view, MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:  // finger touches screen
            case MotionEvent.ACTION_UP:    // finger lifts
            case MotionEvent.ACTION_CANCEL:
        }
    }
});
```

---

## 10. RECYCLERVIEW (Obstacle List)

### Components:
1. **RecyclerAdapter** extends `RecyclerView.Adapter<RecyclerAdapter.ViewHolder>`
2. **ViewHolder** extends `RecyclerView.ViewHolder` — holds reference to views
3. **LayoutManager** — `GridLayoutManager(context, SPAN=2)` → 2-column grid

### Key Methods:
```java
// Create ViewHolder (inflate item layout):
public ViewHolder onCreateViewHolder(ViewGroup viewGroup, int viewType) {
    View v = LayoutInflater.from(viewGroup.getContext())
            .inflate(R.layout.obstacle_item, viewGroup, false);
    return new ViewHolder(v);
}

// Bind data to ViewHolder:
public void onBindViewHolder(ViewHolder viewHolder, int position) {
    viewHolder.getTextView().setText(mDataSet[position]);
}

// Return total items:
public int getItemCount() { return mDataSet.length; }
```

### Drag & Drop (obstacles onto map):
```java
ClipData data = ClipData.newPlainText("drag_data", textView.getText());
View.DragShadowBuilder shadowBuilder = new View.DragShadowBuilder(textView);
view.startDragAndDrop(data, shadowBuilder, null, 0);
```

---

## 11. ADAPTERS

### ArrayAdapter (ListView — devices & messages):
```java
ArrayAdapter<String> adapter = new ArrayAdapter<>(context, R.layout.device_item);
listView.setAdapter(adapter);
adapter.add("item");
adapter.clear();
adapter.notifyDataSetChanged();
```

### CustomSpinnerAdapter (extends ArrayAdapter):
```java
// Overrides getView() and getDropDownView() for custom styling
// Uses LayoutInflater.from(getContext()).inflate(R.layout.spinner_item_layout, parent, false);
```

---

## 12. CUSTOM VIEW: Map (extends View)

### Grid: 20×20 cells, drawn on `Canvas` using `Paint` objects

### Key `onDraw()` flow:
```java
protected void onDraw(Canvas canvas) {
    drawGrids(canvas);        // cell backgrounds + grid lines
    drawGridNumbers(canvas);  // axis labels 0-19
    drawObstacle(canvas);     // black cells with red face (direction)
    drawRobot(canvas);        // bitmap image based on direction (N/E/S/W)
    drawIdentifiedImage(canvas); // yellow face when image recognized
}
```

### Canvas Drawing:
```java
canvas.drawRect(rect, paint);           // draw rectangle
canvas.drawText("1", x, y, paint);      // draw text
canvas.drawBitmap(bitmap, null, rect, null); // draw image
canvas.drawLine(x1, y1, x2, y2, paint); // draw line
```

### Touch handling on Map:
- `canDrawRobot = true` → tap to place robot
- `canSetDirection = true` → tap to cycle obstacle direction
- Drag from RecyclerView → drop obstacle on grid cell

---

## 13. JSON COMMUNICATION (RpiController)

### Message Format Sent to RPi:
```json
{
  "type": "START_TASK",
  "data": {
    "task": "EXPLORATION",
    "robot": { "id": "R", "x": 1, "y": 1, "dir": "N" },
    "obstacles": [
      { "id": "1", "x": 5, "y": 10, "dir": "S" }
    ]
  }
}
```

### Navigation Commands:
```json
{ "type": "NAVIGATION", "data": { "commands": ["SF050"] } }
```
Commands: `SF050` (forward), `SB050` (backward), `LF090` (left), `RF090` (right)

### Messages Received from RPi:
- **COORDINATES** → robot position `{ "x": 5, "y": 10, "dir": "N" }`
- **IMAGE_RESULTS** → `{ "obs_id": "1", "img_id": "11" }`
- **PATH** → `{ "path": [[x,y,dir], ...] }`

### Sending to RPi:
```java
bController.write(jsonObj.toString().getBytes(StandardCharsets.UTF_8));
```

---

## 14. INTENT & INTENT EXTRAS

### Explicit Intent (enable Bluetooth):
```java
startActivity(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE));
```

### Intent with Extras (pass data between components):
```java
Intent intent = new Intent("getReceived");       // action string
intent.putExtra("received", messageString);      // key-value extra
LocalBroadcastManager.getInstance(ctx).sendBroadcast(intent);

// Receiving:
String msg = intent.getStringExtra("received");  // retrieve by key
```

---

## 15. TOAST MESSAGES

```java
Toast.makeText(context, "message", Toast.LENGTH_SHORT).show();

// Cancel previous toast before showing new one:
if (currentToast != null) currentToast.cancel();
currentToast = Toast.makeText(context, message, Toast.LENGTH_SHORT);
currentToast.show();
```

---

## 16. ANDROIDMANIFEST.XML

```xml
<!-- Permissions declared at top level -->
<uses-permission android:name="android.permission.BLUETOOTH" />

<!-- Single Activity declared with MAIN/LAUNCHER intent filter -->
<activity android:name=".MainActivity"
    android:exported="true"
    android:screenOrientation="portrait">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />         <!-- entry point -->
        <category android:name="android.intent.category.LAUNCHER" /> <!-- show in launcher -->
    </intent-filter>
</activity>
```

---

## 17. RESOURCES (R class)

| Resource Type | Path | Access in Java | Access in XML |
|---|---|---|---|
| Layout | `res/layout/*.xml` | `R.layout.activity_main` | `@layout/activity_main` |
| String | `res/values/strings.xml` | `R.string.app_name` | `@string/app_name` |
| Color | `res/values/colors.xml` | `R.color.pink_500` | `@color/pink_500` |
| Drawable | `res/drawable/*.xml` | `R.drawable.rounded_button` | `@drawable/rounded_button` |
| Menu | `res/menu/*.xml` | `R.menu.bottom_nav_menu` | `@menu/bottom_nav_menu` |
| Navigation | `res/navigation/*.xml` | | `@navigation/mobile_navigation` |
| ID | (from any XML) | `R.id.button_start` | `@+id/button_start` (define) / `@id/button_start` (reference) |

---

## 18. CONSTANTS CLASS

```java
public class Constants {
    public static final String ACTION_BLUETOOTH_MESSAGE_RECEIVED = 
        "com.example.mdp_android.ACTION_BLUETOOTH_MESSAGE_RECEIVED";
    public static final String EXTRA_BLUETOOTH_MESSAGE = 
        "com.example.mdp_android.EXTRA_BLUETOOTH_MESSAGE";
}
```
Used as action strings for `IntentFilter` and keys for `Intent.putExtra()`.

---

## 19. KEY JAVA CONCEPTS IN THIS PROJECT

### Synchronized Methods/Blocks
```java
public synchronized void connect(BluetoothDevice device) { ... }
// Only one thread can execute this method at a time
```

### Thread (BluetoothController inner classes)
```java
private class AcceptThread extends Thread {
    public void run() { /* runs in background thread */ }
    public void cancel() { mmServerSocket.close(); }
}
```

### Handler (thread communication: background → UI)
```java
// From background thread:
Message msg = mHandler.obtainMessage(MESSAGE_READ, numBytes, -1, buffer);
msg.sendToTarget();

// In UI thread (Handler.Callback):
public boolean handleMessage(Message message) {
    switch (message.what) { ... }
}
```

### Collections.synchronizedList
```java
List<String> messages = Collections.synchronizedList(new ArrayList<>());
// Thread-safe list — used in MessageRepository
```

---

## 20. QUICK REFERENCE: WHAT EACH CLASS DOES

| Class | Role |
|---|---|
| **MainActivity** | Entry point. Sets up navigation + BroadcastReceiver for BT messages |
| **HomeFragment** | Main UI: map grid, robot controls (arrows), obstacles, start/reset, presets |
| **BluetoothFragment** | BT device scanning, pairing, connecting. Lists paired/available devices |
| **MessagesFragment** | Send/receive text messages over BT. Copy/clear functionality |
| **BluetoothController** | Core BT logic: 3 threads (Accept, Connect, Connected), read/write data |
| **BluetoothControllerSingleton** | Singleton wrapper for BluetoothController |
| **DeviceSingleton** | Stores connected device name globally |
| **MessageRepository** | Thread-safe storage for sent/received messages |
| **RpiController** | JSON serialization/deserialization for RPi communication |
| **Map** | Custom View: 20×20 grid, draws robot/obstacles/paths on Canvas |
| **RecyclerAdapter** | Adapter for obstacle list RecyclerView with drag support |
| **HomeViewModel** | LiveData for robot status, target status, BT status text |
| **BluetoothViewModel** | LiveData for connected device display string |
| **MessagesViewModel** | LiveData for device name |
| **CustomSpinnerAdapter** | Custom styling for preset dropdown |
| **Constants** | Action strings and extra keys for broadcasts |

---

## 21. COMMON QUIZ PATTERNS

**Q: What does `setContentView(binding.getRoot())` do?**
A: Sets the Activity's visible layout to the root view of the inflated ViewBinding.

**Q: Why use `getViewLifecycleOwner()` instead of `this` in Fragment?**
A: Fragment can outlive its view. Using `getViewLifecycleOwner()` ensures LiveData observers are removed when the view is destroyed, preventing memory leaks.

**Q: What happens if you don't unregister a BroadcastReceiver?**
A: Memory leak — the receiver holds a reference to the context/fragment even after it's destroyed.

**Q: What is the purpose of `Handler` in BluetoothController?**
A: Sends messages from background threads (BT read/write) to the UI thread for safe UI updates.

**Q: Why use `synchronized` in BluetoothController methods?**
A: Multiple threads access shared state (mState, thread references). `synchronized` prevents race conditions.

**Q: What does `invalidate()` do on a custom View?**
A: Forces the view to re-draw by calling `onDraw()` again.

**Q: What is `UUID` in Bluetooth?**
A: Universally Unique Identifier — identifies the BT service. Both client and server must use the same UUID to connect. SPP UUID = `00001101-...`

**Q: Difference between `match_parent` and `wrap_content`?**
A: `match_parent` = fill entire parent. `wrap_content` = just big enough for content.

**Q: What does `LayoutInflater.inflate()` do?**
A: Converts XML layout file into actual View objects in memory.
