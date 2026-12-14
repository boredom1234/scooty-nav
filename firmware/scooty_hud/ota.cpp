#include "ota.h"

#include <Update.h>
#include <WiFi.h>

#include "version.h"

namespace scooty {
namespace {

constexpr uint32_t kTimeoutMs = 3UL * 60UL * 1000UL;

constexpr char kPageHead[] =
    "<!doctype html><html><head><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
    "<title>Scooty Nav update</title></head>"
    "<body style=\"font-family:sans-serif;margin:2rem;background:#1a1a19;color:#f3f0e8\">"
    "<h1>Scooty Nav</h1><p>Firmware ";
constexpr char kPageForm[] =
    "</p><form method=\"POST\" action=\"/update\" enctype=\"multipart/form-data\">"
    "<input type=\"file\" name=\"firmware\" accept=\".bin\" required>"
    "<p><button type=\"submit\">Upload</button></p></form>"
    "<p style=\"color:#a7a49b\">Choose the .bin you downloaded. Do not close this page.</p>"
    "</body></html>";
constexpr char kPageDone[] =
    "<!doctype html><html><body style=\"font-family:sans-serif;margin:2rem\">"
    "<h1>Update complete</h1><p>The HUD is restarting.</p></body></html>";
constexpr char kPageFailed[] =
    "<!doctype html><html><body style=\"font-family:sans-serif;margin:2rem\">"
    "<h1>Update failed</h1><p>Check the file and try again.</p></body></html>";

}

OtaUpdater::OtaUpdater() {
  server_.on("/", HTTP_GET, [this] { server_.send(200, "text/html", page_); });
  server_.on("/update", HTTP_POST, [this] { handleUploadRequest(); }, [this] { handleUploadData(); });
}

void OtaUpdater::start() {
  if (active()) return;

  WiFi.mode(WIFI_AP);
  WiFi.softAP(kOtaApName);

  page_ = String(kPageHead) + kFirmwareVersion + kPageForm;
  server_.begin();
  status_ = Status::Waiting;
  progress_ = 0;
  lastActivityMs_ = millis();
  Serial.printf("ota on, join %s and open http://%s\n", kOtaApName, kOtaAddress);
}

void OtaUpdater::stop() {
  if (!active()) return;

  server_.stop();
  WiFi.softAPdisconnect(true);
  WiFi.mode(WIFI_OFF);
  status_ = Status::Off;
  progress_ = 0;
  Serial.println("ota off");
}

void OtaUpdater::tick(uint32_t nowMs) {
  if (!active()) return;

  server_.handleClient();
  if (nowMs - lastActivityMs_ > kTimeoutMs) stop();
}

void OtaUpdater::handleUploadRequest() {
  const bool ok = !Update.hasError();
  server_.send(200, "text/html", ok ? kPageDone : kPageFailed);

  if (ok) {
    delay(500);
    ESP.restart();
    return;
  }

  status_ = Status::Failed;
  progress_ = 0;
  lastActivityMs_ = millis();
  Serial.println("ota failed");
}

void OtaUpdater::handleUploadData() {
  HTTPUpload& upload = server_.upload();

  if (upload.status == UPLOAD_FILE_START) {
    status_ = Status::Uploading;
    progress_ = 0;
    Update.begin(UPDATE_SIZE_UNKNOWN);
    Update.onProgress([this](size_t written, size_t total) {
      progress_ = total == 0 ? 0 : static_cast<uint8_t>(written * 100 / total);
    });
    Serial.printf("ota upload %s\n", upload.filename.c_str());
  } else if (upload.status == UPLOAD_FILE_WRITE) {
    Update.write(upload.buf, upload.currentSize);
  } else if (upload.status == UPLOAD_FILE_END) {
    Update.end(true);
    progress_ = 100;
  }

  lastActivityMs_ = millis();
}

}
