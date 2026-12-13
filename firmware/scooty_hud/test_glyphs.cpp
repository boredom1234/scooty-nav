#include "test_glyphs.h"

#include <math.h>
#include <string.h>

namespace scooty {
namespace {

constexpr int kSize = 96;
constexpr float kHalfStroke = 8.0f;
constexpr float kHeadLength = 18.0f;
constexpr float kHeadHalfWidth = 14.0f;
constexpr float kArcRadius = 28.0f;
constexpr float kArcStart = 40.0f;
constexpr float kArcSweep = 280.0f;
constexpr float kPi = 3.14159265f;

void plot(uint8_t* bits, int x, int y, bool on = true) {
  if (x < 0 || y < 0 || x >= kSize || y >= kSize) return;
  const int index = y * kSize + x;
  if (on) {
    bits[index / 8] |= (0x80 >> (index % 8));
  } else {
    bits[index / 8] &= ~(0x80 >> (index % 8));
  }
}

float distanceToSegment(float x, float y, float x0, float y0, float x1, float y1) {
  const float dx = x1 - x0;
  const float dy = y1 - y0;
  const float lengthSquared = dx * dx + dy * dy;
  float projection = 0.0f;
  if (lengthSquared > 0.0f) {
    projection = ((x - x0) * dx + (y - y0) * dy) / lengthSquared;
    if (projection < 0.0f) projection = 0.0f;
    if (projection > 1.0f) projection = 1.0f;
  }
  const float nearestX = x0 + projection * dx;
  const float nearestY = y0 + projection * dy;
  return sqrtf((x - nearestX) * (x - nearestX) + (y - nearestY) * (y - nearestY));
}

void thickLine(uint8_t* bits, float x0, float y0, float x1, float y1) {
  int minX = static_cast<int>(fminf(x0, x1) - kHalfStroke);
  int maxX = static_cast<int>(fmaxf(x0, x1) + kHalfStroke) + 1;
  int minY = static_cast<int>(fminf(y0, y1) - kHalfStroke);
  int maxY = static_cast<int>(fmaxf(y0, y1) + kHalfStroke) + 1;
  if (minX < 0) minX = 0;
  if (minY < 0) minY = 0;
  if (maxX > kSize - 1) maxX = kSize - 1;
  if (maxY > kSize - 1) maxY = kSize - 1;

  for (int y = minY; y <= maxY; y++) {
    for (int x = minX; x <= maxX; x++) {
      if (distanceToSegment(x + 0.5f, y + 0.5f, x0, y0, x1, y1) <= kHalfStroke) plot(bits, x, y);
    }
  }
}

void fillTriangle(uint8_t* bits, float ax, float ay, float bx, float by, float cx, float cy) {
  const float denominator = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy);
  if (denominator == 0.0f) return;

  for (int y = 0; y < kSize; y++) {
    for (int x = 0; x < kSize; x++) {
      const float px = x + 0.5f;
      const float py = y + 0.5f;
      const float first = ((by - cy) * (px - cx) + (cx - bx) * (py - cy)) / denominator;
      const float second = ((cy - ay) * (px - cx) + (ax - cx) * (py - cy)) / denominator;
      if (first >= 0.0f && second >= 0.0f && first + second <= 1.0f) plot(bits, x, y);
    }
  }
}

void disc(uint8_t* bits, float centerX, float centerY, float radius, bool on = true) {
  int minX = static_cast<int>(centerX - radius);
  int maxX = static_cast<int>(centerX + radius) + 1;
  int minY = static_cast<int>(centerY - radius);
  int maxY = static_cast<int>(centerY + radius) + 1;
  if (minX < 0) minX = 0;
  if (minY < 0) minY = 0;
  if (maxX > kSize - 1) maxX = kSize - 1;
  if (maxY > kSize - 1) maxY = kSize - 1;

  for (int y = minY; y <= maxY; y++) {
    for (int x = minX; x <= maxX; x++) {
      const float dx = x + 0.5f - centerX;
      const float dy = y + 0.5f - centerY;
      if (dx * dx + dy * dy <= radius * radius) plot(bits, x, y, on);
    }
  }
}

void head(uint8_t* bits, float tipX, float tipY, float angle) {
  const float baseX = tipX - cosf(angle) * 2.0f;
  const float baseY = tipY - sinf(angle) * 2.0f;
  const float noseX = tipX + cosf(angle) * kHeadLength;
  const float noseY = tipY + sinf(angle) * kHeadLength;
  const float perpX = -sinf(angle) * kHeadHalfWidth;
  const float perpY = cosf(angle) * kHeadHalfWidth;
  fillTriangle(bits, noseX, noseY, baseX + perpX, baseY + perpY, baseX - perpX, baseY - perpY);
}

void drawPath(uint8_t* bits, const float* coordinates, int pointCount) {
  for (int index = 0; index < pointCount - 1; index++) {
    thickLine(
        bits,
        coordinates[index * 2],
        coordinates[index * 2 + 1],
        coordinates[(index + 1) * 2],
        coordinates[(index + 1) * 2 + 1]);
  }
  const int last = (pointCount - 1) * 2;
  const int previous = (pointCount - 2) * 2;
  const float angle = atan2f(
      coordinates[last + 1] - coordinates[previous + 1],
      coordinates[last] - coordinates[previous]);
  head(bits, coordinates[last], coordinates[last + 1], angle);
}

void drawRoundabout(uint8_t* bits) {
  const float startX = 48.0f + kArcRadius * cosf(kArcStart * kPi / 180.0f);
  const float startY = 48.0f + kArcRadius * sinf(kArcStart * kPi / 180.0f);
  float previousX = startX;
  float previousY = startY;

  const int steps = 24;
  for (int step = 1; step <= steps; step++) {
    const float angle = (kArcStart + kArcSweep * step / steps) * kPi / 180.0f;
    const float x = 48.0f + kArcRadius * cosf(angle);
    const float y = 48.0f + kArcRadius * sinf(angle);
    thickLine(bits, previousX, previousY, x, y);
    previousX = x;
    previousY = y;
  }
  head(bits, previousX, previousY, (kArcStart + kArcSweep + 90.0f) * kPi / 180.0f);
}

}  // namespace

bool isTestGlyph(uint8_t iconId) {
  return iconId >= kGlyphStraight && iconId <= kGlyphArrive;
}

void buildTestGlyph(uint8_t iconId, uint8_t* bits) {
  memset(bits, 0, kIconBytes);

  switch (iconId) {
    case kGlyphStraight: {
      const float path[] = {48.0f, 86.0f, 48.0f, 30.0f};
      drawPath(bits, path, 2);
      break;
    }
    case kGlyphSlightLeft: {
      const float path[] = {60.0f, 86.0f, 60.0f, 62.0f, 42.0f, 34.0f};
      drawPath(bits, path, 3);
      break;
    }
    case kGlyphSlightRight: {
      const float path[] = {36.0f, 86.0f, 36.0f, 62.0f, 54.0f, 34.0f};
      drawPath(bits, path, 3);
      break;
    }
    case kGlyphTurnLeft: {
      const float path[] = {62.0f, 86.0f, 62.0f, 48.0f, 32.0f, 48.0f};
      drawPath(bits, path, 3);
      break;
    }
    case kGlyphTurnRight: {
      const float path[] = {34.0f, 86.0f, 34.0f, 48.0f, 64.0f, 48.0f};
      drawPath(bits, path, 3);
      break;
    }
    case kGlyphSharpLeft: {
      const float path[] = {64.0f, 86.0f, 64.0f, 42.0f, 34.0f, 66.0f};
      drawPath(bits, path, 3);
      break;
    }
    case kGlyphSharpRight: {
      const float path[] = {32.0f, 86.0f, 32.0f, 42.0f, 62.0f, 66.0f};
      drawPath(bits, path, 3);
      break;
    }
    case kGlyphUTurn: {
      const float path[] = {64.0f, 86.0f, 64.0f, 46.0f, 32.0f, 46.0f, 32.0f, 74.0f};
      drawPath(bits, path, 4);
      break;
    }
    case kGlyphRoundabout:
      drawRoundabout(bits);
      break;
    case kGlyphArrive:
      disc(bits, 48.0f, 48.0f, 16.0f);
      disc(bits, 48.0f, 48.0f, 6.0f, false);
      break;
    default:
      break;
  }
}

}  // namespace scooty
