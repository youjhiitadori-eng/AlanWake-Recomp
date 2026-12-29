#include "display_backend.h"
#include <cstring>
#include <limits>
namespace wake {
DisplayBackend::~DisplayBackend() { detach(); }
bool DisplayBackend::attach(ANativeWindow* window, int width, int height) {
  if (!window || width <= 0 || height <= 0) {
    if (window) ANativeWindow_release(window);
    return false;
  }
  // The caller transfers one reference, including when reattaching the same window.
  // Configure first so a failed replacement leaves the old surface usable.
  if (ANativeWindow_setBuffersGeometry(window, width, height, WINDOW_FORMAT_RGBA_8888) != 0) {
    ANativeWindow_release(window);
    return false;
  }
  detach();
  window_ = window;
  return true;
}
bool DisplayBackend::presentRgba(const uint8_t* pixels, size_t size, int width,
                                 int height, size_t rowBytes) {
  if (!window_ || !pixels || width < 1 || height < 1 || width > 4096 || height > 4096 ||
      static_cast<size_t>(width) * static_cast<size_t>(height) > 8u * 1024u * 1024u)
    return false;
  const size_t row = static_cast<size_t>(width) * 4;
  if (rowBytes < row || rowBytes > std::numeric_limits<size_t>::max() / static_cast<size_t>(height))
    return false;
  const size_t lastRow = rowBytes * static_cast<size_t>(height - 1);
  if (lastRow > size || row > size - lastRow) return false;
  ANativeWindow_Buffer buffer{};
  if (ANativeWindow_lock(window_, &buffer, nullptr) != 0) return false;
  bool valid = buffer.bits && buffer.format == WINDOW_FORMAT_RGBA_8888 &&
      buffer.width == width && buffer.height == height && buffer.stride >= width &&
      static_cast<size_t>(buffer.stride) <= std::numeric_limits<size_t>::max() / 4u;
  if (valid) {
    auto* dst = static_cast<uint8_t*>(buffer.bits);
    const size_t stride = static_cast<size_t>(buffer.stride) * 4;
    for (int y = 0; y < height; ++y)
      std::memcpy(dst + static_cast<size_t>(y) * stride,
                  pixels + static_cast<size_t>(y) * rowBytes, row);
  }
  const int posted = ANativeWindow_unlockAndPost(window_);
  return valid && posted == 0;
}
void DisplayBackend::detach() {
  if (window_) { ANativeWindow_release(window_); window_ = nullptr; }
}
}
