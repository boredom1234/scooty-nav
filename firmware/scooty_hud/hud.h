#pragma once

#include <Adafruit_GFX.h>
#include <Adafruit_ST7735.h>

#include "protocol.h"

namespace scooty {

struct Marquee {
  uint16_t offset = 0;
  uint16_t width = 0;
  uint32_t nextMs = 0;
  bool holding = false;
};

struct Palette {
  uint16_t canvas;
  uint16_t ink;
  uint16_t body;
  uint16_t muted;
  uint16_t faint;
  uint16_t accent;
  uint16_t icon;
  uint16_t warning;
  uint16_t danger;
};

enum class OtaPhase : uint8_t { Waiting, Uploading, Failed };

class Hud {
 public:
  explicit Hud(Adafruit_ST7735& display);

  void begin();
  void linkChanged(bool connected);
  void applyNav(const NavFrame& frame);
  void applyTrip(const TripFrame& frame);
  void applyPhoneStatus(const PhoneStatusFrame& frame);
  void applyCaller(const CallerFrame& frame);
  void applyClear();
  void applyIconChunk(const IconChunkFrame& chunk);
  void markAlive(uint32_t nowMs);
  void tick(uint32_t nowMs);
  void render();
  void showCalibration();
  void setFlipped(bool flipped);
  void setLightTheme(bool light);
  void showOta(const char* version, const char* apName, const char* address);
  void setOtaProgress(OtaPhase phase, uint8_t progress);
  void hideOta();
  bool flipped() const { return flipped_; }

 private:
  enum class Screen { ConnectPhone, Ready, Navigating, Rerouting, Arrived, Stale, IncomingCall };

  Screen screenFor(uint32_t nowMs) const;
  bool onGuidanceScreen() const;
  bool showsTopRow() const;
  void setScreen(Screen screen);
  void clearPhoneStatus();
  void clearCaller();
  void drawFullScreen();
  void drawCallerScreen();
  void drawCallerName();
  void drawTopRow();
  void drawIdleArt();
  void drawIcon();
  void drawDistance();
  void renderDistanceValue();
  void drawStreet();
  void drawOta();
  void drawPlaceholderArrow(uint16_t color);
  void resetMarquee(Marquee& marquee, uint16_t textWidth, uint32_t nowMs);
  bool advanceMarquee(Marquee& marquee, uint32_t nowMs, int16_t bandWidth);
  uint16_t distanceColor() const;
  bool distanceChanged(const NavFrame& frame) const;
  bool streetChanged(const NavFrame& frame) const;
  const Palette& palette() const;

  Adafruit_ST7735& display_;
  GFXcanvas16 iconCanvas_;

  Screen screen_ = Screen::ConnectPhone;
  bool connected_ = false;
  bool hasNav_ = false;
  uint32_t lastFrameMs_ = 0;
  uint32_t nowMs_ = 0;

  bool fullRedraw_ = true;
  bool iconDirty_ = true;
  bool distanceDirty_ = true;
  bool streetDirty_ = true;
  bool topDirty_ = true;

  NavFrame nav_;
  TripFrame trip_;
  PhoneStatusFrame phoneStatus_;
  bool callerActive_ = false;
  char callerName_[kMaxCallerNameLength + 1] = {0};
  uint32_t callerStartedMs_ = 0;
  Marquee callerMarquee_;
  bool callerNameDirty_ = false;

  uint8_t iconBits_[kIconBytes] = {0};
  uint8_t assemblingIconId_ = 0;
  uint8_t completeIconId_ = 0;
  uint8_t expectedChunks_ = 0;
  uint8_t receivedChunks_ = 0;
  size_t iconChunkSize_ = 0;
  bool iconComplete_ = false;

  Marquee topMarquee_;
  Marquee distanceMarquee_;
  Marquee streetMarquee_;
  bool calibration_ = false;
  bool flipped_ = false;
  bool lightTheme_ = false;

  bool otaActive_ = false;
  bool otaDirty_ = true;
  OtaPhase otaPhase_ = OtaPhase::Waiting;
  uint8_t otaProgress_ = 0;
  const char* otaVersion_ = "";
  const char* otaApName_ = "";
  const char* otaAddress_ = "";
};

}  // namespace scooty
