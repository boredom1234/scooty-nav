#include "hud.h"

#include <ctype.h>
#include <stdio.h>
#include <string.h>

#include <Fonts/FreeSans9pt7b.h>
#include <Fonts/FreeSansBold12pt7b.h>
#include <Fonts/FreeSansBold18pt7b.h>

#include "test_glyphs.h"

namespace scooty {
namespace {

constexpr int16_t kScreenWidth = 128;
constexpr int16_t kPadding = 6;

constexpr int16_t kTopY = 0;
constexpr int16_t kTopHeight = 15;

constexpr int16_t kIconX = 16;
constexpr int16_t kIconY = 18;
constexpr int16_t kIconPixels = 96;

constexpr int16_t kDistanceY = 117;
constexpr int16_t kDistanceHeight = 26;
constexpr int16_t kDistanceMaxWidth = 120;

constexpr int16_t kStreetY = 144;
constexpr int16_t kStreetHeight = 14;

constexpr uint32_t kStaleAfterMs = 6000;
constexpr uint32_t kMarqueeStepMs = 33;
constexpr uint32_t kMarqueePauseMs = 1500;
constexpr uint16_t kMarqueeGap = 40;

constexpr uint16_t kCanvas = 0x18C3;
constexpr uint16_t kInk = 0xF79D;
constexpr uint16_t kBody = 0xDEB9;
constexpr uint16_t kMuted = 0xA533;
constexpr uint16_t kFaint = 0x7BCE;
constexpr uint16_t kAccent = 0xDBAA;
constexpr uint16_t kWarning = 0xDD0B;
constexpr uint16_t kDanger = 0xE48F;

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
    : display_(display),
      topCanvas_(kScreenWidth, kTopHeight),
      iconCanvas_(kIconPixels, kIconPixels),
      distanceCanvas_(kScreenWidth, kDistanceHeight),
      streetCanvas_(kScreenWidth, kStreetHeight) {}

void Hud::begin() {
  display_.initR(INITR_BLACKTAB);
  display_.setRotation(0);
  display_.setTextWrap(false);
  display_.fillScreen(kCanvas);
  fullRedraw_ = true;
}

void Hud::linkChanged(bool connected) {
  if (connected_ == connected) return;
  connected_ = connected;
  if (!connected) hasNav_ = false;
  fullRedraw_ = true;
}

void Hud::markAlive(uint32_t nowMs) {
  lastFrameMs_ = nowMs;
  nowMs_ = nowMs;
}

void Hud::applyNav(const NavFrame& frame) {
  distanceDirty_ = distanceDirty_ || distanceChanged(frame) || frame.flags != nav_.flags;
  if (streetChanged(frame)) {
    streetDirty_ = true;
    marqueeOffset_ = 0;
    marqueeHolding_ = false;
    marqueeWidth_ = measureText(streetCanvas_, &FreeSans9pt7b, frame.street).width;
    marqueeLimit_ = marqueeWidth_ + kMarqueeGap;
    marqueeNextMs_ = nowMs_ + kMarqueePauseMs;
  }
  if (frame.iconId != nav_.iconId) iconDirty_ = true;

  nav_ = frame;
  hasNav_ = true;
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
  markAlive(nowMs_);
}

void Hud::applyClear() {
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
  setScreen(screenFor(nowMs));
  updateMarquee(nowMs);
}

void Hud::render() {
  if (fullRedraw_) {
    fullRedraw_ = false;
    drawFullScreen();
    iconDirty_ = false;
    distanceDirty_ = false;
    streetDirty_ = false;
    topDirty_ = false;
    return;
  }
  if (iconDirty_) drawIcon();
  if (distanceDirty_) drawDistance();
  if (streetDirty_) drawStreet();
  if (topDirty_) drawTopRow();
}

Hud::Screen Hud::screenFor(uint32_t nowMs) const {
  if (!connected_) return Screen::ConnectPhone;
  if (hasNav_ && nowMs - lastFrameMs_ > kStaleAfterMs) return Screen::Stale;
  if (!hasNav_) return Screen::Ready;
  if (nav_.flags & kFlagArrived) return Screen::Arrived;
  if (nav_.flags & kFlagRerouting) return Screen::Rerouting;
  return Screen::Navigating;
}

void Hud::setScreen(Screen screen) {
  if (screen_ == screen) return;
  screen_ = screen;
  fullRedraw_ = true;
}

void Hud::drawFullScreen() {
  display_.fillScreen(kCanvas);
  if (screen_ == Screen::Navigating || screen_ == Screen::Rerouting || screen_ == Screen::Arrived) {
    drawIcon();
    drawDistance();
    drawStreet();
    drawTopRow();
    return;
  }
  drawIdleArt();
}

void Hud::drawTopRow() {
  if (topCanvas_.getBuffer() == nullptr) return;

  topCanvas_.fillScreen(kCanvas);

  if (trip_.remainingMinutes != kUnknownMinutes) {
    char minutes[12] = {0};
    snprintf(minutes, sizeof(minutes), "%u min", trip_.remainingMinutes);
    drawTextAt(
        topCanvas_,
        &FreeSans9pt7b,
        minutes,
        kPadding,
        centeredTop(topCanvas_, &FreeSans9pt7b, minutes, kTopHeight),
        kMuted);
  }

  if (trip_.etaHour != kUnknownClock) {
    char eta[10] = {0};
    snprintf(eta, sizeof(eta), "%02u:%02u", trip_.etaHour, trip_.etaMinute);
    const TextMetrics metrics = measureText(topCanvas_, &FreeSans9pt7b, eta);
    drawTextAt(
        topCanvas_,
        &FreeSans9pt7b,
        eta,
        kScreenWidth - kPadding - static_cast<int16_t>(metrics.width),
        centeredTop(topCanvas_, &FreeSans9pt7b, eta, kTopHeight),
        kMuted);
  }

  display_.drawRGBBitmap(0, kTopY, topCanvas_.getBuffer(), kScreenWidth, kTopHeight);
  topDirty_ = false;
}

void Hud::drawIdleArt() {
  const int16_t centerX = kScreenWidth / 2;

  if (screen_ == Screen::ConnectPhone) {
    display_.drawRoundRect(centerX - 12, 44, 24, 40, 4, kFaint);
    display_.drawFastHLine(centerX - 4, 79, 8, kFaint);
    drawTextCentered(display_, &FreeSansBold12pt7b, "NO PHONE", 96, 18, kInk);
    drawTextCentered(display_, &FreeSans9pt7b, "open the app", 116, 14, kMuted);
    return;
  }

  if (screen_ == Screen::Stale) {
    display_.drawTriangle(centerX, 42, centerX - 16, 72, centerX + 16, 72, kWarning);
    display_.fillRect(centerX - 2, 52, 4, 12, kCanvas);
    display_.fillRect(centerX - 2, 66, 4, 3, kCanvas);
    drawTextCentered(display_, &FreeSansBold12pt7b, "STALE", 84, 18, kWarning);
    drawTextCentered(display_, &FreeSans9pt7b, "no updates", 104, 14, kMuted);
    return;
  }

  display_.drawCircle(centerX, 56, 9, kAccent);
  display_.fillCircle(centerX, 56, 5, kAccent);
  drawTextCentered(display_, &FreeSansBold12pt7b, "READY", 84, 18, kInk);
  drawTextCentered(display_, &FreeSans9pt7b, "waiting for maps", 104, 14, kMuted);
}

void Hud::drawIcon() {
  if (isTestGlyph(nav_.iconId) && completeIconId_ != nav_.iconId) {
    buildTestGlyph(nav_.iconId, iconBits_);
    completeIconId_ = nav_.iconId;
    iconComplete_ = true;
  }

  if (iconComplete_ && nav_.iconId != 0 && completeIconId_ == nav_.iconId &&
      iconCanvas_.getBuffer() != nullptr) {
    iconCanvas_.fillScreen(kCanvas);
    uint16_t* buffer = iconCanvas_.getBuffer();
    for (size_t row = 0; row < kIconSize; row++) {
      for (size_t column = 0; column < kIconSize; column++) {
        const size_t bitIndex = row * kIconSize + column;
        if ((iconBits_[bitIndex / 8] & (0x80 >> (bitIndex % 8))) != 0) {
          buffer[row * kIconPixels + column] = kAccent;
        }
      }
    }
    display_.drawRGBBitmap(kIconX, kIconY, buffer, kIconPixels, kIconPixels);
  } else {
    display_.fillRect(kIconX, kIconY, kIconPixels, kIconPixels, kCanvas);
    drawPlaceholderArrow(kAccent);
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
  if (distanceCanvas_.getBuffer() == nullptr) return;

  distanceCanvas_.fillScreen(kCanvas);
  if (screen_ == Screen::Rerouting) {
    drawTextCentered(distanceCanvas_, &FreeSansBold12pt7b, "REROUTING", 0, kDistanceHeight, kWarning);
  } else if (screen_ == Screen::Arrived) {
    drawTextCentered(distanceCanvas_, &FreeSansBold12pt7b, "ARRIVED", 0, kDistanceHeight, kAccent);
  } else {
    renderDistanceValue();
  }

  display_.drawRGBBitmap(0, kDistanceY, distanceCanvas_.getBuffer(), kScreenWidth, kDistanceHeight);
  distanceDirty_ = false;
}

void Hud::renderDistanceValue() {
  const char* raw = nav_.distanceText[0] != '\0' ? nav_.distanceText : "--";
  char number[12] = {0};
  char unit[6] = {0};
  splitDistance(raw, number, sizeof(number), unit, sizeof(unit));

  if (!isNumeric(number)) {
    drawTextCentered(distanceCanvas_, &FreeSansBold12pt7b, raw, 0, kDistanceHeight, kInk);
    return;
  }

  const GFXfont* font = &FreeSansBold18pt7b;
  TextMetrics numberMetrics = measureText(distanceCanvas_, font, number);
  TextMetrics unitMetrics =
      unit[0] != '\0' ? measureText(distanceCanvas_, &FreeSans9pt7b, unit) : TextMetrics{0, 0, 0, 0};
  const uint16_t gap = unit[0] != '\0' ? 3 : 0;

  if (numberMetrics.width + gap + unitMetrics.width > kDistanceMaxWidth) {
    font = &FreeSansBold12pt7b;
    numberMetrics = measureText(distanceCanvas_, font, number);
  }

  const uint16_t totalWidth = numberMetrics.width + gap + unitMetrics.width;
  if (totalWidth > kDistanceMaxWidth) {
    drawTextCentered(distanceCanvas_, &FreeSansBold12pt7b, raw, 0, kDistanceHeight, kInk);
    return;
  }

  const uint16_t numberColor = distanceColor();
  const int16_t numberTop = (kDistanceHeight - static_cast<int16_t>(numberMetrics.height)) / 2;
  const int16_t startX = (kScreenWidth - static_cast<int16_t>(totalWidth)) / 2;
  drawTextAt(distanceCanvas_, font, number, startX, numberTop, numberColor);

  if (unit[0] != '\0') {
    const int16_t unitTop =
        numberTop + static_cast<int16_t>(numberMetrics.height) -
        static_cast<int16_t>(unitMetrics.height) - 1;
    drawTextAt(
        distanceCanvas_,
        &FreeSans9pt7b,
        unit,
        startX + static_cast<int16_t>(numberMetrics.width) + gap,
        unitTop,
        kMuted);
  }
}

void Hud::drawStreet() {
  if (streetCanvas_.getBuffer() == nullptr) return;

  streetCanvas_.fillScreen(kCanvas);
  if (nav_.street[0] != '\0') {
    drawTextAt(
        streetCanvas_,
        &FreeSans9pt7b,
        nav_.street,
        kPadding - static_cast<int16_t>(marqueeOffset_),
        centeredTop(streetCanvas_, &FreeSans9pt7b, nav_.street, kStreetHeight),
        kBody);
  }

  display_.drawRGBBitmap(0, kStreetY, streetCanvas_.getBuffer(), kScreenWidth, kStreetHeight);
  streetDirty_ = false;
}

void Hud::updateMarquee(uint32_t nowMs) {
  if (screen_ != Screen::Navigating && screen_ != Screen::Rerouting && screen_ != Screen::Arrived) {
    return;
  }
  if (marqueeWidth_ <= kDistanceMaxWidth) {
    if (marqueeOffset_ != 0) {
      marqueeOffset_ = 0;
      streetDirty_ = true;
    }
    return;
  }
  if (nowMs < marqueeNextMs_) return;

  if (marqueeHolding_) {
    marqueeHolding_ = false;
    marqueeOffset_ = 0;
    marqueeNextMs_ = nowMs + kMarqueePauseMs;
    streetDirty_ = true;
    return;
  }

  marqueeOffset_++;
  streetDirty_ = true;
  if (marqueeOffset_ >= marqueeLimit_) {
    marqueeHolding_ = true;
    marqueeNextMs_ = nowMs + kMarqueePauseMs;
  } else {
    marqueeNextMs_ = nowMs + kMarqueeStepMs;
  }
}

uint16_t Hud::distanceColor() const {
  if (nav_.distanceMeters == kUnknownDistance) return kInk;
  if (nav_.distanceMeters < 60) return kDanger;
  if (nav_.distanceMeters < 200) return kWarning;
  return kInk;
}

bool Hud::distanceChanged(const NavFrame& frame) const {
  return strcmp(frame.distanceText, nav_.distanceText) != 0 ||
         frame.distanceMeters != nav_.distanceMeters;
}

bool Hud::streetChanged(const NavFrame& frame) const {
  return strcmp(frame.street, nav_.street) != 0;
}

}  // namespace scooty
