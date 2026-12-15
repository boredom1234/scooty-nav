#include "hud.h"

#include <ctype.h>
#include <stdio.h>
#include <string.h>

#include <Fonts/FreeSans9pt7b.h>
#include <Fonts/FreeSansBold9pt7b.h>
#include <Fonts/FreeSansBold12pt7b.h>

#include "test_glyphs.h"

namespace scooty {
namespace {

constexpr int16_t kScreenWidth = 128;
constexpr int16_t kPadding = 6;
constexpr int16_t kBandWidth = kScreenWidth - 2 * kPadding;
constexpr int16_t kFieldGap = 4;

constexpr int16_t kTopY = 2;
constexpr int16_t kTopHeight = 11;

constexpr int16_t kIconX = 16;
constexpr int16_t kIconY = 16;
constexpr int16_t kIconPixels = 96;

constexpr int16_t kDistanceY = 113;
constexpr int16_t kDistanceHeight = 24;

constexpr int16_t kStreetY = 140;
constexpr int16_t kStreetHeight = 12;

constexpr int16_t kCallerNameY = 58;
constexpr int16_t kCallerNameHeight = 28;

constexpr uint32_t kStaleAfterMs = 6000;
constexpr uint32_t kCallerPhaseMs = 3000;
constexpr uint32_t kCallerCycleMs = 6000;
constexpr uint32_t kCallerMaxMs = 60000;
constexpr uint32_t kMarqueeStepMs = 50;
constexpr uint32_t kMarqueePauseMs = 1500;
constexpr uint16_t kMarqueeGap = 24;

constexpr Palette kDarkPalette = {0x18C3, 0xF79D, 0xDEB9, 0xA533, 0x7BCE, 0xDBAA, 0xDBAA, 0xDD0B, 0xE48F};
constexpr Palette kLightPalette = {0xF79D, 0x18C3, 0x39C6, 0x6B4C, 0x8C2F, 0xB285, 0x18C3, 0x9AC3, 0xB1C5};

struct TextMetrics {
  uint16_t width;
  uint16_t height;
  int16_t left;
  int16_t top;
};

TextMetrics measureText(Adafruit_GFX& gfx, const GFXfont* font, const char* text) {
  TextMetrics metrics{0, 0, 0, 0};
  gfx.setFont(font);
  gfx.getTextBounds(text, 0, 0, &metrics.left, &metrics.top, &metrics.width, &metrics.height);
  return metrics;
}

void drawTextAt(Adafruit_GFX& gfx, const GFXfont* font, const char* text, int16_t x, int16_t top, uint16_t color) {
  const TextMetrics metrics = measureText(gfx, font, text);
  gfx.setFont(font);
  gfx.setTextColor(color);
  gfx.setCursor(x - metrics.left, top - metrics.top);
  gfx.print(text);
}

void drawTextCentered(
    Adafruit_GFX& gfx,
    const GFXfont* font,
    const char* text,
    int16_t bandTop,
    int16_t bandHeight,
    uint16_t color) {
  const TextMetrics metrics = measureText(gfx, font, text);
  drawTextAt(
      gfx,
      font,
      text,
      (kScreenWidth - static_cast<int16_t>(metrics.width)) / 2,
      bandTop + (bandHeight - static_cast<int16_t>(metrics.height)) / 2,
      color);
}

int16_t centeredTop(Adafruit_GFX& gfx, const GFXfont* font, const char* text, int16_t bandHeight) {
  const int16_t height = static_cast<int16_t>(measureText(gfx, font, text).height);
  return (bandHeight - height) / 2;
}

void drawTopText(Adafruit_GFX& gfx, const char* text, int16_t x, uint16_t color) {
  drawTextAt(gfx, nullptr, text, x, kTopY + centeredTop(gfx, nullptr, text, kTopHeight), color);
}

void appendField(char* destination, size_t capacity, const char* text) {
  const size_t length = strlen(destination);
  const char* separator = length > 0 ? "  " : "";
  snprintf(destination + length, capacity - length, "%s%s", separator, text);
}

void splitDistance(const char* text, char* number, size_t numberSize, char* unit, size_t unitSize) {
  number[0] = '\0';
  unit[0] = '\0';
  if (text == nullptr || text[0] == '\0') return;

  const char* space = strrchr(text, ' ');
  const size_t numberLength = space != nullptr ? static_cast<size_t>(space - text) : strlen(text);
  const size_t numberCopy = numberLength < numberSize - 1 ? numberLength : numberSize - 1;
  memcpy(number, text, numberCopy);
  number[numberCopy] = '\0';

  if (space == nullptr) return;
  const char* unitStart = space + 1;
  const size_t unitLength = strlen(unitStart);
  const size_t unitCopy = unitLength < unitSize - 1 ? unitLength : unitSize - 1;
  memcpy(unit, unitStart, unitCopy);
  unit[unitCopy] = '\0';
}

bool isNumeric(const char* text) {
  if (text[0] == '\0') return false;
  for (const char* character = text; *character != '\0'; character++) {
    if (!isdigit(*character) && *character != '.' && *character != ',') return false;
  }
  return true;
}

bool iconSizePlausible(uint8_t totalChunks, size_t chunkSize) {
  if (totalChunks == 0) return false;
  const size_t bytes = static_cast<size_t>(totalChunks) * chunkSize;
  return bytes >= kIconBytes && (totalChunks - 1) * chunkSize < kIconBytes;
}

}  // namespace

Hud::Hud(Adafruit_ST7735& display)
    : display_(display), iconCanvas_(kIconPixels, kIconPixels) {}

const Palette& Hud::palette() const {
  return lightTheme_ ? kLightPalette : kDarkPalette;
}

void Hud::begin() {
  display_.initR(INITR_BLACKTAB);
  display_.setRotation(0);
  display_.setTextWrap(false);
  display_.fillScreen(palette().canvas);
  fullRedraw_ = true;
}

void Hud::linkChanged(bool connected) {
  if (connected_ == connected) return;
  connected_ = connected;
  if (!connected) {
    hasNav_ = false;
    trip_ = TripFrame();
    clearPhoneStatus();
    clearCaller();
  }
  fullRedraw_ = true;
}

void Hud::markAlive(uint32_t nowMs) {
  lastFrameMs_ = nowMs;
  nowMs_ = nowMs;
}

void Hud::applyNav(const NavFrame& frame) {
  calibration_ = false;
  if (distanceChanged(frame) || frame.flags != nav_.flags) {
    distanceDirty_ = true;
    distanceMarquee_.width = 0;
  }
  if (streetChanged(frame)) {
    streetDirty_ = true;
    streetMarquee_.width = 0;
  }
  if (frame.iconId != nav_.iconId) iconDirty_ = true;

  nav_ = frame;
  hasNav_ = true;
  Serial.printf(
      "nav dist='%s' street='%s' icon=%u flags=%u\n",
      frame.distanceText,
      frame.street,
      frame.iconId,
      frame.flags);
  markAlive(nowMs_);
}

void Hud::applyTrip(const TripFrame& frame) {
  if (frame.remainingMinutes == trip_.remainingMinutes &&
      frame.remainingMeters == trip_.remainingMeters &&
      frame.etaHour == trip_.etaHour &&
      frame.etaMinute == trip_.etaMinute) {
    return;
  }
  trip_ = frame;
  topDirty_ = true;
  topMarquee_.width = 0;
  markAlive(nowMs_);
}

void Hud::applyPhoneStatus(const PhoneStatusFrame& frame) {
  markAlive(nowMs_);
  if (frame.hour == phoneStatus_.hour &&
      frame.minute == phoneStatus_.minute &&
      frame.batteryPercent == phoneStatus_.batteryPercent) {
    return;
  }
  phoneStatus_ = frame;
  topDirty_ = true;
  topMarquee_.width = 0;
}

void Hud::applyCaller(const CallerFrame& frame) {
  markAlive(nowMs_);
  if (frame.name[0] == '\0') {
    if (!callerActive_) return;
    clearCaller();
    fullRedraw_ = true;
    return;
  }
  if (callerActive_ && strcmp(callerName_, frame.name) == 0) return;

  strncpy(callerName_, frame.name, kMaxCallerNameLength);
  callerName_[kMaxCallerNameLength] = '\0';
  callerActive_ = true;
  callerStartedMs_ = nowMs_;
  callerMarquee_.width = 0;
  callerNameDirty_ = false;
  fullRedraw_ = true;
}

void Hud::applyClear() {
  calibration_ = false;
  hasNav_ = false;
  trip_ = TripFrame();
  fullRedraw_ = true;
  markAlive(nowMs_);
}

void Hud::applyIconChunk(const IconChunkFrame& chunk) {
  markAlive(nowMs_);

  if (chunk.index == 0) {
    if (!iconSizePlausible(chunk.total, chunk.payloadLength)) {
      Serial.printf("icon rejected total=%u len=%u\n", chunk.total, chunk.payloadLength);
      return;
    }
    memset(iconBits_, 0, sizeof(iconBits_));
    assemblingIconId_ = chunk.iconId;
    expectedChunks_ = chunk.total;
    iconChunkSize_ = chunk.payloadLength;
    receivedChunks_ = 0;
    iconComplete_ = false;
  } else {
    const bool isLastChunk = chunk.index == expectedChunks_ - 1;
    const bool lengthOk =
        isLastChunk ? chunk.payloadLength <= iconChunkSize_ : chunk.payloadLength == iconChunkSize_;
    if (chunk.iconId != assemblingIconId_ || chunk.total != expectedChunks_ || !lengthOk) {
      Serial.printf(
          "icon chunk mismatch id=%u index=%u total=%u len=%u\n",
          chunk.iconId,
          chunk.index,
          chunk.total,
          chunk.payloadLength);
      return;
    }
  }

  const size_t offset = static_cast<size_t>(chunk.index) * iconChunkSize_;
  if (offset + chunk.payloadLength > kIconBytes) return;

  memcpy(iconBits_ + offset, chunk.payload, chunk.payloadLength);
  receivedChunks_++;

  if (receivedChunks_ == expectedChunks_) {
    completeIconId_ = assemblingIconId_;
    iconComplete_ = true;
    iconDirty_ = true;
    Serial.printf("icon 0x%02X ready\n", completeIconId_);
  }
}

void Hud::tick(uint32_t nowMs) {
  nowMs_ = nowMs;
  if (otaActive_) return;
  if (callerActive_ && nowMs - callerStartedMs_ >= kCallerMaxMs) clearCaller();
  setScreen(screenFor(nowMs));

  if (screen_ == Screen::IncomingCall) {
    if (advanceMarquee(callerMarquee_, nowMs, kBandWidth)) callerNameDirty_ = true;
    return;
  }
  if (!onGuidanceScreen()) return;
  if (advanceMarquee(topMarquee_, nowMs, kBandWidth)) topDirty_ = true;
  if (advanceMarquee(distanceMarquee_, nowMs, kBandWidth)) distanceDirty_ = true;
  if (advanceMarquee(streetMarquee_, nowMs, kBandWidth)) streetDirty_ = true;
}

void Hud::render() {
  if (otaActive_) {
    if (otaDirty_) drawOta();
    return;
  }
  if (calibration_) return;
  if (fullRedraw_) {
    fullRedraw_ = false;
    drawFullScreen();
    iconDirty_ = false;
    distanceDirty_ = false;
    streetDirty_ = false;
    topDirty_ = false;
    callerNameDirty_ = false;
    return;
  }
  if (screen_ == Screen::IncomingCall) {
    if (topDirty_) drawTopRow();
    if (callerNameDirty_) drawCallerName();
    return;
  }
  if (iconDirty_) drawIcon();
  if (distanceDirty_) drawDistance();
  if (streetDirty_) drawStreet();
  if (topDirty_ && showsTopRow()) drawTopRow();
}

bool Hud::onGuidanceScreen() const {
  return screen_ == Screen::Navigating || screen_ == Screen::Rerouting ||
         screen_ == Screen::Arrived;
}

bool Hud::showsTopRow() const {
  return screen_ == Screen::Ready || onGuidanceScreen() ||
         screen_ == Screen::IncomingCall;
}

Hud::Screen Hud::screenFor(uint32_t nowMs) const {
  Screen base = Screen::Ready;
  if (!connected_) {
    base = Screen::ConnectPhone;
  } else if (hasNav_ && nowMs - lastFrameMs_ > kStaleAfterMs) {
    base = Screen::Stale;
  } else if (!hasNav_) {
    base = Screen::Ready;
  } else if (nav_.flags & kFlagArrived) {
    base = Screen::Arrived;
  } else if (nav_.flags & kFlagRerouting) {
    base = Screen::Rerouting;
  } else {
    base = Screen::Navigating;
  }

  if (base == Screen::ConnectPhone || base == Screen::Stale || !callerActive_) return base;
  const bool guidance = base == Screen::Navigating || base == Screen::Rerouting;
  if (guidance && (nowMs - callerStartedMs_) % kCallerCycleMs >= kCallerPhaseMs) return base;
  return Screen::IncomingCall;
}

void Hud::setScreen(Screen screen) {
  if (screen_ == screen) return;
  if (screen == Screen::Stale) {
    clearPhoneStatus();
    clearCaller();
  }
  screen_ = screen;
  fullRedraw_ = true;
}

void Hud::clearPhoneStatus() {
  phoneStatus_ = PhoneStatusFrame();
  topMarquee_.width = 0;
}

void Hud::clearCaller() {
  callerActive_ = false;
  callerName_[0] = '\0';
  callerMarquee_.width = 0;
  callerNameDirty_ = false;
}

void Hud::drawFullScreen() {
  display_.fillScreen(palette().canvas);
  if (screen_ == Screen::IncomingCall) {
    drawCallerScreen();
  } else if (onGuidanceScreen()) {
    drawIcon();
    drawDistance();
    drawStreet();
  } else {
    drawIdleArt();
  }
  if (showsTopRow()) drawTopRow();
}

void Hud::resetMarquee(Marquee& marquee, uint16_t textWidth, uint32_t nowMs) {
  marquee.width = textWidth;
  marquee.offset = 0;
  marquee.holding = false;
  marquee.nextMs = nowMs + kMarqueePauseMs;
}

bool Hud::advanceMarquee(Marquee& marquee, uint32_t nowMs, int16_t bandWidth) {
  if (marquee.width <= bandWidth) {
    if (marquee.offset == 0) return false;
    marquee.offset = 0;
    return true;
  }
  if (nowMs < marquee.nextMs) return false;

  if (marquee.holding) {
    marquee.holding = false;
    marquee.offset = 0;
    marquee.nextMs = nowMs + kMarqueePauseMs;
    return true;
  }

  marquee.offset++;
  if (marquee.offset >= marquee.width + kMarqueeGap) {
    marquee.holding = true;
    marquee.nextMs = nowMs + kMarqueePauseMs;
  } else {
    marquee.nextMs = nowMs + kMarqueeStepMs;
  }
  return true;
}

void Hud::drawTopRow() {
  display_.setTextSize(1);
  display_.fillRect(0, kTopY, kScreenWidth, kTopHeight, palette().canvas);

  const bool showTrip = onGuidanceScreen();
  const bool hasDuration = showTrip && trip_.remainingMinutes != kUnknownMinutes;
  const bool hasEta = showTrip && trip_.etaHour != kUnknownClock && trip_.etaMinute != kUnknownClock;
  const bool hasClock = phoneStatus_.hour != kUnknownClock && phoneStatus_.minute != kUnknownClock;
  const bool hasBattery = phoneStatus_.batteryPercent != kUnknownBattery;
  if (!hasDuration && !hasEta && !hasClock && !hasBattery) {
    topMarquee_.width = 0;
    topDirty_ = false;
    return;
  }

  char duration[8] = {0};
  char clock[8] = {0};
  char battery[8] = {0};
  char eta[8] = {0};
  if (hasDuration) snprintf(duration, sizeof(duration), "%um", trip_.remainingMinutes);
  if (hasClock) snprintf(clock, sizeof(clock), "%02u:%02u", phoneStatus_.hour, phoneStatus_.minute);
  if (hasBattery) snprintf(battery, sizeof(battery), "%u%%", phoneStatus_.batteryPercent);
  if (hasEta) snprintf(eta, sizeof(eta), "%02u:%02u", trip_.etaHour, trip_.etaMinute);

  const int16_t durationWidth = hasDuration ? static_cast<int16_t>(measureText(display_, nullptr, duration).width) : 0;
  const int16_t clockWidth = hasClock ? static_cast<int16_t>(measureText(display_, nullptr, clock).width) : 0;
  const int16_t batteryWidth = hasBattery ? static_cast<int16_t>(measureText(display_, nullptr, battery).width) : 0;
  const int16_t etaWidth = hasEta ? static_cast<int16_t>(measureText(display_, nullptr, eta).width) : 0;
  const bool hasPhone = hasClock || hasBattery;
  const int16_t phoneWidth =
      (hasClock ? clockWidth : 0) +
      (hasBattery ? batteryWidth + (hasClock ? kFieldGap : 0) : 0);
  const int segmentCount = (hasDuration ? 1 : 0) + (hasPhone ? 1 : 0) + (hasEta ? 1 : 0);
  const int16_t requiredWidth = static_cast<int16_t>(
      durationWidth + phoneWidth + etaWidth + (segmentCount > 1 ? (segmentCount - 1) * kFieldGap : 0));

  if (requiredWidth <= kBandWidth) {
    topMarquee_.width = 0;
    if (hasDuration) drawTopText(display_, duration, kPadding, palette().muted);
    if (hasEta) {
      drawTopText(display_, eta, kScreenWidth - kPadding - etaWidth, palette().muted);
    }
    if (hasPhone) {
      const int16_t leftBound = kPadding + (hasDuration ? durationWidth + kFieldGap : 0);
      const int16_t rightBound = kScreenWidth - kPadding - (hasEta ? etaWidth + kFieldGap : 0);
      int16_t x = leftBound + (rightBound - leftBound - phoneWidth) / 2;
      if (hasClock) {
        drawTopText(display_, clock, x, palette().body);
        x += clockWidth + (hasBattery ? kFieldGap : 0);
      }
      if (hasBattery) drawTopText(display_, battery, x, palette().muted);
    }
    topDirty_ = false;
    return;
  }

  char combined[32] = {0};
  if (hasDuration) appendField(combined, sizeof(combined), duration);
  if (hasClock) appendField(combined, sizeof(combined), clock);
  if (hasBattery) appendField(combined, sizeof(combined), battery);
  if (hasEta) appendField(combined, sizeof(combined), eta);

  const TextMetrics metrics = measureText(display_, nullptr, combined);
  if (topMarquee_.width != metrics.width) resetMarquee(topMarquee_, metrics.width, nowMs_);
  drawTopText(
      display_,
      combined,
      kPadding - static_cast<int16_t>(topMarquee_.offset),
      palette().muted);
  topDirty_ = false;
}

void Hud::drawIdleArt() {
  const int16_t centerX = kScreenWidth / 2;

  if (screen_ == Screen::ConnectPhone) {
    display_.drawRoundRect(centerX - 12, 44, 24, 40, 4, palette().faint);
    display_.drawFastHLine(centerX - 4, 79, 8, palette().faint);
    drawTextCentered(display_, &FreeSans9pt7b, "NO PHONE", 96, 16, palette().ink);
    drawTextCentered(display_, nullptr, "open the app", 116, 12, palette().muted);
    return;
  }

  if (screen_ == Screen::Stale) {
    display_.drawTriangle(centerX, 42, centerX - 16, 72, centerX + 16, 72, palette().warning);
    display_.fillRect(centerX - 2, 52, 4, 12, palette().canvas);
    display_.fillRect(centerX - 2, 66, 4, 3, palette().canvas);
    drawTextCentered(display_, &FreeSans9pt7b, "STALE", 84, 16, palette().warning);
    drawTextCentered(display_, nullptr, "no updates", 104, 12, palette().muted);
    return;
  }

  display_.drawCircle(centerX, 56, 9, palette().accent);
  display_.fillCircle(centerX, 56, 5, palette().accent);
  drawTextCentered(display_, &FreeSans9pt7b, "READY", 84, 16, palette().ink);
  drawTextCentered(display_, nullptr, "waiting for maps", 104, 12, palette().muted);
}

void Hud::drawIcon() {
  if (isTestGlyph(nav_.iconId) && completeIconId_ != nav_.iconId) {
    buildTestGlyph(nav_.iconId, iconBits_);
    completeIconId_ = nav_.iconId;
    iconComplete_ = true;
  }

  if (iconComplete_ && nav_.iconId != 0 && completeIconId_ == nav_.iconId &&
      iconCanvas_.getBuffer() != nullptr) {
    iconCanvas_.fillScreen(palette().canvas);
    uint16_t* buffer = iconCanvas_.getBuffer();
    for (size_t row = 0; row < kIconSize; row++) {
      for (size_t column = 0; column < kIconSize; column++) {
        const size_t bitIndex = row * kIconSize + column;
        if ((iconBits_[bitIndex / 8] & (0x80 >> (bitIndex % 8))) != 0) {
          buffer[row * kIconPixels + column] = palette().icon;
        }
      }
    }
    display_.drawRGBBitmap(kIconX, kIconY, buffer, kIconPixels, kIconPixels);
  } else {
    display_.fillRect(kIconX, kIconY, kIconPixels, kIconPixels, palette().canvas);
    drawPlaceholderArrow(palette().icon);
  }

  iconDirty_ = false;
}

void Hud::drawPlaceholderArrow(uint16_t color) {
  const int16_t centerX = kIconX + kIconPixels / 2;
  const int16_t top = kIconY + 22;
  display_.fillTriangle(centerX, top, centerX - 26, top + 34, centerX + 26, top + 34, color);
  display_.fillRect(centerX - 9, top + 34, 18, 34, color);
}

void Hud::drawDistance() {
  display_.fillRect(0, kDistanceY, kScreenWidth, kDistanceHeight, palette().canvas);
  if (screen_ == Screen::Rerouting) {
    drawTextCentered(display_, &FreeSans9pt7b, "REROUTING", kDistanceY, kDistanceHeight, palette().warning);
  } else if (screen_ == Screen::Arrived) {
    drawTextCentered(display_, &FreeSans9pt7b, "ARRIVED", kDistanceY, kDistanceHeight, palette().accent);
  } else {
    renderDistanceValue();
  }

  distanceDirty_ = false;
}

void Hud::renderDistanceValue() {
  const char* raw = nav_.distanceText[0] != '\0' ? nav_.distanceText : "--";
  char number[12] = {0};
  char unit[6] = {0};
  splitDistance(raw, number, sizeof(number), unit, sizeof(unit));

  const bool numeric = isNumeric(number);
  const TextMetrics rawMetrics = measureText(display_, &FreeSansBold12pt7b, raw);
  if (distanceMarquee_.width != rawMetrics.width) resetMarquee(distanceMarquee_, rawMetrics.width, nowMs_);
  const bool scrolls = rawMetrics.width > kBandWidth;

  if (!numeric || scrolls) {
    const int16_t x = scrolls ? kPadding - static_cast<int16_t>(distanceMarquee_.offset) : kPadding;
    drawTextAt(
        display_,
        &FreeSansBold12pt7b,
        raw,
        x,
        kDistanceY + centeredTop(display_, &FreeSansBold12pt7b, raw, kDistanceHeight),
        distanceColor());
    return;
  }

  const TextMetrics numberMetrics = measureText(display_, &FreeSansBold12pt7b, number);
  const TextMetrics unitMetrics =
      unit[0] != '\0' ? measureText(display_, &FreeSans9pt7b, unit) : TextMetrics{0, 0, 0, 0};
  const uint16_t gap = unit[0] != '\0' ? 3 : 0;
  const uint16_t totalWidth = numberMetrics.width + gap + unitMetrics.width;

  const int16_t numberTop = kDistanceY + (kDistanceHeight - static_cast<int16_t>(numberMetrics.height)) / 2;
  const int16_t startX = (kScreenWidth - static_cast<int16_t>(totalWidth)) / 2;
  drawTextAt(display_, &FreeSansBold12pt7b, number, startX, numberTop, distanceColor());

  if (unit[0] != '\0') {
    const int16_t unitTop =
        numberTop + static_cast<int16_t>(numberMetrics.height) -
        static_cast<int16_t>(unitMetrics.height) - 1;
    drawTextAt(
        display_,
        &FreeSans9pt7b,
        unit,
        startX + static_cast<int16_t>(numberMetrics.width) + gap,
        unitTop,
        palette().muted);
  }
}

void Hud::drawStreet() {
  display_.fillRect(0, kStreetY, kScreenWidth, kStreetHeight, palette().canvas);
  if (nav_.street[0] != '\0') {
    display_.setTextSize(1);
    const TextMetrics metrics = measureText(display_, nullptr, nav_.street);
    if (streetMarquee_.width != metrics.width) resetMarquee(streetMarquee_, metrics.width, nowMs_);
    const bool scrolls = metrics.width > kBandWidth;
    const int16_t x = scrolls ? kPadding - static_cast<int16_t>(streetMarquee_.offset) : kPadding;
    drawTextAt(
        display_,
        nullptr,
        nav_.street,
        x,
        kStreetY + centeredTop(display_, nullptr, nav_.street, kStreetHeight),
        palette().body);
  }

  streetDirty_ = false;
}

void Hud::drawCallerScreen() {
  drawTextCentered(display_, &FreeSans9pt7b, "INCOMING CALL", 26, 16, palette().accent);
  drawCallerName();
  drawTextCentered(display_, nullptr, "answer on phone", 112, 12, palette().muted);
}

void Hud::drawCallerName() {
  display_.fillRect(0, kCallerNameY, kScreenWidth, kCallerNameHeight, palette().canvas);
  if (callerName_[0] == '\0') {
    callerNameDirty_ = false;
    return;
  }

  const TextMetrics metrics = measureText(display_, &FreeSansBold9pt7b, callerName_);
  if (callerMarquee_.width != metrics.width) resetMarquee(callerMarquee_, metrics.width, nowMs_);
  const bool scrolls = metrics.width > kBandWidth;
  const int16_t x = scrolls ? kPadding - static_cast<int16_t>(callerMarquee_.offset)
                            : (kScreenWidth - static_cast<int16_t>(metrics.width)) / 2;
  drawTextAt(
      display_,
      &FreeSansBold9pt7b,
      callerName_,
      x,
      kCallerNameY + (kCallerNameHeight - static_cast<int16_t>(metrics.height)) / 2,
      palette().ink);
  callerNameDirty_ = false;
}

void Hud::drawOta() {
  display_.fillScreen(palette().canvas);

  drawTextCentered(display_, &FreeSans9pt7b, "OTA MODE", 8, 16, palette().accent);
  drawTextCentered(display_, nullptr, otaVersion_, 28, 12, palette().muted);
  drawTextCentered(display_, nullptr, otaApName_, 46, 12, palette().ink);
  drawTextCentered(display_, nullptr, otaAddress_, 60, 12, palette().body);

  const char* status = "waiting for upload";
  if (otaPhase_ == OtaPhase::Uploading) status = "uploading";
  else if (otaPhase_ == OtaPhase::Failed) status = "upload failed";
  drawTextCentered(display_, nullptr, status, 82, 12, palette().muted);

  const int16_t barX = 14;
  const int16_t barY = 106;
  const int16_t barWidth = 100;
  const int16_t barHeight = 10;
  display_.drawRect(barX, barY, barWidth, barHeight, palette().faint);
  if (otaProgress_ > 0) {
    const int16_t fill = (barWidth - 4) * otaProgress_ / 100;
    display_.fillRect(barX + 2, barY + 2, fill, barHeight - 4, palette().accent);
  }

  otaDirty_ = false;
}

void Hud::setFlipped(bool flipped) {
  if (flipped_ == flipped) return;
  flipped_ = flipped;
  display_.setRotation(flipped_ ? 2 : 0);
  fullRedraw_ = true;
}

void Hud::setLightTheme(bool light) {
  if (lightTheme_ == light) return;
  lightTheme_ = light;
  fullRedraw_ = true;
}

void Hud::showOta(const char* version, const char* apName, const char* address) {
  otaActive_ = true;
  otaDirty_ = true;
  otaPhase_ = OtaPhase::Waiting;
  otaProgress_ = 0;
  otaVersion_ = version;
  otaApName_ = apName;
  otaAddress_ = address;
}

void Hud::setOtaProgress(OtaPhase phase, uint8_t progress) {
  if (!otaActive_) return;
  if (phase == otaPhase_ && progress == otaProgress_) return;
  otaPhase_ = phase;
  otaProgress_ = progress;
  otaDirty_ = true;
}

void Hud::hideOta() {
  if (!otaActive_) return;
  otaActive_ = false;
  fullRedraw_ = true;
}

void Hud::showCalibration() {
  calibration_ = true;
  display_.fillScreen(palette().canvas);
  display_.drawRect(0, 0, kScreenWidth, 160, palette().accent);
  display_.drawRect(1, 1, kScreenWidth - 2, 158, palette().accent);

  for (int16_t y = 32; y < 160; y += 32) {
    display_.drawFastHLine(0, y, kScreenWidth, palette().faint);
    char label[8] = {0};
    snprintf(label, sizeof(label), "%d", y);
    drawTextAt(display_, &FreeSans9pt7b, label, 2, y - 12, palette().muted);
  }

  drawTextAt(display_, &FreeSans9pt7b, "top 0", 2, 2, palette().ink);
  drawTextAt(display_, &FreeSans9pt7b, "128 wide", 36, 60, palette().ink);
  drawTextAt(display_, &FreeSans9pt7b, "check bottom", 24, 140, palette().warning);
}

uint16_t Hud::distanceColor() const {
  if (nav_.distanceMeters == kUnknownDistance) return palette().ink;
  if (nav_.distanceMeters < 60) return palette().danger;
  if (nav_.distanceMeters < 200) return palette().warning;
  return palette().ink;
}

bool Hud::distanceChanged(const NavFrame& frame) const {
  return strcmp(frame.distanceText, nav_.distanceText) != 0 ||
         frame.distanceMeters != nav_.distanceMeters;
}

bool Hud::streetChanged(const NavFrame& frame) const {
  return strcmp(frame.street, nav_.street) != 0;
}

}  // namespace scooty
