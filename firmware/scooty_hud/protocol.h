#pragma once

#include <Arduino.h>

namespace scooty {

enum FrameType : uint8_t {
  kFrameNavState = 0x01,
  kFrameTrip = 0x02,
  kFrameIconChunk = 0x03,
  kFrameClear = 0x04,
  kFrameHello = 0x05,
  kFramePing = 0x06,
  kFrameSettings = 0x07,
  kFrameOta = 0x08,
  kFramePhoneStatus = 0x09,
  kFrameCaller = 0x0A,
};

constexpr uint8_t kFlagNavigating = 0x01;
constexpr uint8_t kFlagRerouting = 0x02;
constexpr uint8_t kFlagArrived = 0x04;

constexpr size_t kMaxStreetLength = 60;
constexpr size_t kMaxDistanceTextLength = 10;
constexpr size_t kMaxPhoneNameLength = 20;
constexpr size_t kMaxCallerNameLength = 60;
constexpr size_t kIconSize = 96;
constexpr size_t kIconBytes = kIconSize * kIconSize / 8;
constexpr size_t kMaxFrameLength = 192;

constexpr uint32_t kUnknownDistance = 0xFFFFFFFF;
constexpr uint16_t kUnknownMinutes = 0xFFFF;
constexpr uint8_t kUnknownClock = 0xFF;
constexpr uint8_t kUnknownBattery = 0xFF;

struct NavFrame {
  uint8_t flags = 0;
  uint32_t distanceMeters = kUnknownDistance;
  uint8_t iconId = 0;
  char street[kMaxStreetLength + 1] = {0};
  char distanceText[kMaxDistanceTextLength + 1] = {0};
};

struct TripFrame {
  uint16_t remainingMinutes = kUnknownMinutes;
  uint32_t remainingMeters = kUnknownDistance;
  uint8_t etaHour = kUnknownClock;
  uint8_t etaMinute = kUnknownClock;
};

struct PhoneStatusFrame {
  uint8_t hour = kUnknownClock;
  uint8_t minute = kUnknownClock;
  uint8_t batteryPercent = kUnknownBattery;
};

struct CallerFrame {
  char name[kMaxCallerNameLength + 1] = {0};
};

struct IconChunkFrame {
  uint8_t iconId = 0;
  uint8_t index = 0;
  uint8_t total = 0;
  const uint8_t* payload = nullptr;
  size_t payloadLength = 0;
};

class FrameParser {
 public:
  bool parse(const uint8_t* data, size_t length);

  FrameType type() const { return type_; }
  const NavFrame& nav() const { return nav_; }
  const TripFrame& trip() const { return trip_; }
  const PhoneStatusFrame& phoneStatus() const { return phoneStatus_; }
  const CallerFrame& caller() const { return caller_; }
  const IconChunkFrame& icon() const { return icon_; }
  uint8_t helloVersion() const { return helloVersion_; }
  const char* helloName() const { return helloName_; }
  uint8_t settingsFlags() const { return settingsFlags_; }
  uint8_t otaAction() const { return otaAction_; }

 private:
  bool parseNav(const uint8_t* data, size_t length);
  bool parseTrip(const uint8_t* data, size_t length);
  bool parsePhoneStatus(const uint8_t* data, size_t length);
  bool parseCaller(const uint8_t* data, size_t length);
  bool parseIconChunk(const uint8_t* data, size_t length);
  bool parseHello(const uint8_t* data, size_t length);
  bool parseSettings(const uint8_t* data, size_t length);
  bool parseOta(const uint8_t* data, size_t length);

  FrameType type_ = kFramePing;
  NavFrame nav_;
  TripFrame trip_;
  PhoneStatusFrame phoneStatus_;
  CallerFrame caller_;
  IconChunkFrame icon_;
  uint8_t helloVersion_ = 0;
  char helloName_[kMaxPhoneNameLength + 1] = {0};
  uint8_t settingsFlags_ = 0;
  uint8_t otaAction_ = 0;
};

}  // namespace scooty
