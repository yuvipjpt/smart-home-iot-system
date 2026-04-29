# ESP8266 IoT System API Documentation

The ESP8266 hosts a RESTful API to communicate with the Android application.
Base URL: `http://<ESP_IP_ADDRESS>` (By default in AP mode, this is `http://192.168.4.1`)

## 1. System Status
Retrieves current device info, mode, and relay states.
- **Endpoint**: `/api/status`
- **Method**: `GET`
- **Response** (200 OK):
```json
{
  "device_name": "Living Room Hub",
  "mode": "STA",
  "relays": [
    { "id": 1, "name": "Fan", "state": false },
    { "id": 2, "name": "Light", "state": true }
  ]
}
```

## 2. Scan Networks
Retrieves available WiFi networks nearby.
- **Endpoint**: `/api/networks`
- **Method**: `GET`
- **Response** (200 OK):
```json
{
  "networks": [
    { "ssid": "HomeWiFi", "rssi": -65, "encryption": 3 },
    { "ssid": "GuestNetwork", "rssi": -80, "encryption": 4 }
  ]
}
```

## 3. Connect to WiFi
Sends credentials for the ESP8266 to connect to the local network. The ESP will reboot.
- **Endpoint**: `/api/connect`
- **Method**: `POST`
- **Content-Type**: `application/json`
- **Request Body**:
```json
{
  "ssid": "HomeWiFi",
  "pass": "supersecretpassword"
}
```
- **Response** (200 OK):
```json
{
  "status": "success",
  "message": "Rebooting to connect..."
}
```

## 4. Control Relay
Toggles a relay ON or OFF.
- **Endpoint**: `/api/relay`
- **Method**: `POST`
- **Content-Type**: `application/json`
- **Request Body**:
```json
{
  "id": 1,
  "state": true
}
```
- **Response** (200 OK):
```json
{
  "status": "success"
}
```

## 5. Update Configuration
Updates device name and relay names.
- **Endpoint**: `/api/config`
- **Method**: `POST`
- **Content-Type**: `application/json`
- **Request Body**:
```json
{
  "device_name": "Bedroom Hub",
  "relays": [
    { "id": 1, "name": "Ceiling Fan" },
    { "id": 2, "name": "Desk Lamp" }
  ]
}
```
- **Response** (200 OK):
```json
{
  "status": "success"
}
```
