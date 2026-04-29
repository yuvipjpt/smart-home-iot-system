# IoT System Explanation

## 1. System Overview
This IoT system uses an ESP8266 microcontroller to manage up to 4 (scalable to 8) relays, acting as a smart hub. It connects to the user's home WiFi and provides a REST API. An Android application is used to set up the device and control the relays.

## 2. Boot Flow (ESP8266)
1. **Power On**: ESP8266 mounts LittleFS and reads `config.json` which stores `device_name`, `wifi_ssid`, `wifi_pass`, and relay configurations.
2. **WiFi Connection**:
   - If `wifi_ssid` is present, it attempts to connect (Station Mode).
   - If successful, it prints its local IP and starts the REST API server on port 80.
   - If connection fails or credentials are empty, it starts an Access Point (AP Mode) named `ESP8266_Config_XXXX`.
3. **Web Server**: Uses `ESPAsyncWebServer` to handle incoming JSON requests asynchronously without blocking the main loop.

## 3. Android App Flow
1. **Discovery & Connection**: The user connects their phone to the `ESP8266_Config` hotspot.
2. **Setup**: The app calls `/api/networks` to list local WiFi networks. The user selects their home WiFi and enters the password. The app posts this to `/api/connect`.
3. **Reboot**: The ESP saves the credentials and reboots, connecting to the home WiFi.
4. **Dashboard**: The Android app, now back on the home network, talks to the ESP's local IP, calling `/api/status` to show the dynamic relay names and toggle switches.
5. **Control**: Tapping a switch sends a POST to `/api/relay`. The state is saved in LittleFS so it persists across reboots.

## 4. Why This Architecture?
- **Asynchronous Web Server**: `ESPAsyncWebServer` allows the ESP8266 to handle multiple HTTP requests and large payloads without stalling.
- **LittleFS**: Better and more reliable than SPIFFS. Stores config so power outages don't reset names or last states.
- **JSON REST API**: Clean, standard, and easy to parse on Android using Retrofit/Gson.
- **Dynamic Relays**: Names and pin mappings are data-driven, allowing easy UI updates in the app.

## 5. Future Improvements
- **mDNS (Multicast DNS)**: Implement `ESP8266mDNS` so the Android app can reach the ESP at `http://mysmarthub.local` instead of searching for IP addresses.
- **Cloud Integration**: Add an MQTT client (like `PubSubClient`) or Firebase integration so the ESP8266 can be controlled remotely over the internet, not just locally.
- **Hardware Watchdog**: Implement a hardware or software watchdog timer to reboot the ESP if the WiFi connection hangs indefinitely.
- **Security**: Add basic authentication to the API endpoints so unauthorized users on the local network cannot toggle relays.
