#pragma once

#include <stdint.h>

#include "protocol.h"

namespace scooty {

enum TestGlyph : uint8_t {
  kGlyphStraight = 240,
  kGlyphSlightLeft = 241,
  kGlyphSlightRight = 242,
  kGlyphTurnLeft = 243,
  kGlyphTurnRight = 244,
  kGlyphSharpLeft = 245,
  kGlyphSharpRight = 246,
  kGlyphUTurn = 247,
  kGlyphRoundabout = 248,
  kGlyphArrive = 249,
};

bool isTestGlyph(uint8_t iconId);

void buildTestGlyph(uint8_t iconId, uint8_t* bits);

}  // namespace scooty
