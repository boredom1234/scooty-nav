// Scooty Nav HUD: BLE peripheral that renders Google Maps navigation on a 128x160 TFT.
#include <Adafruit_GFX.h>
#include <Adafruit_ST7735.h>
#include <NimBLEDevice.h>
#include <Preferences.h>
#include <SPI.h>

#include "hud.h"
#include "ota.h"
#include "protocol.h"
#include "test_glyphs.h"
#include "version.h"

namespace {

constexpr int8_t kSckPin = 12;
constexpr int8_t kMosiPin = 11;
constexpr int8_t kCsPin = 10;
constexpr int8_t kDcPin = 9;
constexpr int8_t kResetPin = 8;

constexpr char kDeviceName[] = "ScootyHUD";
constexpr char kServiceUuid[] = "6c8f0001-7a5b-4c3d-9e21-5b1f0a7d4e10";
constexpr char kNavCharacteristicUuid[] = "6c8f0002-7a5b-4c3d-9e21-5b1f0a7d4e10";
constexpr uint16_t kPreferredMtu = 185;
constexpr UBaseType_t kQueueDepth = 16;

struct FramePacket {
  uint16_t length;
  uint8_t data[scooty::kMaxFrameLength];
};

Adafruit_ST7735 tft(&SPI, kCsPin, kDcPin, kResetPin);
scooty::Hud hud(tft);
scooty::FrameParser parser;
scooty::OtaUpdater ota;
QueueHandle_t frameQueue = nullptr;
Preferences settings;

class NavCallbacks : public NimBLECharacteristicCallbacks {
  void onWrite(NimBLECharacteristic* characteristic, NimBLEConnInfo& connInfo) override {
    NimBLEAttValue value = characteristic->getValue();
    FramePacket packet;
    packet.length = value.size() < scooty::kMaxFrameLength ? value.size() : scooty::kMaxFrameLength;
    memcpy(packet.data, value.data(), packet.length);
    xQueueSend(frameQueue, &packet, 0);
  }
};

class ServerCallbacks : public NimBLEServerCallbacks {
  void onConnect(NimBLEServer* server, NimBLEConnInfo& connInfo) override {
    Serial.println("phone connected");
    hud.linkChanged(true);
  }

  void onDisconnect(NimBLEServer* server, NimBLEConnInfo& connInfo, int reason) override {
    Serial.printf("phone disconnected (reason %d)\n", reason);
    hud.linkChanged(false);
    NimBLEDevice::startAdvertising();
  }
};

scooty::OtaPhase otaPhaseOf(scooty::OtaUpdater::Status status) {
  switch (status) {
    case scooty::OtaUpdater::Status::Uploading:
      return scooty::OtaPhase::Uploading;
    case scooty::OtaUpdater::Status::Failed:
      return scooty::OtaPhase::Failed;
    default:
      return scooty::OtaPhase::Waiting;
  }
}

void applyFrame() {
  switch (parser.type()) {
    case scooty::kFrameNavState:
      hud.applyNav(parser.nav());
      break;
    case scooty::kFrameTrip:
      hud.applyTrip(parser.trip());
      break;
    case scooty::kFramePhoneStatus:
      hud.applyPhoneStatus(parser.phoneStatus());
      break;
    case scooty::kFrameCaller:
      hud.applyCaller(parser.caller());
      break;
    case scooty::kFrameIconChunk:
      hud.applyIconChunk(parser.icon());
      break;
    case scooty::kFrameClear:
      hud.applyClear();
      break;
    case scooty::kFrameHello:
      Serial.printf("hello v%u from %s\n", parser.helloVersion(), parser.helloName());
      hud.markAlive(millis());
      break;
    case scooty::kFramePing:
      hud.markAlive(millis());
      break;
    case scooty::kFrameSettings: {
      const uint8_t flags = parser.settingsFlags();
      const bool flipped = (flags & 0x01) != 0;
      const bool light = (flags & 0x02) != 0;
      hud.setFlipped(flipped);
      hud.setLightTheme(light);
      settings.putBool("flip", flipped);
      settings.putBool("light", light);
      Serial.printf("settings flip=%d light=%d\n", flipped ? 1 : 0, light ? 1 : 0);
      break;
    }
    case scooty::kFrameOta:
      if (parser.otaAction() == 1) {
        ota.start();
        hud.showOta(scooty::kFirmwareVersion, scooty::kOtaApName, scooty::kOtaAddress);
      } else {
        ota.stop();
        hud.hideOta();
      }
      break;
  }
}

void simulateNav(const char* street, uint8_t iconId, bool rerouting) {
  scooty::NavFrame frame;
  frame.flags = rerouting ? (scooty::kFlagNavigating | scooty::kFlagRerouting) : scooty::kFlagNavigating;
  frame.distanceMeters = 300;
  frame.iconId = iconId;
  strncpy(frame.distanceText, "300 m", scooty::kMaxDistanceTextLength);
  strncpy(frame.street, street, scooty::kMaxStreetLength);

  scooty::TripFrame trip;
  trip.remainingMinutes = 18;
  trip.remainingMeters = 6400;
  trip.etaHour = 14;
  trip.etaMinute = 35;

  hud.linkChanged(true);
  hud.applyNav(frame);
  hud.applyTrip(trip);
}

void simulateArrived() {
  scooty::NavFrame frame;
  frame.flags = scooty::kFlagNavigating | scooty::kFlagArrived;
  frame.distanceMeters = 0;
  frame.iconId = scooty::kGlyphArrive;
  strncpy(frame.distanceText, "0 m", scooty::kMaxDistanceTextLength);
  strncpy(frame.street, "Destination", scooty::kMaxStreetLength);

  hud.linkChanged(true);
  hud.applyNav(frame);
}

void simulatePhoneStatus(uint8_t hour, uint8_t minute, uint8_t battery) {
  scooty::PhoneStatusFrame status;
  status.hour = hour;
  status.minute = minute;
  status.batteryPercent = battery;

  hud.linkChanged(true);
  hud.applyPhoneStatus(status);
}

void simulateCaller(const char* name) {
  scooty::CallerFrame caller;
  if (name != nullptr) {
    strncpy(caller.name, name, scooty::kMaxCallerNameLength);
    caller.name[scooty::kMaxCallerNameLength] = '\0';
  }

  hud.linkChanged(true);
  hud.applyCaller(caller);
}

void printHelp();

uint8_t testIconFor(const char* direction) {
  if (direction == nullptr) return scooty::kGlyphStraight;
  if (strcmp(direction, "SL") == 0) return scooty::kGlyphSlightLeft;
  if (strcmp(direction, "SR") == 0) return scooty::kGlyphSlightRight;
  if (strcmp(direction, "XL") == 0) return scooty::kGlyphSharpLeft;
  if (strcmp(direction, "XR") == 0) return scooty::kGlyphSharpRight;
  if (strcmp(direction, "U") == 0) return scooty::kGlyphUTurn;
  if (strcmp(direction, "O") == 0) return scooty::kGlyphRoundabout;
  if (strcmp(direction, "A") == 0) return scooty::kGlyphArrive;
  if (strcmp(direction, "L") == 0) return scooty::kGlyphTurnLeft;
  if (strcmp(direction, "R") == 0) return scooty::kGlyphTurnRight;
  return scooty::kGlyphStraight;
}

void runCommand(char* line) {
  char* command = strtok(line, " ");
  if (command == nullptr) return;

  if (strcmp(command, "T") == 0) {
    char* direction = strtok(nullptr, " ");
    char* street = strtok(nullptr, "");
    simulateNav(street != nullptr ? street : "Outer Ring Rd", testIconFor(direction), false);
    Serial.printf("simulated nav (%s)\n", direction != nullptr ? direction : "S");
  } else if (strcmp(command, "X") == 0) {
    simulateNav("Rerouting", scooty::kGlyphStraight, true);
    Serial.println("simulated reroute");
  } else if (strcmp(command, "A") == 0) {
    simulateArrived();
    Serial.println("simulated arrival");
  } else if (strcmp(command, "C") == 0) {
    hud.applyClear();
    Serial.println("cleared");
  } else if (strcmp(command, "P") == 0) {
    char* arguments = strtok(nullptr, "");
    unsigned hour = 14;
    unsigned minute = 20;
    unsigned battery = 87;
    if (arguments != nullptr && sscanf(arguments, "%u:%u %u", &hour, &minute, &battery) != 3) {
      Serial.println("usage: P HH:MM percent");
      return;
    }
    if (hour > 23 || minute > 59 || battery > 100) {
      Serial.println("invalid phone status");
      return;
    }
    simulatePhoneStatus(hour, minute, battery);
    Serial.printf("simulated phone %02u:%02u %u%%\n", hour, minute, battery);
  } else if (strcmp(command, "R") == 0) {
    char* name = strtok(nullptr, "");
    simulateCaller(name);
    Serial.println(name != nullptr ? "simulated caller" : "cleared caller");
  } else if (strcmp(command, "G") == 0) {
    hud.showCalibration();
    Serial.println("calibration grid");
  } else if (strcmp(command, "Q") == 0) {
    hud.linkChanged(false);
    Serial.println("simulated disconnect");
  } else if (strcmp(command, "?") == 0) {
    printHelp();
  }
}

void printHelp() {
  Serial.println("commands:");
  Serial.println("  T L 300m Outer Ring Rd   simulate navigation (S SL SR L R XL XR U O A)");
  Serial.println("  X                        simulate reroute");
  Serial.println("  A                        simulate arrival");
  Serial.println("  C                        clear to ready");
  Serial.println("  P 14:20 87               simulate phone clock and battery");
  Serial.println("  R Rahul                  simulate caller (no name clears)");
  Serial.println("  G                        calibration grid");
  Serial.println("  Q                        simulate disconnect");
}

void handleSerial() {
  static char line[96];
  static uint8_t length = 0;

  while (Serial.available() > 0) {
    const char character = static_cast<char>(Serial.read());
    if (character == '\r') continue;
    if (character == '\n') {
      line[length] = '\0';
      if (length > 0) runCommand(line);
      length = 0;
      continue;
    }
    if (length < sizeof(line) - 1) line[length++] = character;
  }
}

void startBluetooth() {
  NimBLEDevice::init(kDeviceName);
  NimBLEDevice::setMTU(kPreferredMtu);

  NimBLEServer* server = NimBLEDevice::createServer();
  server->setCallbacks(new ServerCallbacks());

  NimBLEService* service = server->createService(kServiceUuid);
  NimBLECharacteristic* characteristic = service->createCharacteristic(
      kNavCharacteristicUuid,
      NIMBLE_PROPERTY::WRITE | NIMBLE_PROPERTY::WRITE_NR,
      scooty::kMaxFrameLength);
  characteristic->setCallbacks(new NavCallbacks());
  server->start();
  Serial.printf("gatt service 0x%04x characteristic 0x%04x\n", service->getHandle(), characteristic->getHandle());

  NimBLEAdvertising* advertising = NimBLEDevice::getAdvertising();
  advertising->addServiceUUID(kServiceUuid);
  advertising->setName(kDeviceName);
  advertising->enableScanResponse(true);
  NimBLEDevice::startAdvertising();
}

}  // namespace

void setup() {
  Serial.begin(115200);
  SPI.begin(kSckPin, -1, kMosiPin, kCsPin);

  settings.begin("scooty", false);
  hud.begin();
  hud.setFlipped(settings.getBool("flip", false));
  hud.setLightTheme(settings.getBool("light", false));
  frameQueue = xQueueCreate(kQueueDepth, sizeof(FramePacket));
  startBluetooth();

  Serial.println();
  Serial.println("Scooty Nav HUD ready");
  printHelp();
}

void loop() {
  FramePacket packet;
  while (xQueueReceive(frameQueue, &packet, 0) == pdTRUE) {
    if (parser.parse(packet.data, packet.length)) applyFrame();
  }

  ota.tick(millis());
  if (ota.active()) hud.setOtaProgress(otaPhaseOf(ota.status()), ota.progress());

  hud.tick(millis());
  hud.render();
  handleSerial();
  delay(2);
}
