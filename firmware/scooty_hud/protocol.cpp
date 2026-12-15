#include "protocol.h"

namespace scooty {
namespace {

uint32_t readU32(const uint8_t* data) {
  return static_cast<uint32_t>(data[0]) | (static_cast<uint32_t>(data[1]) << 8) |
         (static_cast<uint32_t>(data[2]) << 16) | (static_cast<uint32_t>(data[3]) << 24);
}

uint16_t readU16(const uint8_t* data) {
  return static_cast<uint16_t>(data[0]) | (static_cast<uint16_t>(data[1]) << 8);
}

void copyText(char* destination, size_t capacity, const uint8_t* source, size_t length) {
  const size_t copied = length < capacity - 1 ? length : capacity - 1;
  memcpy(destination, source, copied);
  destination[copied] = '\0';
}

}  // namespace

bool FrameParser::parse(const uint8_t* data, size_t length) {
  if (data == nullptr || length == 0) return false;

  switch (static_cast<FrameType>(data[0])) {
    case kFrameNavState:
      return parseNav(data, length);
    case kFrameTrip:
      return parseTrip(data, length);
    case kFramePhoneStatus:
      return parsePhoneStatus(data, length);
    case kFrameCaller:
      return parseCaller(data, length);
    case kFrameIconChunk:
      return parseIconChunk(data, length);
    case kFrameHello:
      return parseHello(data, length);
    case kFrameClear:
      type_ = kFrameClear;
      return true;
    case kFramePing:
      type_ = kFramePing;
      return true;
    case kFrameSettings:
      return parseSettings(data, length);
    case kFrameOta:
      return parseOta(data, length);
    default:
      return false;
  }
}

bool FrameParser::parseNav(const uint8_t* data, size_t length) {
  if (length < 9) return false;

  size_t index = 1;
  nav_.flags = data[index++];
  nav_.distanceMeters = readU32(data + index);
  index += 4;
  nav_.iconId = data[index++];

  const size_t streetLength = data[index++];
  if (streetLength > kMaxStreetLength || index + streetLength >= length) return false;
  copyText(nav_.street, sizeof(nav_.street), data + index, streetLength);
  index += streetLength;

  const size_t distanceLength = data[index++];
  if (distanceLength > kMaxDistanceTextLength || index + distanceLength > length) return false;
  copyText(nav_.distanceText, sizeof(nav_.distanceText), data + index, distanceLength);

  type_ = kFrameNavState;
  return true;
}

bool FrameParser::parseTrip(const uint8_t* data, size_t length) {
  if (length < 9) return false;

  trip_.remainingMinutes = readU16(data + 1);
  trip_.remainingMeters = readU32(data + 3);
  trip_.etaHour = data[7];
  trip_.etaMinute = data[8];

  type_ = kFrameTrip;
  return true;
}

bool FrameParser::parsePhoneStatus(const uint8_t* data, size_t length) {
  if (length < 4) return false;

  const uint8_t hour = data[1];
  const uint8_t minute = data[2];
  const uint8_t battery = data[3];
  const bool clockUnknown = hour == kUnknownClock && minute == kUnknownClock;
  const bool clockValid = hour <= 23 && minute <= 59;
  const bool batteryValid = battery == kUnknownBattery || battery <= 100;
  if ((!clockUnknown && !clockValid) || !batteryValid) return false;

  phoneStatus_.hour = hour;
  phoneStatus_.minute = minute;
  phoneStatus_.batteryPercent = battery;
  type_ = kFramePhoneStatus;
  return true;
}

bool FrameParser::parseCaller(const uint8_t* data, size_t length) {
  if (length < 2) return false;

  const size_t nameLength = data[1];
  if (nameLength > kMaxCallerNameLength || 2 + nameLength > length) return false;

  copyText(caller_.name, sizeof(caller_.name), data + 2, nameLength);
  type_ = kFrameCaller;
  return true;
}

bool FrameParser::parseIconChunk(const uint8_t* data, size_t length) {
  if (length < 4) return false;

  icon_.iconId = data[1];
  icon_.index = data[2];
  icon_.total = data[3];
  icon_.payload = data + 4;
  icon_.payloadLength = length - 4;

  if (icon_.iconId == 0 || icon_.total == 0 || icon_.index >= icon_.total) return false;

  type_ = kFrameIconChunk;
  return true;
}

bool FrameParser::parseSettings(const uint8_t* data, size_t length) {
  if (length < 2) return false;
  settingsFlags_ = data[1];
  type_ = kFrameSettings;
  return true;
}

bool FrameParser::parseOta(const uint8_t* data, size_t length) {
  if (length < 2) return false;
  otaAction_ = data[1];
  type_ = kFrameOta;
  return otaAction_ <= 1;
}

bool FrameParser::parseHello(const uint8_t* data, size_t length) {
  if (length < 3) return false;

  helloVersion_ = data[1];
  const size_t nameLength = data[2];
  if (nameLength > kMaxPhoneNameLength || 3 + nameLength > length) return false;

  copyText(helloName_, sizeof(helloName_), data + 3, nameLength);
  type_ = kFrameHello;
  return true;
}

}  // namespace scooty
