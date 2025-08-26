#include <WiFi.h>
#include <WebServer.h>
#include <DHT.h>
#include <ArduinoJson.h>

// WiFi credentials - UPDATE THESE WITH YOUR WIFI DETAILS
const char* ssid = "YOUR_WIFI_SSID";          // Replace with your WiFi SSID
const char* password = "YOUR_WIFI_PASSWORD";   // Replace with your WiFi password

// DHT22 sensor setup
#define DHT_PIN 4
#define DHT_TYPE DHT22
DHT dht(DHT_PIN, DHT_TYPE);

// Soil moisture sensor setup
#define SOIL_MOISTURE_PIN A0
#define MOISTURE_POWER_PIN 7

// Web server
WebServer server(80);

// Sensor readings
float temperature = 0;
float humidity = 0;
float soilMoisture = 0;

void setup() {
  Serial.begin(115200);

  // Initialize sensors
  dht.begin();
  pinMode(MOISTURE_POWER_PIN, OUTPUT);
  digitalWrite(MOISTURE_POWER_PIN, LOW);

  // Connect to WiFi
  connectToWiFi();

  // Setup web server routes
  setupServerRoutes();

  // Start server
  server.begin();
  Serial.println("HTTP server started");
  Serial.print("ESP32 IP address: ");
  Serial.println(WiFi.localIP());
}

void loop() {
  server.handleClient();

  // Read sensors every 2 seconds
  static unsigned long lastReading = 0;
  if (millis() - lastReading > 2000) {
    readSensors();
    lastReading = millis();
  }

  delay(10);
}

void connectToWiFi() {
  WiFi.begin(ssid, password);
  Serial.print("Connecting to WiFi");

  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print(".");
  }

  Serial.println();
  Serial.println("WiFi connected!");
  Serial.print("IP address: ");
  Serial.println(WiFi.localIP());
}

void setupServerRoutes() {
  // CORS headers for all responses
  server.onNotFound([]() {
    server.sendHeader("Access-Control-Allow-Origin", "*");
    server.sendHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
    server.sendHeader("Access-Control-Allow-Headers", "Content-Type");
    server.send(404, "text/plain", "Not found");
  });

  // Handle OPTIONS requests for CORS
  server.on("/", HTTP_OPTIONS, []() {
    server.sendHeader("Access-Control-Allow-Origin", "*");
    server.sendHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
    server.sendHeader("Access-Control-Allow-Headers", "Content-Type");
    server.send(200);
  });

  // Status endpoint
  server.on("/status", HTTP_GET, []() {
    server.sendHeader("Access-Control-Allow-Origin", "*");
    server.sendHeader("Content-Type", "application/json");

    DynamicJsonDocument doc(200);
    doc["status"] = "online";
    doc["device"] = "ESP32 Agricultural Monitor";
    doc["ip"] = WiFi.localIP().toString();
    doc["uptime"] = millis();

    String response;
    serializeJson(doc, response);
    server.send(200, "application/json", response);
  });

  // Sensor data endpoint
  server.on("/data", HTTP_GET, []() {
    server.sendHeader("Access-Control-Allow-Origin", "*");
    server.sendHeader("Content-Type", "application/json");

    // Read fresh sensor data
    readSensors();

    DynamicJsonDocument doc(300);
    doc["temperature"] = temperature;
    doc["humidity"] = humidity;
    doc["moisture"] = soilMoisture;
    doc["timestamp"] = millis();
    doc["unit_temp"] = "celsius";
    doc["unit_humidity"] = "percent";
    doc["unit_moisture"] = "percent";

    String response;
    serializeJson(doc, response);
    server.send(200, "application/json", response);

    // Debug output
    Serial.println("Sensor data requested:");
    Serial.println(response);
  });

  // Individual sensor endpoints
  server.on("/temperature", HTTP_GET, []() {
    server.sendHeader("Access-Control-Allow-Origin", "*");
    server.sendHeader("Content-Type", "application/json");

    DynamicJsonDocument doc(150);
    doc["temperature"] = temperature;
    doc["unit"] = "celsius";
    doc["timestamp"] = millis();

    String response;
    serializeJson(doc, response);
    server.send(200, "application/json", response);
  });

  server.on("/humidity", HTTP_GET, []() {
    server.sendHeader("Access-Control-Allow-Origin", "*");
    server.sendHeader("Content-Type", "application/json");

    DynamicJsonDocument doc(150);
    doc["humidity"] = humidity;
    doc["unit"] = "percent";
    doc["timestamp"] = millis();

    String response;
    serializeJson(doc, response);
    server.send(200, "application/json", response);
  });

  server.on("/moisture", HTTP_GET, []() {
    server.sendHeader("Access-Control-Allow-Origin", "*");
    server.sendHeader("Content-Type", "application/json");

    DynamicJsonDocument doc(150);
    doc["moisture"] = soilMoisture;
    doc["unit"] = "percent";
    doc["timestamp"] = millis();

    String response;
    serializeJson(doc, response);
    server.send(200, "application/json", response);
  });

  // Root endpoint with basic info
  server.on("/", HTTP_GET, []() {
    server.sendHeader("Access-Control-Allow-Origin", "*");
    server.sendHeader("Content-Type", "text/html");

    String html = "<html><body>";
    html += "<h1>ESP32 Agricultural Monitor</h1>";
    html += "<h2>Current Readings:</h2>";
    html += "<p>Temperature: " + String(temperature) + " °C</p>";
    html += "<p>Humidity: " + String(humidity) + " %</p>";
    html += "<p>Soil Moisture: " + String(soilMoisture) + " %</p>";
    html += "<h2>Available Endpoints:</h2>";
    html += "<ul>";
    html += "<li><a href='/status'>/status</a> - Device status</li>";
    html += "<li><a href='/data'>/data</a> - All sensor data (JSON)</li>";
    html += "<li><a href='/temperature'>/temperature</a> - Temperature data</li>";
    html += "<li><a href='/humidity'>/humidity</a> - Humidity data</li>";
    html += "<li><a href='/moisture'>/moisture</a> - Moisture data</li>";
    html += "</ul>";
    html += "<p>IP Address: " + WiFi.localIP().toString() + "</p>";
    html += "</body></html>";

    server.send(200, "text/html", html);
  });
}

void readSensors() {
  // Read DHT22 sensor
  float newTemperature = dht.readTemperature();
  float newHumidity = dht.readHumidity();

  // Check if DHT readings are valid
  if (!isnan(newTemperature) && !isnan(newHumidity)) {
    temperature = newTemperature;
    humidity = newHumidity;
  } else {
    Serial.println("Failed to read from DHT sensor!");
  }

  // Read soil moisture sensor
  digitalWrite(MOISTURE_POWER_PIN, HIGH);
  delay(10);
  int moistureValue = analogRead(SOIL_MOISTURE_PIN);
  digitalWrite(MOISTURE_POWER_PIN, LOW);

  // Convert to percentage (adjust these values based on your sensor)
  // Dry soil: ~1023 (0%), Wet soil: ~300 (100%)
  soilMoisture = map(moistureValue, 1023, 300, 0, 100);
  soilMoisture = constrain(soilMoisture, 0, 100);

  // Debug output
  Serial.print("Temperature: ");
  Serial.print(temperature);
  Serial.print(" °C, Humidity: ");
  Serial.print(humidity);
  Serial.print(" %, Soil Moisture: ");
  Serial.print(soilMoisture);
  Serial.println(" %");
}
