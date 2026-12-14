#pragma once

#include <Arduino.h>
#include <WebServer.h>

namespace scooty {

constexpr char kOtaApName[] = "ScootyHUD-OTA";
constexpr char kOtaAddress[] = "192.168.4.1";

class OtaUpdater {
 public:
  enum class Status : uint8_t { Off, Waiting, Uploading, Failed };

  OtaUpdater();

  void start();
  void stop();
  void tick(uint32_t nowMs);

  bool active() const { return status_ != Status::Off; }
  Status status() const { return status_; }
  uint8_t progress() const { return progress_; }

 private:
  void handleUploadRequest();
  void handleUploadData();

  WebServer server_{80};
  String page_;
  Status status_ = Status::Off;
  uint8_t progress_ = 0;
  uint32_t lastActivityMs_ = 0;
};

}
