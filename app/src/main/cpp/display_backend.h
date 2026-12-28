#pragma once
#include <android/native_window.h>
namespace wake {
// Takes ownership of a reference acquired from ANativeWindow_fromSurface.
class DisplayBackend {
 public:
  ~DisplayBackend();
  bool attach(ANativeWindow* window, int width, int height);
  void detach();
  ANativeWindow* window() const { return window_; }
 private:
  ANativeWindow* window_ = nullptr;
};
}
