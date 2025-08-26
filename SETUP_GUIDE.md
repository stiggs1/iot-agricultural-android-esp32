# Quick Setup Guide 🚀

## Step 1: ESP32 Hardware Setup

### Required Components:
- ESP32 board
- DHT22 sensor
- Soil moisture sensor
- Breadboard + jumper wires

### Wiring:
```
DHT22:
- VCC → ESP32 3.3V
- Data → ESP32 GPIO 4
- GND → ESP32 GND

Soil Moisture:
- VCC → ESP32 GPIO 7
- Signal → ESP32 A0
- GND → ESP32 GND
```

## Step 2: ESP32 Software Setup

1. Install Arduino IDE
2. Add ESP32 board support:
   - File → Preferences
   - Add: `https://dl.espressif.com/dl/package_esp32_index.json`
   - Tools → Board → Boards Manager → Search "ESP32" → Install

3. Install libraries:
   - Sketch → Include Library → Manage Libraries
   - Install: "DHT sensor library" and "ArduinoJson"

4. Open `esp32_agricultural_sensors.cpp`
5. Update WiFi credentials:
   ```cpp
   const char* ssid = "YOUR_WIFI_NAME";
   const char* password = "YOUR_WIFI_PASSWORD";
   ```
6. Upload to ESP32
7. Open Serial Monitor → Note the IP address

## Step 3: Android App Setup

### Option A: Use Android Studio
1. Install Android Studio
2. Open `android-iot-agriculture` folder
3. Build and run on your device

### Option B: Pre-built APK (if available)
1. Enable "Unknown Sources" in Android settings
2. Install the APK file
3. Grant internet permissions

## Step 4: Connect & Monitor

1. Open the Android app
2. Enter the ESP32 IP address (from Serial Monitor)
3. Tap "Connect to ESP32"
4. View real-time sensor data in pie charts!

## Troubleshooting 🔧

**Can't connect?**
- Both devices must be on same WiFi network
- Check ESP32 IP address in Serial Monitor
- Ensure ESP32 is powered and running

**No sensor data?**
- Verify wiring connections
- Check Serial Monitor for error messages
- Test sensors individually

**App crashes?**
- Restart the app
- Check device memory/storage
- Ensure internet permissions are granted

## Test Your Setup 🧪

1. **ESP32 Test**: Visit `http://ESP32_IP_ADDRESS` in a web browser
2. **Sensor Test**: Check Serial Monitor for sensor readings
3. **API Test**: Visit `http://ESP32_IP_ADDRESS/data` for JSON response

---

**You're ready to monitor your agriculture! 🌱📊**
