#pragma once
#include <android/native_window.h>
#include "frame_packet.h"
#include <cstddef>
#include <cstdint>
namespace wake {
// Takes ownership of a reference acquired from ANativeWindow_fromSurface.
class DisplayBackend {
 public:
  ~DisplayBackend();
  bool attach(ANativeWindow* window, int width, int height);
  void detach();
  // Copies a complete RGBA8888 frame; rowBytes may include source padding.
  bool presentRgba(const uint8_t* pixels, size_t size, int width, int height, size_t rowBytes);
  // Consumes a validated transport packet without a second pixel copy.
  // Must run on the same thread as attach/detach. Surface geometry must match.
  bool presentFrame(const FramePacket& frame) {
    if (!frame.width || !frame.height || frame.width > 4096 || frame.height > 4096 ||
        static_cast<size_t>(frame.width) * frame.height > kFrameMaxPixels) return false;
    return presentRgba(frame.rgba.data(), frame.rgba.size(),
        static_cast<int>(frame.width), static_cast<int>(frame.height),
        static_cast<size_t>(frame.width) * 4);
  }
  ANativeWindow* window() const { return window_; }
 private:
  ANativeWindow* window_ = nullptr;
};
}
