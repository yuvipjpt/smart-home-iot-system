#include <Arduino.h>
#include <ESP8266WiFi.h>
#include <ESPAsyncTCP.h>
#include <ESPAsyncWebServer.h>
#include <AsyncJson.h>
#include <ArduinoJson.h>
#include <LittleFS.h>
#include <WiFiUdp.h>

// Config struct
struct Relay {
  int id;
  String name;
  bool state;
  int pin;
};

String deviceName = "My Smart ESP8266";
String wifiSSID = "";
String wifiPass = "";
Relay relays[4] = {
  {1, "Relay 1", false, 5},   // GPIO5  (D1)
  {2, "Relay 2", false, 4},   // GPIO4  (D2)
  {3, "Relay 3", false, 14},  // GPIO14 (D5)
  {4, "Relay 4", false, 12}   // GPIO12 (D6)
};
const int NUM_RELAYS = 4;

// AP Credentials
const char* AP_SSID = "ESP8266_Config";

// Web server on port 80
AsyncWebServer server(80);

// UDP for discovery
WiFiUDP udp;
const int UDP_PORT = 8888;

// Hardware Reset Button (FLASH button)
const int RESET_BUTTON_PIN = 0;
unsigned long buttonPressTime = 0;
bool buttonPressed = false;

void loadConfig() {
  if (!LittleFS.begin()) {
    Serial.println("An Error has occurred while mounting LittleFS");
    return;
  }
  
  File file = LittleFS.open("/config.json", "r");
  if (!file) {
    Serial.println("Failed to open file for reading");
    return;
  }

  size_t size = file.size();
  std::unique_ptr<char[]> buf(new char[size]);
  file.readBytes(buf.get(), size);
  
  StaticJsonDocument<1024> doc;
  DeserializationError error = deserializeJson(doc, buf.get());
  if (error) {
    Serial.println("Failed to parse config file");
    return;
  }

  deviceName = doc["device_name"].as<String>();
  wifiSSID = doc["wifi_ssid"].as<String>();
  wifiPass = doc["wifi_pass"].as<String>();
  
  JsonArray relaysArray = doc["relays"];
  for (int i = 0; i < NUM_RELAYS && i < relaysArray.size(); i++) {
    relays[i].id = relaysArray[i]["id"].as<int>();
    relays[i].name = relaysArray[i]["name"].as<String>();
    relays[i].state = relaysArray[i]["state"].as<bool>();
    relays[i].pin = relaysArray[i]["pin"].as<int>();
  }
  
  file.close();
}

void saveConfig() {
  File file = LittleFS.open("/config.json", "w");
  if (!file) {
    Serial.println("Failed to open file for writing");
    return;
  }

  StaticJsonDocument<1024> doc;
  doc["device_name"] = deviceName;
  doc["wifi_ssid"] = wifiSSID;
  doc["wifi_pass"] = wifiPass;
  
  JsonArray relaysArray = doc.createNestedArray("relays");
  for (int i = 0; i < NUM_RELAYS; i++) {
    JsonObject relay = relaysArray.createNestedObject();
    relay["id"] = relays[i].id;
    relay["name"] = relays[i].name;
    relay["state"] = relays[i].state;
    relay["pin"] = relays[i].pin;
  }

  serializeJson(doc, file);
  file.close();
}

void setupRelays() {
  for (int i = 0; i < NUM_RELAYS; i++) {
    pinMode(relays[i].pin, OUTPUT);
    // Active low or active high depending on your relay module. We'll assume active HIGH here.
    digitalWrite(relays[i].pin, relays[i].state ? HIGH : LOW);
  }
}

void setupWiFi() {
  if (wifiSSID != "") {
    Serial.println("Attempting to connect to WiFi: " + wifiSSID);
    WiFi.mode(WIFI_STA);
    WiFi.begin(wifiSSID.c_str(), wifiPass.c_str());
    
    int retries = 0;
    while (WiFi.status() != WL_CONNECTED && retries < 20) {
      delay(500);
      Serial.print(".");
      retries++;
    }
    Serial.println();
    
    if (WiFi.status() == WL_CONNECTED) {
      Serial.println("Connected to WiFi!");
      Serial.print("IP Address: ");
      Serial.println(WiFi.localIP());
      return;
    }
    Serial.println("Failed to connect to WiFi. Falling back to AP mode.");
  }
  
  // Fallback to AP Mode
  Serial.println("Starting AP Mode");
  WiFi.mode(WIFI_AP);
  String apName = String(AP_SSID) + "_" + String(ESP.getChipId(), HEX);
  WiFi.softAP(apName.c_str());
  Serial.print("AP IP Address: ");
  Serial.println(WiFi.softAPIP());
}

void setupServer() {
  // Add CORS headers for testing from external clients
  DefaultHeaders::Instance().addHeader("Access-Control-Allow-Origin", "*");
  DefaultHeaders::Instance().addHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
  DefaultHeaders::Instance().addHeader("Access-Control-Allow-Headers", "Content-Type");

  // Handle OPTIONS for CORS
  server.onNotFound([](AsyncWebServerRequest *request){
    if (request->method() == HTTP_OPTIONS) {
      request->send(200);
    } else {
      request->send(404, "application/json", "{\"error\":\"Not found\"}");
    }
  });

  // GET /api/status
  server.on("/api/status", HTTP_GET, [](AsyncWebServerRequest *request){
    StaticJsonDocument<1024> doc;
    doc["device_name"] = deviceName;
    doc["mode"] = (WiFi.getMode() == WIFI_AP) ? "AP" : "STA";
    
    JsonArray relaysArray = doc.createNestedArray("relays");
    for (int i = 0; i < NUM_RELAYS; i++) {
      JsonObject relay = relaysArray.createNestedObject();
      relay["id"] = relays[i].id;
      relay["name"] = relays[i].name;
      relay["state"] = relays[i].state;
    }
    
    String response;
    serializeJson(doc, response);
    request->send(200, "application/json", response);
  });

  // GET /api/networks - Scan WiFi (Note: WiFi scan is asynchronous, simplified block here)
  server.on("/api/networks", HTTP_GET, [](AsyncWebServerRequest *request){
    int n = WiFi.scanNetworks();
    StaticJsonDocument<1024> doc;
    JsonArray networks = doc.createNestedArray("networks");
    for (int i = 0; i < n; i++) {
      JsonObject net = networks.createNestedObject();
      net["ssid"] = WiFi.SSID(i);
      net["rssi"] = WiFi.RSSI(i);
      net["encryption"] = WiFi.encryptionType(i);
    }
    String response;
    serializeJson(doc, response);
    request->send(200, "application/json", response);
  });

  // POST /api/connect - JSON Body: {"ssid":"...", "pass":"...", "device_name":"..."}
  server.addHandler(new AsyncCallbackJsonWebHandler("/api/connect", [](AsyncWebServerRequest *request, JsonVariant &json) {
    JsonObject jsonObj = json.as<JsonObject>();
    if (jsonObj.containsKey("ssid")) {
      wifiSSID = jsonObj["ssid"].as<String>();
      wifiPass = jsonObj.containsKey("pass") ? jsonObj["pass"].as<String>() : "";
      if (jsonObj.containsKey("device_name")) {
        deviceName = jsonObj["device_name"].as<String>();
      }
      saveConfig();
      request->send(200, "application/json", "{\"status\":\"success\", \"message\":\"Rebooting to connect...\"}");
      delay(1000);
      ESP.restart();
    } else {
      request->send(400, "application/json", "{\"error\":\"Missing ssid\"}");
    }
  }));

  // POST /api/relay - JSON Body: {"id":1, "state":true}
  server.addHandler(new AsyncCallbackJsonWebHandler("/api/relay", [](AsyncWebServerRequest *request, JsonVariant &json) {
    JsonObject jsonObj = json.as<JsonObject>();
    if (jsonObj.containsKey("id") && jsonObj.containsKey("state")) {
      int id = jsonObj["id"].as<int>();
      bool state = jsonObj["state"].as<bool>();
      
      bool found = false;
      for (int i = 0; i < NUM_RELAYS; i++) {
        if (relays[i].id == id) {
          relays[i].state = state;
          digitalWrite(relays[i].pin, state ? HIGH : LOW);
          found = true;
          break;
        }
      }
      
      if (found) {
        saveConfig();
        request->send(200, "application/json", "{\"status\":\"success\"}");
      } else {
        request->send(404, "application/json", "{\"error\":\"Relay not found\"}");
      }
    } else {
      request->send(400, "application/json", "{\"error\":\"Invalid payload\"}");
    }
  }));

  // POST /api/config - Update device/relay names
  server.addHandler(new AsyncCallbackJsonWebHandler("/api/config", [](AsyncWebServerRequest *request, JsonVariant &json) {
    JsonObject jsonObj = json.as<JsonObject>();
    if (jsonObj.containsKey("device_name")) {
      deviceName = jsonObj["device_name"].as<String>();
    }
    if (jsonObj.containsKey("relays")) {
      JsonArray relaysArray = jsonObj["relays"].as<JsonArray>();
      for (JsonObject relayItem : relaysArray) {
        int id = relayItem["id"].as<int>();
        String name = relayItem["name"].as<String>();
        for (int i = 0; i < NUM_RELAYS; i++) {
          if (relays[i].id == id) {
            relays[i].name = name;
            break;
          }
        }
      }
    }
    saveConfig();
    request->send(200, "application/json", "{\"status\":\"success\"}");
  }));

  // POST /api/reset - Factory reset
  server.on("/api/reset", HTTP_POST, [](AsyncWebServerRequest *request){
    LittleFS.format();
    request->send(200, "application/json", "{\"status\":\"success\", \"message\":\"Device resetting...\"}");
    delay(1000);
    ESP.restart();
  });

  server.begin();
}

void setup() {
  Serial.begin(115200);
  delay(1000);
  Serial.println("\n\n--- ESP8266 IoT System ---");
  
  pinMode(RESET_BUTTON_PIN, INPUT_PULLUP);
  
  loadConfig();
  setupRelays();
  setupWiFi();
  setupServer();
  
  udp.begin(UDP_PORT);
  Serial.printf("UDP discovery started on port %d\n", UDP_PORT);
}

void loop() {
  // Check physical reset button (hold for 5 seconds)
  if (digitalRead(RESET_BUTTON_PIN) == LOW) {
    if (!buttonPressed) {
      buttonPressed = true;
      buttonPressTime = millis();
    } else if (millis() - buttonPressTime > 5000) {
      Serial.println("Factory Reset triggered by physical button!");
      LittleFS.format();
      delay(1000);
      ESP.restart();
    }
  } else {
    buttonPressed = false;
  }

  // AsyncWebServer handles everything asynchronously.
  // UDP discovery handling
  int packetSize = udp.parsePacket();
  if (packetSize) {
    char packetBuffer[255];
    int len = udp.read(packetBuffer, 255);
    if (len > 0) {
      packetBuffer[len] = 0;
    }
    
    if (String(packetBuffer) == "DISCOVER_IOT_DEVICE") {
      StaticJsonDocument<256> doc;
      doc["device_name"] = deviceName;
      doc["ip"] = WiFi.localIP().toString();
      if (WiFi.getMode() == WIFI_AP || WiFi.getMode() == WIFI_AP_STA) {
        doc["ip"] = WiFi.softAPIP().toString();
      }
      doc["mode"] = (WiFi.getMode() == WIFI_AP) ? "AP" : "STA";
      
      String response;
      serializeJson(doc, response);
      
      udp.beginPacket(udp.remoteIP(), udp.remotePort());
      udp.write(response.c_str(), response.length());
      udp.endPacket();
    }
  }
}

