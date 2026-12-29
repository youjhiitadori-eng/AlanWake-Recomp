#pragma once
#include <android/native_window.h>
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
  ANativeWindow* window() const { return window_; }
 private:
  ANativeWindow* window_ = nullptr;
};
}
