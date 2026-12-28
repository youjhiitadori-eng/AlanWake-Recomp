#pragma once
#include <cstdint>
namespace wake {
enum class InputType : uint32_t { MouseMove, MouseButton, Key, Gamepad };
struct InputEvent { InputType type; int32_t code; int32_t value; int32_t x; int32_t y; };
// Returns false until a real Wine input transport is attached.
using InputSink = bool (*)(const InputEvent&, void*);
class InputReceiver {
 public:
  void setSink(InputSink sink, void* context) { sink_ = sink; context_ = context; }
  bool send(const InputEvent& event) const {
    return sink_ && sink_(event, context_);
  }
 private:
  InputSink sink_ = nullptr;
  void* context_ = nullptr;
};
}
