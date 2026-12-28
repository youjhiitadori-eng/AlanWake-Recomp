#include "display_backend.h"
namespace wake {
DisplayBackend::~DisplayBackend() { detach(); }
bool DisplayBackend::attach(ANativeWindow* window, int width, int height) {
  if (!window || width <= 0 || height <= 0) {
    if (window) ANativeWindow_release(window);
    return false;
  }
  detach();
  window_ = window;
  if (ANativeWindow_setBuffersGeometry(window_, width, height, 0) != 0) {
    detach();
    return false;
  }
  return true;
}
void DisplayBackend::detach() {
  if (window_) { ANativeWindow_release(window_); window_ = nullptr; }
}
}
