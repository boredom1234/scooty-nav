// Test sketch: 1.8" ST7735 128x160 TFT on ESP32-S3
// Libraries (Library Manager): "Adafruit GFX Library", "Adafruit ST7735 and ST7789 Library"
// Board: ESP32S3 Dev Module

#include <Adafruit_GFX.h>
#include <Adafruit_ST7735.h>
#include <SPI.h>

#define TFT_SCK   12
#define TFT_MOSI  11   // display pin labelled "SDA"
#define TFT_CS    10
#define TFT_DC     9   // display pin labelled "A0"
#define TFT_RST    8

Adafruit_ST7735 tft(&SPI, TFT_CS, TFT_DC, TFT_RST);

void drawLeftArrow(uint16_t color) {
  tft.fillTriangle(15, 45, 60, 12, 60, 78, color);  // arrow head
  tft.fillRect(60, 33, 55, 24, color);               // arrow shaft
}

void showTurn(const char* dist, const char* street) {
  tft.fillScreen(ST77XX_BLACK);
  drawLeftArrow(ST77XX_GREEN);

  tft.setTextColor(ST77XX_WHITE);
  tft.setTextSize(3);
  tft.setCursor(8, 95);
  tft.print(dist);

  tft.setTextColor(ST77XX_YELLOW);
  tft.setTextSize(1);
  tft.setCursor(4, 140);
  tft.print(street);
}

void setup() {
  Serial.begin(115200);
  SPI.begin(TFT_SCK, -1, TFT_MOSI, TFT_CS);

  // If colours look wrong or the image is shifted, try INITR_GREENTAB or INITR_REDTAB
  tft.initR(INITR_BLACKTAB);
  tft.setRotation(0);  // portrait, 128 wide x 160 tall

  // Colour check: you should see red, green, blue in turn
  tft.fillScreen(ST77XX_RED);   delay(600);
  tft.fillScreen(ST77XX_GREEN); delay(600);
  tft.fillScreen(ST77XX_BLUE);  delay(600);

  showTurn("300 m", "Outer Ring Rd");
}

void loop() {
}